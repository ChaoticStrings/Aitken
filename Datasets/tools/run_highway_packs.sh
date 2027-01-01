#!/usr/bin/env bash
# Rebuild the three national-highway packs (MoRTH, NHAI, World Bank) from the owner's data folder, in one go.
#
#   Datasets/tools/run_highway_packs.sh ~/Documents/Aitken-data
#
# Expects, under that folder: raw/upstream/pothole-reporter, raw/upstream/india-states, raw/nhai/$NHAI_PDF and
# raw/worldbank/$WB_CSV (see docs/data/datasets.md). Writes work/ and packs/ there, never inside this repository.
# Stops at the first error and deletes the old intermediates first: on 2027-01-01 a crashed importer left the
# previous run's contracts file in place and the later steps quietly built packs from it.
set -euo pipefail
D=$(cd "${1:?usage: run_highway_packs.sh DATA_DIR}" && pwd)
T=$(cd "$(dirname "$0")" && pwd)
PY=${PY:-python3}
NHAI_PDF=${NHAI_PDF:-Under_construction_oct2025.pdf}
NHAI_EDITION=${NHAI_EDITION:-2025-10}
NHAI_STATUS=${NHAI_STATUS:-Under construction (NHAI status 01-Oct-2025)}
NHAI_URL=${NHAI_URL:-https://nhai.gov.in/nhai/sites/default/files/mix_file/$NHAI_PDF}
WB_CSV=${WB_CSV:-Contract_Awards_in_Investment_Project_Financing___India_Projects.csv}
W="$D/work"; UP="$D/raw/upstream"
case "$W/" in "$(cd "$T/../.." && pwd)/"*) echo "refusing: $W is inside the repository" >&2; exit 1;; esac

rm -f "$W/nhai_contracts.json" "$W/wb_contracts.json" "$W"/data/{nh,nhai,wb}.geojson
mkdir -p "$W" "$D/packs"
"$PY" "$T/nhai_pdf.py" "$D/raw/nhai/$NHAI_PDF" --edition "$NHAI_EDITION" --status "$NHAI_STATUS" --url "$NHAI_URL" --out "$W/nhai_contracts.json"
"$PY" "$T/worldbank_awards.py" "$D/raw/worldbank/$WB_CSV" --out "$W/wb_contracts.json"
export DATASETS_WORK="$W"
"$PY" "$T/build_highways.py" "$UP/pothole-reporter" "$UP/india-states/states_india.geojson"
"$PY" "$T/build_highways.py" "$UP/pothole-reporter" "$UP/india-states/states_india.geojson" --contracts "$W/nhai_contracts.json" --tag nhai
"$PY" "$T/build_highways.py" "$UP/pothole-reporter" "$UP/india-states/states_india.geojson" --contracts "$W/wb_contracts.json" --tag wb
"$PY" "$T/make_packs.py" --data "$W/data" --out "$D/packs" --only nh,nhai,wb   # one call, so MANIFEST.json lists all three
