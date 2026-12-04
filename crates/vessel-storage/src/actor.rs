//! Single-writer + concurrent WAL reader-pool SQLite actor powered by `tokio::sync::mpsc`.

use std::path::PathBuf;
use std::sync::Arc;
use std::sync::atomic::{AtomicUsize, Ordering};

use tokio::sync::{mpsc, oneshot};
use vessel_domain::{VesselError, VesselPaths, VesselResult};

use crate::StorageDb;

const ACTOR_QUEUE_CAPACITY: usize = 128;
const DEFAULT_READER_WORKERS: usize = 2;

type DbJob = Box<dyn FnOnce(&mut StorageDb) + Send>;
type ReadDbJob = Box<dyn FnOnce(&StorageDb) + Send>;

/// Cloneable async handle communicating with a dedicated single-writer thread and optional WAL reader pool.
#[derive(Debug, Clone)]
pub struct StorageActor {
    tx: mpsc::Sender<DbJob>,
    read_txs: Arc<Vec<mpsc::Sender<ReadDbJob>>>,
    read_cursor: Arc<AtomicUsize>,
}

impl StorageActor {
    /// Spawns the SQLite writer + WAL reader threads and opens `<VesselRoot>` database storage.
    pub async fn open_with_paths(paths: &VesselPaths) -> VesselResult<Self> {
        for dir in paths.required_dirs() {
            std::fs::create_dir_all(&dir)
                .map_err(|err| VesselError::Storage(format!("create {}: {err}", dir.display())))?;
        }
        Self::open(paths.database_file()).await
    }

    /// Spawns the SQLite writer + 2 WAL reader threads for a database file path.
    pub async fn open(path: impl Into<PathBuf>) -> VesselResult<Self> {
        let path: PathBuf = path.into();
        let writer_path = path.clone();
        let writer = Self::spawn_writer(move || StorageDb::open(&writer_path)).await?;

        let mut readers = Vec::with_capacity(DEFAULT_READER_WORKERS);
        for idx in 0..DEFAULT_READER_WORKERS {
            let reader_path = path.clone();
            if let Ok(rtx) =
                Self::spawn_reader(idx, move || StorageDb::open_readonly(&reader_path)).await
            {
                readers.push(rtx);
            }
        }

        Ok(Self {
            tx: writer,
            read_txs: Arc::new(readers),
            read_cursor: Arc::new(AtomicUsize::new(0)),
        })
    }

    /// Spawns the SQLite actor thread backed by an isolated in-memory database.
    pub async fn open_in_memory() -> VesselResult<Self> {
        let tx = Self::spawn_writer(StorageDb::open_in_memory).await?;
        Ok(Self {
            tx,
            read_txs: Arc::new(Vec::new()),
            read_cursor: Arc::new(AtomicUsize::new(0)),
        })
    }

    async fn spawn_writer<F>(opener: F) -> VesselResult<mpsc::Sender<DbJob>>
    where
        F: FnOnce() -> VesselResult<StorageDb> + Send + 'static,
    {
        let (tx, mut rx) = mpsc::channel::<DbJob>(ACTOR_QUEUE_CAPACITY);
        let (init_tx, init_rx) = oneshot::channel::<VesselResult<()>>();

        std::thread::Builder::new()
            .name("vessel-sqlite-writer".into())
            .spawn(move || {
                let mut db = match opener() {
                    Ok(db) => {
                        let _ = init_tx.send(Ok(()));
                        db
                    }
                    Err(err) => {
                        let _ = init_tx.send(Err(err));
                        return;
                    }
                };

                while let Some(job) = rx.blocking_recv() {
                    job(&mut db);
                }
            })
            .map_err(|err| VesselError::Storage(format!("spawn sqlite writer thread: {err}")))?;

        match init_rx.await {
            Ok(Ok(())) => Ok(tx),
            Ok(Err(err)) => Err(err),
            Err(_) => Err(VesselError::Storage(
                "sqlite writer terminated during initialization".into(),
            )),
        }
    }

