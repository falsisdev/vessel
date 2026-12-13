//! Built-in first-party plugins embedded directly into the Vessel engine binary.

use std::collections::BTreeMap;

use vessel_domain::VesselResult;
use vessel_plugin_rt::{LoadedPackage, load_builtin_package};

pub const BUILTIN_SOURCE_TYPE: &str = "builtin";
pub const SUBTITLES_CONTAINER_ID: &str = "subtitles-container";
pub const TITLES_CONTAINER_ID: &str = "titles-container";

const SUBTITLES_CONTAINER_MANIFEST: &str = include_str!("subtitles_container/manifest.json");
const SUBTITLES_CONTAINER_INDEX: &str = include_str!("subtitles_container/index.ts");

const TITLES_CONTAINER_MANIFEST: &str = include_str!("titles_container/manifest.json");
const TITLES_CONTAINER_INDEX: &str = include_str!("titles_container/index.ts");

/// Returns all built-in plugins that Vessel provisions automatically on startup.
pub fn builtin_packages() -> VesselResult<Vec<LoadedPackage>> {
    let mut sub_files = BTreeMap::new();
    sub_files.insert("index.ts".to_owned(), SUBTITLES_CONTAINER_INDEX.to_owned());
    let subtitles_pkg = load_builtin_package(SUBTITLES_CONTAINER_MANIFEST, sub_files)?;

    let mut titles_files = BTreeMap::new();
    titles_files.insert("index.ts".to_owned(), TITLES_CONTAINER_INDEX.to_owned());
    let titles_pkg = load_builtin_package(TITLES_CONTAINER_MANIFEST, titles_files)?;

    Ok(vec![subtitles_pkg, titles_pkg])
}
