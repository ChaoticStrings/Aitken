# Datasets/ — data packs for Atlas

Python tools that turn contractor-award and road data into `aitken-datasource` packs that
Atlas imports. Read `docs/data/datasets.md` for the pipeline and how to run it, and
`docs/data/SOURCE_REGISTER.md` before adding a source.

## Rules

- **Never commit downloads, intermediates or packs** (`work/`, `packs/`, `raw/`,
  `datasource_*.json`). A pack names contractors, many of them private individuals, and the
  repository is public. Commit only tools, docs and the fictional fixtures in `tests/fixtures/`.
- **Individuals are held by default.** `--keep-individuals` is for local analysis only.
- Do not publish anything that names a company until there is a falsifiable, archived match.
  This is an Artemis constraint.
- `tools/make_packs.py`, `contracts.py` and `worldbank_awards.py` are stdlib-only, and so is
  `nhai_pdf.py` except its `main()` (pdfplumber): CI runs the tests without pip. Keep it that way.
  The upstream rebuild scripts need `requirements.txt`.
- Real files are run on the owner's PC, from a data folder outside the repo
  (`tools/run_highway_packs.sh`); see `docs/data/REGISTER_RUN_2027-01-01.md`. Synthetic rows
  missed five real-file bugs there: after any importer change, run it on the real file too.
- `overpass_pune.py` needs `DATASETS_CONTACT` set by the owner (it goes in the User-Agent).
  Never fill it in yourself.

## Testing

```bash
python3 -m unittest discover -s tests          # converter tests
```

Atlas-side coverage is `../Prototype/atlas-tests/08-datasets.mjs`, which runs `make_packs.py`
on the fixtures. A change to the pack format needs both.
