"""Tests for the contract importers: Datasets/tools/contracts.py (shared parsing), nhai_pdf.py and worldbank_awards.py.
Every row here is FICTIONAL. The cell layouts copy what the real files look like (NHAI status PDF of
01-Oct-2025 and Jan-2025, World Bank DS01137 CSV of 2026-12-31), as read on the owner's PC on 2027-01-01
(docs/data/REGISTER_RUN_2027-01-01.md).

    python3 -m unittest discover -s Datasets/tests -v
"""
import importlib.util, pathlib, sys, unittest

HERE = pathlib.Path(__file__).resolve().parent
TOOLS = HERE.parent / "tools"
sys.path.insert(0, str(TOOLS))


def load(name):
    spec = importlib.util.spec_from_file_location(name, TOOLS / f"{name}.py")
    m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m); return m


ct, nhai, wb = load("contracts"), load("nhai_pdf"), load("worldbank_awards")


def spans(text):
    return [(c["start_km"], c["end_km"]) for c in ct.parse_chainages(text)]


class Chainage(unittest.TestCase):
    """Chainage is km + metres. '865+350' is 865 km 350 m = 865.35, not 865.350 read as a decimal of 350."""

    def test_bracketed_range(self):
        self.assertEqual(spans("Fictional Expressway (Pkg XII) [Km. 50.700 to Km. 77.000] (Aaa - Bbb)"), [(50.7, 77.0)])

    def test_plus_notation_and_missing_second_keyword(self):
        self.assertEqual(spans("Test Section km 725.000 to 865+350"), [(725.0, 865.35)])

    def test_slash_notation_with_dash(self):
        self.assertEqual(spans("Four laning of Test section from Km 20/400- Km 131/200"), [(20.4, 131.2)])

    def test_point_chainages_are_zero_length(self):
        # a point job (an underpass, a foot bridge) is a zero-length span: start == end
        self.assertEqual(spans("Vehicular Underpass at Ch. 863.200 on Test Section"), [(863.2, 863.2)])
        self.assertEqual(spans("FOB at Km 842+680 near Test Chowk"), [(842.68, 842.68)])
        self.assertEqual(spans("Bridge on Test River Ch.837+063"), [(837.063, 837.063)])

    def test_metres_are_thousandths(self):
        self.assertEqual(spans("at Km 12+68"), [(12.068, 12.068)])      # +68 is 68 m

    def test_words_between_a_range(self):
        # "Aaa (Design Km 32.910) to Bbb (Design Km 89.090)": the two ends sit in separate brackets
        self.assertEqual(spans("from Aaa (Border) (Design Km 32.910) to Bbb (Design Km 89.090) section"), [(32.91, 89.09)])

    def test_negative_start_km(self):
        # a real expressway starts before its zero point: "Km -0.600 to Km 5.300" is 5.9 km, not a point at 5.3
        self.assertEqual(spans("Fictional Expressway Km -0.600 to Km 5.300"), [(-0.6, 5.3)])

    def test_negative_start_in_plus_notation(self):
        self.assertEqual(spans("from Km -0+342 to Km 20+223"), [(-0.342, 20.223)])

    def test_a_length_is_not_a_chainage(self):
        # "length km 140.350" is how long the project is, not where: it must not become a point at km 140.35
        self.assertEqual(spans("Aaa - Bbb section Km 725.000 to Km 865.350 (length km 140.350)"), [(725.0, 865.35)])
        self.assertEqual(spans("Service road, Length Km. 1.605, at Ch.837+063"), [(837.063, 837.063)])

    def test_reversed_range_is_ordered(self):
        self.assertEqual(spans("Km 77.000 to Km 50.700"), [(50.7, 77.0)])

    def test_two_points_joined_by_and_stay_points(self):
        self.assertEqual(spans("FOB at Km 10.500 and VUP at Km 20.000"), [(10.5, 10.5), (20.0, 20.0)])

    def test_blackspot_ids_lanes_and_nh_numbers_are_not_chainage(self):
        self.assertEqual(spans("Blackspots (MH-04-27) and (MH-04-26) on NH-48, 6L"), [])


class Refs(unittest.TestCase):
    def test_column_forms(self):
        self.assertEqual(ct.highway_refs("48", ""), ["NH-48"])
        self.assertEqual(ct.highway_refs("353 B", ""), ["NH-353B"])
        self.assertEqual(ct.highway_refs("4 [New NH-48]", ""), ["NH-48"])     # OSM carries the new number
        self.assertEqual(ct.highway_refs("48 & 65", ""), ["NH-48", "NH-65"])
        self.assertEqual(ct.highway_refs("NE 4", ""), ["NE-4"])

    def test_title_is_the_fallback(self):
        self.assertEqual(ct.highway_refs("", "Rehabilitation of Aaa - Bbb Section (km 0.000 to 30.000) of NH-158 in the State of Rajasthan"), ["NH-158"])
        self.assertEqual(ct.highway_refs(None, "widening of NH 70 and NH70A"), ["NH-70", "NH-70A"])
        self.assertEqual(ct.highway_refs("", "rural road from Aaa to Bbb"), [])


