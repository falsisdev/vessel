import { createClient, type Client } from '@libsql/client';
import { drizzle, type LibSQLDatabase } from 'drizzle-orm/libsql';
import { env } from '../env';
import * as schema from './schema';

let clientInstance: Client | null = null;
let dbInstance: LibSQLDatabase<typeof schema> | null = null;

export function getDb(): LibSQLDatabase<typeof schema> {
  if (!dbInstance) {
    clientInstance = createClient({
      url: env.tursoUrl,
      authToken: env.tursoToken || undefined,
    });
    dbInstance = drizzle(clientInstance, { schema });
  }
  return dbInstance;
}

export * from './schema';
