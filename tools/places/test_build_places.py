"""Tests for build_places.py. Run from the repo root:
    python3 -m unittest discover -s tools/places

GeoNames rows are hand-written in the real 19-column, tab-separated layout; the places are
fictional. Distances: 0.01 degree of latitude is 1.11 km.
"""
import io
import os
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, os.path.dirname(__file__))
import build_places as bp  # noqa: E402


def gn(gid, name, ascii_name, lat, lon, fclass="P", fcode="PPL", pop=0):
    cols = [str(gid), name, ascii_name, "", str(lat), str(lon), fclass, fcode, "IN", "", "16",
            "", "", "", str(pop), "", "560", "Asia/Kolkata", "2024-01-01"]
    return "\t".join(cols)


DUMP = "\n".join([
    gn(1, "Alphapur", "Alphapur", 18.50, 73.80, fcode="PPLX", pop=5000),
    gn(2, "Bētaner", "Betaner", 18.52, 73.80, pop=200),
    gn(3, "Gamma Hill", "Gamma Hill", 18.51, 73.80, fclass="T", fcode="HLL"),   # a hill, not a place
    gn(4, "Old Delta", "Old Delta", 18.53, 73.80, fcode="PPLQ"),                # abandoned
    gn(5, "Faraway", "Faraway", 19.50, 73.80, fcode="PPL"),                     # 111 km out
    gn(6, "Alphapur", "Alphapur", 18.503, 73.80, fcode="PPL", pop=40),          # duplicate name 333 m away
    gn(7, "Comma, Town", "Comma, Town", 18.54, 73.80, fcode="PPL"),
    "",
]) + "\n"


class ReadGeonames(unittest.TestCase):
    def test_keeps_populated_places_only_and_prefers_the_ascii_name(self):
        rows = list(bp.read_geonames(io.StringIO(DUMP)))
        names = [r.name for r in rows]
        self.assertEqual(names, ["Alphapur", "Betaner", "Faraway", "Alphapur", "Comma Town"])

    def test_skips_rows_with_too_few_columns_or_bad_numbers(self):
        bad = "1\tX\tX\t\tnotanumber\t73.8\tP\tPPL\n2\tshort\n"
        self.assertEqual(list(bp.read_geonames(io.StringIO(bad))), [])


class Build(unittest.TestCase):
    def test_filters_by_distance_dedupes_names_and_puts_own_places_first(self):
        own = [bp.PlaceRow("Home", 18.501, 73.80, 200.0)]
        rows = bp.build(bp.read_geonames(io.StringIO(DUMP)), center=(18.50, 73.80), radius_km=40, own=own)
        self.assertEqual([r.name for r in rows], ["Home", "Alphapur", "Betaner", "Comma Town"])
        # of the two Alphapurs 333 m apart, the bigger one (population 5000) is kept
        self.assertEqual(rows[1].lat, 18.50)

    def test_same_name_far_apart_is_two_places(self):
        dump = gn(1, "Wadi", "Wadi", 18.50, 73.80) + "\n" + gn(2, "Wadi", "Wadi", 18.55, 73.80) + "\n"
        rows = bp.build(bp.read_geonames(io.StringIO(dump)), center=(18.5, 73.8), radius_km=40, own=[])
        self.assertEqual(len(rows), 2)


class OwnPlaces(unittest.TestCase):
    def test_reads_the_same_format_the_app_reads(self):
        text = "name,lat,lon,radius_m\n# mine\nHome,18.5,73.8,150\nPump,18.51,73.81\nbroken,,\n"
        rows = bp.read_own(io.StringIO(text))
        self.assertEqual([(r.name, r.radius_m) for r in rows], [("Home", 150.0), ("Pump", None)])


class Output(unittest.TestCase):
    def test_writes_header_and_rows_the_app_can_parse(self):
        out = io.StringIO()
        bp.write_csv([bp.PlaceRow("Home", 18.5, 73.8, 150.0), bp.PlaceRow("Betaner", 18.52, 73.8, None)], out)
        self.assertEqual(out.getvalue(), "name,lat,lon,radius_m\nHome,18.50000,73.80000,150\nBetaner,18.52000,73.80000,\n")

    def test_opens_the_country_zip_geonames_publishes(self):
        with tempfile.TemporaryDirectory() as d:
            path = os.path.join(d, "IN.zip")
            with zipfile.ZipFile(path, "w") as z:
                z.writestr("readme.txt", "not data")
                z.writestr("IN.txt", DUMP)
            with bp.open_dump(path) as f:
                self.assertEqual(len(list(bp.read_geonames(f))), 5)

    def test_refuses_to_write_inside_a_git_checkout(self):
        here = os.path.dirname(os.path.abspath(__file__))
        self.assertTrue(bp.inside_git_checkout(os.path.join(here, "places.csv")))
        with tempfile.TemporaryDirectory() as d:
            self.assertFalse(bp.inside_git_checkout(os.path.join(d, "places.csv")))


if __name__ == "__main__":
    unittest.main()