class States(unittest.TestCase):
    def test_names_to_codes(self):
        self.assertEqual(ct.state_codes("Maharashtra"), ["MH"])
        self.assertEqual(ct.state_codes("Gujarat,\nMaharashtra"), ["GJ", "MH"])
        self.assertEqual(ct.state_codes("Jammu & Kashmir"), ["JK"])
        self.assertEqual(ct.state_codes("Telangana"), ["TS"])
        self.assertEqual(ct.state_codes("Orissa"), ["OD"])

    def test_names_wrapped_inside_a_cell(self):
        # the PDF wraps long names: "Himachal\nPradesh" and "Jammu and\nKashmir" are one state each
        self.assertEqual(ct.state_codes("Himachal\nPradesh"), ["HP"])
        self.assertEqual(ct.state_codes("Jammu and\nKashmir"), ["JK"])
        self.assertEqual(ct.state_codes("Punjab, Himachal\nPradesh"), ["PB", "HP"])
        self.assertEqual(ct.state_codes("Gujarat\nMaharashtra"), ["GJ", "MH"])        # two names, one per line

    def test_cut_off_cells_do_not_guess(self):
        # Jan-2025 PDF cells lose letters at the edge: "ujarat, Maharashtr". Only a whole name counts.
        self.assertEqual(ct.state_codes("ujarat, Maharashtr"), [])

    def test_state_in_free_text(self):
        self.assertEqual(ct.state_codes_in_text("Aaa - Bbb Section of NH-70 in the State of Himachal Pradesh"), ["HP"])
        self.assertEqual(ct.state_codes_in_text("India Fictional Madhya Pradesh Rural Connectivity Project"), ["MP"])
        self.assertEqual(ct.state_codes_in_text("a road somewhere"), [])


class Dates(unittest.TestCase):
    def test_day_first(self):
        self.assertEqual(ct.iso_date("15/10/2020"), "2020-10-15")
        self.assertEqual(ct.iso_date("08-02-2022"), "2022-02-08")
        self.assertEqual(ct.iso_date("2019-08-22T00:00:00"), "2019-08-22")
        self.assertIsNone(ct.iso_date("31/02/2020"))
        self.assertIsNone(ct.iso_date("-"))


OCT_HEADER = ["Sr.\nNo.", "Project Name", "NH(New)", "Total\nLength", "LOA Date -\nCivil Work",
              "Appointed Date/Start\nDate-Contractor", "Lanes", "Concessionaire", "State"]
JAN_HEADER = ["Sr. No.", "Project Name", "NH (New)", "Length", "Mode", "Appointed Date", "Contractor/\nConcessionaire", "State"]
META = {"edition": "2025-10", "status": "Under construction (NHAI status 01-Oct-2025)", "url": "https://example.invalid/nhai.pdf"}