    async fn spawn_reader<F>(idx: usize, opener: F) -> VesselResult<mpsc::Sender<ReadDbJob>>
    where
        F: FnOnce() -> VesselResult<StorageDb> + Send + 'static,
    {
        let (tx, mut rx) = mpsc::channel::<ReadDbJob>(ACTOR_QUEUE_CAPACITY);
        let (init_tx, init_rx) = oneshot::channel::<VesselResult<()>>();

        std::thread::Builder::new()
            .name(format!("vessel-sqlite-reader-{idx}"))
            .spawn(move || {
                let db = match opener() {
                    Ok(db) => {
                        let _ = init_tx.send(Ok(()));
                        db
                    }
                    Err(err) => {
                        let _ = init_tx.send(Err(err));
                        return;
                    }
                };

                while let Some(job) = rx.blocking_recv() {
                    job(&db);
                }
            })
            .map_err(|err| VesselError::Storage(format!("spawn sqlite reader thread: {err}")))?;

        match init_rx.await {
            Ok(Ok(())) => Ok(tx),
            Ok(Err(err)) => Err(err),
            Err(_) => Err(VesselError::Storage(
                "sqlite reader terminated during initialization".into(),
            )),
        }
    }

    /// Runs a write or transactional operation exclusively on the single SQLite writer thread.
    pub async fn execute<T, F>(&self, op: F) -> VesselResult<T>
    where
        T: Send + 'static,
        F: FnOnce(&mut StorageDb) -> VesselResult<T> + Send + 'static,
    {
        let (reply_tx, reply_rx) = oneshot::channel::<VesselResult<T>>();
        let job: DbJob = Box::new(move |db| {
            let _ = reply_tx.send(op(db));
        });

        self.tx
            .send(job)
            .await
            .map_err(|_| VesselError::Storage("sqlite actor channel closed".into()))?;

        reply_rx
            .await
            .map_err(|_| VesselError::Storage("sqlite actor dropped response".into()))?
    }

    /// Runs a read-only query on the concurrent WAL reader pool (or falls back to the writer thread for in-memory DBs).
    pub async fn execute_read<T, F>(&self, op: F) -> VesselResult<T>
    where
        T: Send + 'static,
        F: FnOnce(&StorageDb) -> VesselResult<T> + Send + 'static,
    {
        if !self.read_txs.is_empty() {
            let slot = self.read_cursor.fetch_add(1, Ordering::Relaxed) % self.read_txs.len();
            let (reply_tx, reply_rx) = oneshot::channel::<VesselResult<T>>();
            let job: ReadDbJob = Box::new(move |db| {
                let _ = reply_tx.send(op(db));
            });
            if self.read_txs[slot].send(job).await.is_ok()
                && let Ok(res) = reply_rx.await
            {
                return res;
            }
            return Err(VesselError::Storage(
                "sqlite reader pool unavailable".into(),
            ));
        }

        self.execute(move |db| op(db)).await
    }

    /// Convenience check returning the current migration version via the actor channel.
    pub async fn schema_version(&self) -> VesselResult<i64> {
        self.execute_read(|db| db.schema_version()).await
    }
}

#[cfg(test)]
mod tests {
    use tokio::task::JoinSet;
    use vessel_domain::VesselError;

    use super::StorageActor;
    use crate::map_sql_err;

    #[tokio::test]
    async fn serializes_concurrent_writes_without_busy_errors() {
        let actor = StorageActor::open_in_memory()
            .await
            .expect("spawn in-memory actor");
        assert_eq!(actor.schema_version().await.expect("schema version"), 6);

        let mut tasks = JoinSet::new();
        for idx in 0..16_u32 {
            let handle = actor.clone();
            tasks.spawn(async move {
                let key = format!("k_{idx}");
                let val = format!("\"v_{idx}\"");
                handle
                    .execute(move |db| {
                        db.conn()
                            .execute(
                                "INSERT INTO settings (key, value_json) VALUES (?1, ?2)",
                                (&key, &val),
                            )
                            .map_err(map_sql_err)?;
                        Ok(())
                    })
                    .await
            });
        }

        while let Some(res) = tasks.join_next().await {
            res.expect("task join").expect("db write");
        }

        let count: i64 = actor
            .execute_read(|db| {
                db.conn()
                    .query_row("SELECT COUNT(*) FROM settings", [], |row| row.get(0))
                    .map_err(map_sql_err)
            })
            .await
            .expect("count settings");
        assert_eq!(count, 16);

        let dup_err = actor
            .execute(|db| {
                db.conn()
                    .execute(
                        "INSERT INTO settings (key, value_json) VALUES ('k_0', '1')",
                        [],
                    )
                    .map_err(map_sql_err)?;
                Ok(())
            })
            .await
            .expect_err("duplicate PK must error cleanly without killing actor");
        assert!(matches!(dup_err, VesselError::Storage(_)));
        assert_eq!(actor.schema_version().await.expect("actor still alive"), 6);
    }
}
