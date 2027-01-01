#!/usr/bin/env python3
"""NHAI project-status PDF -> contract records for build_highways.py.

    python3 Datasets/tools/nhai_pdf.py ~/Documents/Aitken-data/raw/nhai/Under_construction_oct2025.pdf \\
        --edition 2025-10 --status "Under construction (NHAI status 01-Oct-2025)" \\
        --url https://nhai.gov.in/nhai/sites/default/files/mix_file/Under_construction_oct2025.pdf \\
        --out ~/Documents/Aitken-data/work/nhai_contracts.json

Needs pdfplumber (only main() imports it; the parsing below is stdlib and unit-tested on fictional rows).
What the real files look like, and why each rule exists, is in docs/data/REGISTER_RUN_2027-01-01.md.
"""
import argparse, hashlib, json, pathlib, re, sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import contracts as ct

REQUIRED = ("sr", "title", "contractor", "state")
# a project located abroad says "in Myanmar"; a road TO a border ("at India Nepal border ... in the State of Uttarakhand") does not
OUTSIDE = re.compile(r"\bin\s+(myanmar|nepal|bhutan|bangladesh|sri\s+lanka)\b", re.I)


def column_map(header):
    """Header cells -> {field: column index}. Headers differ between editions (Jan-2025 has Mode and no Lanes or LOA),
    so columns are found by name, not position. "Appointed Date/Start Date-Contractor" names a date, not the contractor."""
    cols = {}
    for i, cell in enumerate(header):
        h = ct.tidy(cell).lower()
        if "sr" in h and "no" in h: f = "sr"
        elif "project" in h and "name" in h: f = "title"
        elif "concessionaire" in h or ("contractor" in h and "date" not in h): f = "contractor"
        elif "appointed" in h or ("start" in h and "date" in h): f = "start"
        elif "loa" in h: f = "award"
        elif h.startswith("nh"): f = "nh"
        elif "length" in h: f = "length"
        elif "lane" in h: f = "lanes"
        elif h == "mode": f = "mode"
        elif h.startswith("state"): f = "state"
        else: continue
        cols.setdefault(f, i)
    return cols


def is_header(row):
    c = column_map([x or "" for x in row])
    return all(k in c for k in REQUIRED)


def _float(s):
    try: return float(ct.tidy(s))
    except ValueError: return None


def parse_tables(tables, meta):
    """tables: every table pdfplumber found, in page order (each a list of rows of cells, None for empty).
    meta: edition, status, url. -> (records, funnel). A row spanning two states becomes one record per state,
    because build_highways attaches a contract to one highway-in-a-state."""
    funnel = dict.fromkeys(("header_rows", "rows", "skipped_non_numeric", "no_contractor", "no_state", "outside_india", "multi_state_rows",
                            "records", "with_chainage", "in_maharashtra"), 0)
    recs, cols = [], None
    for table in tables:
        for row in table:
            row = [x or "" for x in row]
            if is_header(row): cols = column_map(row); funnel["header_rows"] += 1; continue
            if cols is None:
                # every real page opens with a banner ("Under Implementation / Status as on 01-Oct-2025") above the header;
                # a numbered row there means this is not the table we think it is
                if ct.tidy(row[0]).isdigit(): raise ValueError("a data row came before any header row: not an NHAI status table")
                funnel["skipped_non_numeric"] += 1; continue
            cell = lambda f: row[cols[f]] if f in cols and cols[f] < len(row) else ""
            sr = ct.tidy(cell("sr"))
            if not sr.isdigit(): funnel["skipped_non_numeric"] += 1; continue       # banners, totals, notes, spill-over lines
            funnel["rows"] += 1
            states = ct.state_codes(cell("state"))
            if not states: funnel["no_state"] += 1; continue
            title, contractor = ct.tidy(cell("title")), ct.tidy(cell("contractor"))
            if OUTSIDE.search(title): funnel["outside_india"] += 1; continue    # NHAI builds abroad too; the State cell still names an Indian state
            if not contractor: funnel["no_contractor"] += 1
            if len(states) > 1: funnel["multi_state_rows"] += 1
            chain = ct.parse_chainages(title)
            funnel["with_chainage"] += bool(chain); funnel["in_maharashtra"] += "MH" in states
            for s in states:
                recs.append({
                    "record_id": f"nhai:{meta['edition']}:{sr}" + (f":{s}" if len(states) > 1 else ""),
                    "contractor": contractor, "title": title, "chainages": chain, "state_code": s,
                    "highway_refs": ct.highway_refs(cell("nh"), title),
                    "lifecycle_status": meta["status"], "start_date": ct.iso_date(cell("start")), "award_date": ct.iso_date(cell("award")),
                    "likely_completion_date": None, "division": "NHAI", "source_url": meta["url"],
                    "reference_value": f"NHAI status {meta['edition']}, Sr. {sr}",
                    "length_km": _float(cell("length")), "lanes": ct.tidy(cell("lanes")) or None, "mode": ct.tidy(cell("mode")) or None})
    funnel["records"] = len(recs)
    return recs, funnel


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("pdf"); ap.add_argument("--edition", required=True, help="e.g. 2025-10 (goes into record ids)")
    ap.add_argument("--status", required=True, help="lifecycle text for every record, with the status date printed in the PDF")
    ap.add_argument("--url", required=True, help="where the PDF was downloaded from (its receipt)")
    ap.add_argument("--out", required=True)
    a = ap.parse_args(argv)
    import pdfplumber                                   # only here, so the tests and CI stay stdlib-only
    pdf = pathlib.Path(a.pdf); tables = []
    with pdfplumber.open(pdf) as doc:
        for page in doc.pages: tables += page.extract_tables()
    recs, funnel = parse_tables(tables, {"edition": a.edition, "status": a.status, "url": a.url})
    src = {"file": pdf.name, "sha256": hashlib.sha256(pdf.read_bytes()).hexdigest(), "url": a.url, "edition": a.edition, "status": a.status}
    out = pathlib.Path(a.out); out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"source": src, "funnel": funnel, "contracts": recs}, ensure_ascii=False, indent=0), encoding="utf-8")
    print(json.dumps(funnel))


if __name__ == "__main__":
    main()