class NhaiRows(unittest.TestCase):
    def setUp(self):
        self.pages = [
            [OCT_HEADER,
             ["1", "Fictional Expressway (Pkg XII) [Km. 50.700 to Km. 77.000] (Aaa - Bbb)", "NE 4", "26.3", "15/10/2020", "23/03/2022", "8L",
              "Fictional Expressway P2P1 Private\nLimited", "Maharashtra"],
             ["2", "Underpass at Ch. 863.200 on Aaa-Bbb Section of NH-48", "48", "1.8", "17/02/2025", "25/04/2025", "6L", "", "Maharashtra"]],
            [OCT_HEADER,                                                            # the header repeats on every page
             ["3", "Four laning of Ccc - Ddd section km 10.000 to 40+500", "", "30.5", "01/01/2021", "01/06/2021", "4L",
              "M/s Fictional Roadways\nPvt. Ltd.", "Gujarat,\nMaharashtra"],
             ["Total", "", "", "58.2", "", "", "", "", ""]],
        ]
        self.recs, self.funnel = nhai.parse_tables(self.pages, META)

    def test_one_record_per_row_and_state(self):
        self.assertEqual([r["record_id"] for r in self.recs], ["nhai:2025-10:1", "nhai:2025-10:2", "nhai:2025-10:3:GJ", "nhai:2025-10:3:MH"])

    def test_cells_are_joined_and_tidied(self):
        r = self.recs[0]
        self.assertEqual(r["contractor"], "Fictional Expressway P2P1 Private Limited")
        self.assertEqual((r["state_code"], r["highway_refs"], r["chainages"]), ("MH", ["NE-4"], [{"start_km": 50.7, "end_km": 77.0}]))
        self.assertEqual((r["start_date"], r["award_date"], r["length_km"], r["lanes"]), ("2022-03-23", "2020-10-15", 26.3, "8L"))
        self.assertEqual((r["lifecycle_status"], r["source_url"], r["reference_value"]),
                         (META["status"], META["url"], "NHAI status 2025-10, Sr. 1"))

    def test_empty_contractor_is_kept_but_blank(self):
        # a row with no contractor is still a real project; build_highways drops it, as it drops MoRTH's
        self.assertEqual(self.recs[1]["contractor"], "")

    def test_ref_falls_back_to_title(self):
        self.assertEqual(self.recs[2]["highway_refs"], [])                  # title names no NH
        self.assertEqual(self.recs[1]["highway_refs"], ["NH-48"])           # column says 48

    def test_funnel(self):
        self.assertEqual(self.funnel, {"header_rows": 2, "rows": 3, "skipped_non_numeric": 1, "no_contractor": 1, "no_state": 0,
                                       "outside_india": 0, "multi_state_rows": 1, "records": 4, "with_chainage": 3, "in_maharashtra": 3})

    def test_jan_2025_layout(self):
        recs, f = nhai.parse_tables([[JAN_HEADER, ["7", "Aaa - Bbb (Km 5.000 to Km 9.000)", "65", "4", "HAM", "01/02/2023",
                                                   "Fictional Infra\nLimited", "ujarat, Maharashtr"]]], META)
        self.assertEqual(recs, [])                                          # cut-off state: not guessed, counted
        self.assertEqual((f["rows"], f["no_state"]), (1, 1))
        recs, _ = nhai.parse_tables([[JAN_HEADER, ["7", "Aaa - Bbb (Km 5.000 to Km 9.000)", "65", "4", "HAM", "01/02/2023",
                                                   "Fictional Infra\nLimited", "Karnataka"]]], META)
        self.assertEqual((recs[0]["contractor"], recs[0]["mode"], recs[0]["start_date"], recs[0]["award_date"]),
                         ("Fictional Infra Limited", "HAM", "2023-02-01", None))

    def test_title_rows_above_the_header_are_skipped(self):
        # every real page starts with a banner row ("Under Implementation / Status as on 01-Oct-2025") above the header
        recs, f = nhai.parse_tables([[["Under Implementation", None, None, "Status as on 01-Oct-2025"], OCT_HEADER,
                                      ["9", "Aaa - Bbb", "48", "2", "", "", "", "Fictional Infra Ltd", "Maharashtra"]]], META)
        self.assertEqual(([r["record_id"] for r in recs], f["skipped_non_numeric"]), (["nhai:2025-10:9"], 1))

    def test_projects_outside_india_are_left_out(self):
        # one real row is a project in Myanmar whose State cell names an Indian state
        recs, f = nhai.parse_tables([[OCT_HEADER, ["65", "Aaa - Bbb road, Milepost 40/0 to 115/5 in Myanmar", "", "75", "", "", "",
                                                   "Fictional Infra Ltd", "Assam"]]], META)
        self.assertEqual((recs, f["outside_india"]), ([], 1))

    def test_border_roads_inside_india_are_kept(self):
        # a road TO the Nepal border is in India; only a project located "in Myanmar" (or another country) is left out
        recs, f = nhai.parse_tables([[OCT_HEADER, ["978", "4-lane connectivity to Aaa ICP at India Nepal border on NH-999 in the State of Uttarakhand",
                                                   "", "5", "", "", "", "Fictional Infra Ltd", "Uttarakhand"]]], META)
        self.assertEqual((len(recs), f["outside_india"]), (1, 0))

    def test_header_required(self):
        with self.assertRaises(ValueError):
            nhai.parse_tables([[["1", "x", "48", "1", "", "", "", "Fictional Infra Ltd", "Maharashtra"]]], META)

    def test_start_date_column_is_not_the_contractor(self):
        # "Appointed Date/Start Date-Contractor" contains the word contractor; it must map to the date
        cols = nhai.column_map(OCT_HEADER)
        self.assertEqual((cols["contractor"], cols["start"]), (7, 5))


WB_META = {"url": "https://example.invalid/worldbank", "as_of": "2026-12-31"}


