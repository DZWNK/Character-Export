"""Check a packing list against one complete local export. No network or game client."""
import argparse
from pathlib import Path

from holdings import CONTAINERS, read_capture, section_counts, totals


def check_item(folder, item_id, needed):
    if item_id < 1 or needed < 1:
        raise ValueError("Use a positive canonical item ID and target quantity.")
    capture = read_capture(folder)
    # Validate the whole capture before showing a single ownership number.
    owned = totals(capture)[item_id]
    locations = [
        f"{name} {section_counts(name, capture['datasets'][name])[item_id]}"
        for name in CONTAINERS
    ]
    return (f"Snapshot {capture['captured_at']}\n"
            f"Item {item_id} | " + " | ".join(locations) + "\n"
            f"Owned {owned} | Target {needed} | Missing {max(0, needed - owned)}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path, help="Character folder containing manifest.json and holdings.json")
    parser.add_argument("item_id", type=int, help="Canonical item ID")
    parser.add_argument("needed", type=int, help="Target quantity")
    args = parser.parse_args()
    try:
        print(check_item(args.folder, args.item_id, args.needed))
    except (OSError, ValueError, RuntimeError, KeyError, TypeError, AttributeError) as error:
        parser.exit(1, f"Count unavailable. {error}\n")


if __name__ == "__main__":
    main()
