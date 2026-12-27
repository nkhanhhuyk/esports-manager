"""Measure 1v2 situations in Skybox's CS:GO snapshot CSV. See MATCH_BENCHMARKS.md."""
from collections import Counter
from csv import DictReader
from io import TextIOWrapper
from pathlib import Path
import sys
from zipfile import ZipFile


def measure(rows):
    total = Counter()
    won = Counter()
    for row in rows:
        ct = int(float(row["ct_players_alive"]))
        t = int(float(row["t_players_alive"]))
        if (ct, t) not in [(1, 2), (2, 1)]:
            continue
        lone = "CT" if ct == 1 else "T"
        plant = "after plant" if row["bomb_planted"] == "True" else "before plant"
        assert row["round_winner"] in {"CT", "T"}
        for label in ("all", plant, f"{lone} alone", f"{lone} alone {plant}"):
            total[label] += 1
            won[label] += int(row["round_winner"] == lone)
    print(f"Across {rows.line_num - 1} rows")
    for label, n in total.items():
        print(f"{label:24} {won[label]}/{n}  {won[label] / n:.2%}")


if __name__ == "__main__":
    with ZipFile(Path(sys.argv[1])) as archive:
        with archive.open("csgo_round_snapshots.csv") as source:
            measure(DictReader(TextIOWrapper(source, encoding="utf-8")))
