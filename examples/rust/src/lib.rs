use serde_json::Value;
use std::{collections::{HashMap, HashSet}, fs, path::{Path, PathBuf}};

fn read(folder: &Path, file: &str) -> Option<Value> {
    let bytes = fs::read(folder.join(file)).ok()?;
    serde_json::from_slice(&bytes).ok()
}

pub struct Snapshot {
    pub id: String,
    pub captured_at: String,
    pub counts: HashMap<u64, u64>,
    pub total: u64,
}

pub fn accounts(root: &Path) -> std::io::Result<Vec<PathBuf>> {
    let mut found = Vec::new();
    for entry in fs::read_dir(root)? {
        let entry = entry?;
        if entry.file_type()?.is_dir() && entry.path().join("manifest.json").is_file() {
            found.push(entry.path());
        }
    }
    Ok(found)
}

#[derive(Default)]
pub struct Watcher(Option<String>);
impl Watcher {
    pub fn poll(&mut self, folder: &Path) -> Result<Option<Snapshot>, &'static str> {
        let current = snapshot(folder).ok_or("unavailable capture")?;
        if self.0.as_ref() == Some(&current.id) { return Ok(None); }
        self.0 = Some(current.id.clone());
        Ok(Some(current))
    }
}

pub fn snapshot(folder: &Path) -> Option<Snapshot> {
    let index = read(folder, "manifest.json")?;
    let data = read(folder, "holdings.json")?;
    if index["schema_version"] != 1 || data["schema_version"] != 1 {
        return None;
    }
    if index["file"] != "holdings.json" || data.get("file").is_some() {
        return None;
    }
    for key in ["login_id", "capture_id", "captured_at", "plugin_version"] {
        if data[key].as_str()?.is_empty() || index[key] != data[key] {
            return None;
        }
    }
    let mut counts = HashMap::new();
    for key in ["bank", "inventory", "equipment"] {
        let section = &data["datasets"][key];
        if section["status"] != "observed" || index["datasets"][key]["status"] != "observed" {
            return None;
        }
        let meta = &index["datasets"][key];
        if meta.get("items").is_some() || meta["last_observed"] != data["captured_at"]
            || section["last_observed"] != data["captured_at"] {
            return None;
        }
        let mut slots = HashSet::new();
        for item in section["items"].as_array()? {
            let id = item["id"].as_u64()?;
            let qty = item["quantity"].as_u64()?;
            let owned = item["owned_quantity"].as_u64()?;
            let placeholder = match item.get("placeholder") {
                Some(flag) => flag.as_bool()?,
                None => false,
            };
            if !slots.insert(item["slot"].as_u64()?) || qty == 0 || id == 0
                || owned != (if placeholder { 0 } else { qty }) {
                return None;
            }
            if owned > 0 {
                let count = counts.entry(id).or_insert(0u64);
                *count = count.checked_add(owned)?;
            }
        }
    }
    let total = counts.values().copied().try_fold(0u64, u64::checked_add)?;
    Some(Snapshot { id: data["capture_id"].as_str()?.to_owned(),
        captured_at: data["captured_at"].as_str()?.to_owned(), counts, total })
}


#[test]
fn watch_complete_captures() {
    let root = Path::new("../fixtures");
    assert_eq!(accounts(root).unwrap().len(), 2);
    let folder = root.join("Juniper");
    let mut watcher = Watcher::default();
    assert_eq!(watcher.poll(&folder).unwrap().unwrap().counts[&42], 7);
    assert!(watcher.poll(&folder).unwrap().is_none());
    assert!(watcher.poll(&root.join("Pebble")).is_err());
}