def wb_row(**kw):
    base = {"as_of_date": "2026-12-31", "fiscal_year": "2022", "region": "South Asia", "borrower_country": "India", "borrower_country_code": "IN",
            "project_id": "P999999", "project_name": "India Fictional Highways Project", "procurement_category": "Works",
            "procurement_method": "Request for Bids", "project_global_practice": "Transportation", "wb_contract_number": "IN-FIC-1-CW-RFB",
            "contract_description": "", "contract_signing_date": "2022-03-04T00:00:00", "supplier": "FICTIONAL CONSTRUCTION LIMITED",
            "supplier_country": "India", "supplier_country_code": "IN", "supplier_contract_amount_usd": "28781256.72"}
    base.update(kw); return base


class WorldBank(unittest.TestCase):
    def test_road_works_become_records(self):
        rows = [wb_row(contract_description="Upgradation of Aaa-Bbb Section (Km 141.000 to Km 181.000) of NH-70 in the State of Himachal Pradesh")]
        recs, f = wb.parse_rows(rows, WB_META)
        r = recs[0]
        self.assertEqual((r["record_id"], r["contractor"], r["state_code"], r["highway_refs"], r["chainages"]),
                         ("wb:IN-FIC-1-CW-RFB:HP", "FICTIONAL CONSTRUCTION LIMITED", "HP", ["NH-70"], [{"start_km": 141.0, "end_km": 181.0}]))
        self.assertEqual((r["start_date"], r["cost"], r["division"], r["lifecycle_status"]),
                         ("2022-03-04", "USD 28,781,257", "India Fictional Highways Project", "Contract signed"))
        self.assertEqual(f["records"], 1)

    def test_filters(self):
        rows = [wb_row(contract_description="Supply of laptops", wb_contract_number="A"),                                   # not a road
                wb_row(contract_description="Road from Aaa to Bbb", procurement_category="Consultant Services", wb_contract_number="B"),  # not works
                wb_row(contract_description="Road from Aaa to Bbb", wb_contract_number="C"),                                  # works, no state anywhere
                wb_row(contract_description="Bridge on Aaa river", project_name="India Fictional Bihar Rural Roads", wb_contract_number="D")]
        recs, f = wb.parse_rows(rows, WB_META)
        self.assertEqual([r["record_id"] for r in recs], ["wb:D:BR"])
        self.assertEqual((f["rows"], f["not_road"], f["not_works"], f["no_state"], f["records"], f["with_highway_ref"]), (4, 1, 1, 1, 1, 0))

    def test_joint_venture_partners_are_one_contract(self):
        # the Bank lists each JV partner as its own row under one contract number: one contract, partners joined
        d = "Upgradation of Aaa-Bbb Section (Km 0.000 to Km 30.000) of NH-996 in the State of Rajasthan"
        rows = [wb_row(contract_description=d, wb_contract_number="JV-1", supplier="FICTIONAL ALPHA LIMITED", supplier_contract_amount_usd="1000"),
                wb_row(contract_description=d, wb_contract_number="JV-1", supplier="FICTIONAL BETA CONSTRUCTIONS", supplier_contract_amount_usd="1000"),
                wb_row(contract_description=d, wb_contract_number="JV-2", supplier="FICTIONAL ALPHA LIMITED", supplier_contract_amount_usd="600"),
                wb_row(contract_description=d, wb_contract_number="JV-2", supplier="FICTIONAL BETA CONSTRUCTIONS", supplier_contract_amount_usd="400")]
        recs, f = wb.parse_rows(rows, WB_META)
        self.assertEqual([r["record_id"] for r in recs], ["wb:JV-1:RJ", "wb:JV-2:RJ"])
        self.assertEqual(recs[0]["contractor"], "FICTIONAL ALPHA LIMITED + FICTIONAL BETA CONSTRUCTIONS")
        self.assertEqual(recs[0]["partners"], ["FICTIONAL ALPHA LIMITED", "FICTIONAL BETA CONSTRUCTIONS"])   # make_packs holds individuals per partner
        self.assertEqual(recs[0]["cost"], "USD 1,000")                                       # the same amount on each row: shown once
        self.assertEqual(recs[1]["cost"], "USD 600 + USD 400 (per partner, as published)")    # different amounts: not summed, not guessed
        self.assertEqual((f["rows"], f["partner_rows_merged"], f["records"]), (4, 2, 2))

    def test_road_word_is_whole_word(self):
        # "broadband" contains "road"; "Transportation" sector alone is not a road
        recs, f = wb.parse_rows([wb_row(contract_description="Broadband cabling in Kerala")], WB_META)
        self.assertEqual((recs, f["not_road"]), ([], 1))


if __name__ == "__main__":
    unittest.main()
