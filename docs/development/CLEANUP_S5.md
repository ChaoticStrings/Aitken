# Cleanup slice S5 — Atlas and Datasets

Date 2026-12-30 · base `2c268d5` (S4) · branch `claude/project-thread-k8j9m0`
· scope: roadmap slice S5 (the Atlas `<script>` block; `docs/data/`)

## What was done

- **`docs/data/datasets.md` rewritten to read top-down** for someone who has never seen the
  feasibility project: what the data is for, then the rules (this repo is public and the data
  names people), then how to get packs, how the pipeline fits, what the converter decides, the
  pack format, adding a source, tests, limits. The old page started with a pipeline diagram and
  ended with a table of where a retired page's features went; that table is now a short History
  section at the end. A reference to an uncommitted "handoff section 6.4" is gone, and each
  tool has a line saying what it reads and writes.
- **Every Atlas banner says what its section holds** (A, C, D, D3, E, G, H, the F
  subsections, IMPORT FLOWS, MODES/DROP/BOOT). The block's own layout map listed eight sections
  and ended at "H. detail cards, boot"; it now lists all of them.
- The source register and the ledger point at `docs/data/datasets.md`, not the old README.

## How it was checked

- **Every pack number in the doc was re-run, not copied.** `make_packs.py` on the owner's
  feasibility folder (output in a scratch folder, deleted afterwards: packs name people) gave
  exactly the table: 308/193/569/247, 451/42/917/600, 3,217 Pune roads; 1,090 of 1,659
  Bengaluru awards held. With `--keep-individuals`: 308 and 48 blue, 1,659 and 1,027 awards.
- Each tool's one-line description was checked against its docstring and the files it writes;
  two Atlas banner sentences were corrected after reading the code (the parsers read CSV only;
  V1.0 peaks are rescaled only while the normalise preference is on).
- Datasets tests (22) and all Atlas suites pass, including 08 (the converter end to end) and
  13 (the section map).

## What was found

- The register and the ledger both say Bengaluru has 1,659 award links; the converter holds
  1,090 of them as individuals by default, so Atlas shows 569. The three numbers now sit
  together in the doc's rules section, where the reason for the gap is.
- Not checked: "54 firms under 111 spellings" (needs a separate count script). It is kept as
  measured on 2026-10-20.
