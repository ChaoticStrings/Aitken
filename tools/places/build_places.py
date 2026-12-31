#!/usr/bin/env python3
"""Build the places.csv that Luna uses to name session folders by where a ride started and
stopped (session_20261231_081500_Kothrud-to-Baner).

The app never geocodes online: Android's Geocoder would send every ride's start and end to
Google, which breaks the "no data leaves the device" architecture invariant. Instead the owner
keeps this small file in the backup folder the app writes to (Syncthing carries it to the
phone), and the app looks up the nearest listed place, offline, when a ride stops.

Input is a GeoNames country dump (https://download.geonames.org/export/dump/, e.g. IN.zip;
CC BY 4.0), cut down to a circle around where you ride, plus an optional file of your own
places in the same format the app reads (name,lat,lon[,radius_m]). Your own places come first
and win when they are nearer; give them a small radius (say 150 m) so "Home" never swallows
the neighbourhood around it.

    python3 tools/places/build_places.py ~/Downloads/IN.zip --center 18.52,73.85 \
        --radius-km 40 --own ~/my_places.csv -o ~/places.csv

Then copy places.csv into the root of the backup folder (the one holding session_* folders).
The output can name your home, so it is refused inside a git checkout: the repo is public.

Standard library only, like Datasets/.
"""
import argparse
import io
import math
import os
import sys
import zipfile
from typing import Iterable, List, NamedTuple, Optional, TextIO, Tuple

# GeoNames feature codes for places people live or name, under feature class P. Left out:
# PPLH (historical), PPLQ (abandoned), PPLW (destroyed), PPLCH (historical capital): a ride
# named after a village that no longer exists helps no one.
KEEP_CODES = {"PPL", "PPLA", "PPLA2", "PPLA3", "PPLA4", "PPLA5", "PPLC", "PPLG", "PPLL",
              "PPLR", "PPLS", "PPLX", "STLMT"}

# Two GeoNames entries with the same name this close are one place listed twice (a PPLX and
# a PPL for the same suburb is common); farther apart they are genuinely different villages.
DEDUPE_M = 1_000.0


class PlaceRow(NamedTuple):
    name: str
    lat: float
    lon: float
    radius_m: Optional[float]
    population: int = 0


def distance_m(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    """Haversine, mean Earth radius: the same formula as PlaceIndex.distanceM in the app."""
    r = 6_371_008.8
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp, dl = p2 - p1, math.radians(lon2 - lon1)
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(min(1.0, max(0.0, h))))


def clean_name(name: str) -> str:
    # The app's places.csv has no quoting, so a comma would split the row.
    return " ".join(name.replace(",", " ").split())


def read_geonames(f: TextIO) -> Iterable[PlaceRow]:
    """Populated places from a GeoNames dump (19 tab-separated columns). The ASCII name is
    preferred because the app reduces names to Latin letters for folder names anyway."""
    for line in f:
        cols = line.rstrip("\n").split("\t")
        if len(cols) < 15 or cols[6] != "P" or cols[7] not in KEEP_CODES:
            continue
        try:
            lat, lon = float(cols[4]), float(cols[5])
            pop = int(cols[14] or 0)
        except ValueError:
            continue
        name = clean_name(cols[2] or cols[1])
        if name:
            yield PlaceRow(name, lat, lon, None, pop)


def read_own(f: TextIO) -> List[PlaceRow]:
    """The owner's places, in the app's format; broken rows are skipped like the app does."""
    rows = []
    for i, line in enumerate(f):
        line = line.strip().lstrip("\ufeff")
        if not line or line.startswith("#"):
            continue
        cells = [c.strip() for c in line.split(",")]
        if i == 0 and cells[0].lower() == "name":
            continue
        try:
            lat, lon = float(cells[1]), float(cells[2])
            radius = float(cells[3]) if len(cells) > 3 and cells[3] else None
        except (ValueError, IndexError):
            continue
        if cells[0] and -90 <= lat <= 90 and -180 <= lon <= 180:
            rows.append(PlaceRow(clean_name(cells[0]), lat, lon, radius))
    return rows


def build(geonames: Iterable[PlaceRow], center: Tuple[float, float], radius_km: float,
          own: List[PlaceRow]) -> List[PlaceRow]:
    """Own places first, then GeoNames places within radius_km of center, one per name per km
    (the most populous one kept)."""
    clat, clon = center
    kept: List[PlaceRow] = []
    for row in geonames:
        if distance_m(clat, clon, row.lat, row.lon) > radius_km * 1000:
            continue
        twin = next((i for i, k in enumerate(kept)
                     if k.name == row.name and distance_m(k.lat, k.lon, row.lat, row.lon) <= DEDUPE_M), None)
        if twin is None:
            kept.append(row)
        elif row.population > kept[twin].population:
            kept[twin] = row
    return list(own) + kept


def write_csv(rows: List[PlaceRow], out: TextIO) -> None:
    out.write("name,lat,lon,radius_m\n")
    for r in rows:
        radius = "" if r.radius_m is None else f"{r.radius_m:g}"
        out.write(f"{r.name},{r.lat:.5f},{r.lon:.5f},{radius}\n")


def open_dump(path: str) -> TextIO:
    """A plain GeoNames .txt, or the country .zip GeoNames publishes (IN.zip holds IN.txt)."""
    if path.lower().endswith(".zip"):
        z = zipfile.ZipFile(path)
        member = next(n for n in z.namelist() if n.lower().endswith(".txt") and "readme" not in n.lower())
        return io.TextIOWrapper(z.open(member), encoding="utf-8")
    return open(path, encoding="utf-8")


def inside_git_checkout(path: str) -> bool:
    d = os.path.dirname(os.path.abspath(path))
    while True:
        if os.path.exists(os.path.join(d, ".git")):
            return True
        parent = os.path.dirname(d)
        if parent == d:
            return False
        d = parent


def main(argv: Optional[List[str]] = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("dump", help="GeoNames country dump: IN.zip or IN.txt")
    ap.add_argument("--center", required=True, help="lat,lon of the middle of where you ride")
    ap.add_argument("--radius-km", type=float, default=40.0, help="keep places this close to --center (default 40)")
    ap.add_argument("--own", help="your own places: name,lat,lon[,radius_m]")
    ap.add_argument("-o", "--output", required=True, help="where to write places.csv (not inside the repo)")
    a = ap.parse_args(argv)

    if inside_git_checkout(a.output):
        print(f"refusing to write {a.output}: it is inside a git checkout, and places.csv can name your home",
              file=sys.stderr)
        return 2
    clat, clon = (float(x) for x in a.center.split(","))
    own: List[PlaceRow] = []
    if a.own:
        with open(a.own, encoding="utf-8") as f:
            own = read_own(f)
    with open_dump(a.dump) as f:
        rows = build(read_geonames(f), (clat, clon), a.radius_km, own)
    with open(a.output, "w", encoding="utf-8", newline="\n") as out:
        write_csv(rows, out)
    print(f"wrote {len(rows)} places ({len(own)} of your own) to {a.output}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
