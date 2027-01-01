#!/usr/bin/env python3
"""World Bank "Contract Awards in Investment Project Financing - India Projects" (DS01137, CC BY 4.0) CSV ->
contract records for build_highways.py. Stdlib only.

    python3 Datasets/tools/worldbank_awards.py ~/Documents/Aitken-data/raw/worldbank/Contract_Awards_in_Investment_Project_Financing___India_Projects.csv \\
        --out ~/Documents/Aitken-data/work/wb_contracts.json

Only Works contracts whose description names a road, highway, bridge or an NH number are kept. The sector column cannot do this:
it never says "road" (the nearest value is "Transportation"). A contract reaches the map only if its description
also names an NH (rural roads have no geometry to join to yet); the rest stay in the funnel.
"""
import argparse, csv, hashlib, json, pathlib, re, sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import contracts as ct

URL = "https://financesone.worldbank.org/Contract%20Awards%20in%20Investment%20Project%20Financing%20-%20India%20Projects/DS01137"
ROAD = re.compile(r"\b(roads?|highways?|bridges?)\b", re.I)


def _cost(amounts):
    """One amount per partner row. Identical amounts are the contract's amount, shown once; different ones are shown as
    published, because the file does not say whether they are shares of one total."""
    vals = []
    for a in amounts:
        try: vals.append(round(float(a)))
        except (TypeError, ValueError): pass
    if not vals: return None
    if len(set(vals)) == 1: return f"USD {vals[0]:,}"
    return " + ".join(f"USD {v:,}" for v in vals) + " (per partner, as published)"


def merge_partners(rows):
    """The Bank lists each joint-venture partner as its own row under one contract number (346 numbers repeat in the
    2026-12-31 file). -> one row per contract number, in first-seen order, with "partners" and "amounts" lists."""
    out, by = [], {}
    for r in rows:
        num = ct.tidy(r.get("wb_contract_number"))
        if num and num in by:
            m = by[num]; sup = ct.tidy(r.get("supplier"))
            if sup and sup not in m["partners"]: m["partners"].append(sup)
            m["amounts"].append(r.get("supplier_contract_amount_usd")); m["merged"] += 1; continue
        m = dict(r, partners=[ct.tidy(r.get("supplier"))], amounts=[r.get("supplier_contract_amount_usd")], merged=0)
        out.append(m)
        if num: by[num] = m
    return out


def parse_rows(rows, meta):
    funnel = dict.fromkeys(("rows", "partner_rows_merged", "not_road", "not_works", "no_state", "records", "with_highway_ref"), 0)
    recs = []
    funnel["rows"] = len(rows)
    for r in merge_partners(rows):
        funnel["partner_rows_merged"] += r["merged"]
        desc = ct.tidy(r.get("contract_description"))
        refs = ct.highway_refs("", desc)
        # "Upgradation ... of NH-70" names no road word but is a highway contract (a real World Bank row reads so)
        if not (ROAD.search(desc) or refs): funnel["not_road"] += 1; continue
        if ct.tidy(r.get("procurement_category")).lower() != "works": funnel["not_works"] += 1; continue
        states = ct.state_codes_in_text(desc) or ct.state_codes_in_text(r.get("project_name"))
        if not states: funnel["no_state"] += 1; continue
        funnel["with_highway_ref"] += bool(refs)
        cost, num, partners = _cost(r["amounts"]), ct.tidy(r.get("wb_contract_number")), [p for p in r["partners"] if p]
        for s in states:
            rec = {
                "record_id": f"wb:{num}:{s}", "contractor": " + ".join(partners), "title": desc,
                "chainages": ct.parse_chainages(desc), "state_code": s, "highway_refs": refs,
                "lifecycle_status": "Contract signed", "start_date": ct.iso_date(r.get("contract_signing_date")),
                "likely_completion_date": None, "division": ct.tidy(r.get("project_name")), "source_url": meta["url"],
                "reference_value": num, "cost": cost, "project_id": ct.tidy(r.get("project_id"))}
            if len(partners) > 1: rec["partners"] = partners      # make_packs.py applies the hold rule to each partner
            recs.append(rec)
    funnel["records"] = len(recs)
    return recs, funnel


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("csv"); ap.add_argument("--out", required=True); ap.add_argument("--url", default=URL)
    a = ap.parse_args(argv)
    p = pathlib.Path(a.csv)
    with open(p, newline="", encoding="utf-8-sig") as f: rows = list(csv.DictReader(f))
    recs, funnel = parse_rows(rows, {"url": a.url})
    as_of = sorted({r.get("as_of_date", "") for r in rows})[-1:] or [""]
    src = {"file": p.name, "sha256": hashlib.sha256(p.read_bytes()).hexdigest(), "url": a.url, "as_of": as_of[0][:10],
           "license": "CC BY 4.0. Attribution: The World Bank, Contract Awards in Investment Project Financing - India Projects (DS01137)."}
    out = pathlib.Path(a.out); out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({"source": src, "funnel": funnel, "contracts": recs}, ensure_ascii=False, indent=0), encoding="utf-8")
    print(json.dumps(funnel))


if __name__ == "__main__":
    main()
