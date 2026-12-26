use serde_json::Value;
use std::{collections::{HashMap, HashSet}, env, fs, path::Path, process};

fn read(folder: &Path, file: &str) -> Option<Value> {
    let bytes = fs::read(folder.join(file)).ok()?;
    serde_json::from_slice(&bytes).ok()
}

fn totals(folder: &Path) -> Option<HashMap<u64, u64>> {
    let index = read(folder, "manifest.json")?;
    let data = read(folder, "holdings.json")?;
    if index["schema_version"] != 1 || data["schema_version"] != 1 {
        return None;
    }
    for key in ["login_id", "capture_id"] {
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
    Some(counts)
}

fn main() {
    let folder = env::args_os().nth(1).unwrap_or_else(|| {
        eprintln!("Usage: read-holdings ACCOUNT_DIRECTORY");
        process::exit(2);
    });
    if let Some(counts) = totals(Path::new(&folder)) {
        if let Some(total) = counts.values().copied().try_fold(0u64, u64::checked_add) {
            println!("{} {}", counts.len(), total);
            return;
        }
    }
    eprintln!("Missing, stale or invalid holdings pair");
    process::exit(1);
}
