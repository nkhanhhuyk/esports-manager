"""Aggregate opposing-side kill and hit distributions from local CS2 demo extracts.

Run python3 v3/tools/kill-profile.py PATH_TO_EVENT. Requires DuckDB locally.
See docs/V3/MATCH_BENCHMARKS.md for the event and family mapping.
"""
from pathlib import Path
import argparse
import duckdb

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("event", type=Path, help="Extracted directory for one event")
event = parser.parse_args().event
pairs = sorted(event.rglob("kills.parquet"))
if not pairs or any(not p.with_name("damages.parquet").is_file() for p in pairs):
    parser.error("Expected paired kills.parquet and damages.parquet in each map directory")

family = """
case
 when weapon in ('awp','ssg08','scar20','g3sg1') then 'scope'
 when weapon in ('ak47','m4a1','m4a1_silencer','m4a1_silencer_off','galilar','aug','sg556',
                 'famas','m249','negev') then 'rifle'
 when weapon in ('glock','p250','deagle','usp_silencer','usp_silencer_off','elite','hkp2000',
                 'tec9','fiveseven','cz75a','revolver') then 'pistol'
 when weapon in ('ump45','mp9','mac10','mp7','mp5sd','p90','bizon') then 'SMG'
 when weapon in ('xm1014','nova','mag7','sawedoff') then 'shotgun'
 else 'other' end
"""
db = duckdb.connect()
for table, head in (("kills", "headshot"), ("damages", "hitgroup='head'")):
    files = [str(p.with_name(table + ".parquet")) for p in pairs]
    db.execute(f"""create or replace temp table sample as
        select weapon, hitgroup, ({head})::int as head, {family} as family
        from read_parquet(?,union_by_name=true)
        where attacker_side<>victim_side""", [files])
    print(table, len(files), "segments")
    for row in db.execute("""select coalesce(family,'total'),count(*),sum(head),
          round(100*count(*)/(select count(*) from sample),2),round(100*avg(head),2)
          from sample group by grouping sets((family),()) order by count(*) desc""").fetchall():
        print("%-9s %6d events %5d heads %6.2f%% share %5.2f%% heads" % row)
    print("Other", db.execute("select weapon,count(*) from sample where family='other' group by 1").fetchall())
    print("Firearms", db.execute("select hitgroup,count(*) from sample where family<>'other' group by 1").fetchall())
