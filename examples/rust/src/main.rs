use std::{env, path::Path, process};

fn main() {
    let folder = env::args_os().nth(1).unwrap_or_else(|| {
        eprintln!("Usage: read-holdings ACCOUNT_DIRECTORY");
        process::exit(2);
    });
    if let Some(s) = read_holdings::snapshot(Path::new(&folder)) {
        println!("{} {}", s.counts.len(), s.total);
        return;
    }
    eprintln!("Missing, stale or invalid holdings pair");
    process::exit(1);
}
