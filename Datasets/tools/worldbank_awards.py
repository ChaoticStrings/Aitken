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


def parse_rows(rows, meta):
    funnel = dict.fromkeys(("rows", "not_road", "not_works", "no_state", "records", "with_highway_ref"), 0)
    recs = []
    for r in rows:
        funnel["rows"] += 1
        desc = ct.tidy(r.get("contract_description"))
        refs = ct.highway_refs("", desc)
        # "Upgradation ... of NH-70" names no road word but is a highway contract (a real World Bank row reads so)
        if not (ROAD.search(desc) or refs): funnel["not_road"] += 1; continue
        if ct.tidy(r.get("procurement_category")).lower() != "works": funnel["not_works"] += 1; continue
        states = ct.state_codes_in_text(desc) or ct.state_codes_in_text(r.get("project_name"))
        if not states: funnel["no_state"] += 1; continue
        funnel["with_highway_ref"] += bool(refs)
        try: cost = f"USD {round(float(r.get('supplier_contract_amount_usd'))):,}"
        except (TypeError, ValueError): cost = None
        num = ct.tidy(r.get("wb_contract_number"))
        for s in states:
            recs.append({
                "record_id": f"wb:{num}:{s}", "contractor": ct.tidy(r.get("supplier")), "title": desc,
                "chainages": ct.parse_chainages(desc), "state_code": s, "highway_refs": refs,
                "lifecycle_status": "Contract signed", "start_date": ct.iso_date(r.get("contract_signing_date")),
                "likely_completion_date": None, "division": ct.tidy(r.get("project_name")), "source_url": meta["url"],
                "reference_value": num, "cost": cost, "project_id": ct.tidy(r.get("project_id"))})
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
