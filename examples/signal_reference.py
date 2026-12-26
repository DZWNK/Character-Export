"""Keep the field reference in step with the explicit Java allowlists."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/com/dzwnk/exporter"
TARGET = ROOT / "docs/signals.md"


def lines():
    yield "# Raw field reference"
    yield ""
    yield "RuneLite 1.13.10 game variable names, reviewed 2026-12-26. Interpret these"
    yield "with the [coverage catalogue](coverage.md). The tables identify sources."
    yield "They do not verify live interface meanings. Rebuild with"
    yield "`python3 examples/signal_reference.py --write` after changing allowlists."
    yield ""
    files = {"slayer_profile": "SlayerProfile", "unlocks": "Unlocks", "storage_signals": "StorageSignals",
             "farming": "Farming", "farming areas": "PatchAreas", "bosses": "Bosses", "house": "House",
             "kingdom": "Kingdom", "rewards": "Rewards"}
    for title, name in files.items():
        yield "## " + title
        yield ""
        yield "| Field | Client variable |"
        yield "|---|---|"
        prefix = ""
        fields = {}
        if name == "SlayerProfile":
            fields.update({"points": "VarbitID.SLAYER_POINTS", "streaks.regular": "VarbitID.SLAYER_TASKS_COMPLETED",
                           "streaks.wilderness": "VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED",
                           "streaks.mortimer": "VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED"})
        if name == "Unlocks":
            fields["auto_weed_raw"] = "VarbitID.FARMING_BLOCKWEEDS"
        if name == "Farming":
            fields["contract_raw"] = "VarPlayerID.FARMGUILD_CONTRACT"
        for line in (JAVA / (name + ".java")).read_text(encoding="utf-8").splitlines():
            group = re.search(r'\.group\("(\w+)"', line)
            area = re.search(r'area\(\d+, "(\w+)"', line)
            if group:
                prefix = group[1] + "."
            if area:
                prefix = "areas." + area[1] + ".patches."
            for field, source in re.findall(r'\.(?:bit|varp)\("(\w+)", (\w+\.\w+)\)', line):
                fields[prefix + field] = source
            for group, field, source in re.findall(r'add\("(\w+)", "(\w+)", (\w+\.\w+)\)', line):
                fields[f"raw.{group}.{field}"] = source
            for field, source in re.findall(r'"(\w+)", (VarPlayerID.BIRDHOUSE_TRANSMIT_\w+)', line):
                fields[f"birdhouses.{field}.raw"] = source
        if not fields:
            raise ValueError(name)
        for key, value in sorted(fields.items()):
            yield f"| `{key}` | `{value}` |"
        yield ""


def check():
    text = "\n".join(lines())
    if TARGET.read_text(encoding="utf-8") != text:
        raise ValueError("Raw field reference needs regeneration")


if __name__ == "__main__":
    if sys.argv[1:] == ["--write"]:
        TARGET.write_text("\n".join(lines()), encoding="utf-8")
    check()
