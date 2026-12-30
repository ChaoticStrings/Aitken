# Shared test fixtures

| Path | What |
|---|---|
| `session_trimmed_90s/` | The first ~90 s of a real ride (recorder V1.1): `sensor.csv`, `gps.csv`, `segments.csv`, `labels.csv`, `config.json`. `expected/counts.json` holds its row counts. |
| `session_trimmed_90s/expected/detector.json` | What the **current** Kotlin detector finds on that ride with default settings: calibration, segments, rough patches. Written by `DetectorParityTest`, never by hand. The ride's own `segments.csv` came from the old V1.1 detector, so the two differ on purpose (8 segments then, 11 now). |
| `session_trimmed_90s.zip` | The same files zipped, as a recorded session arrives from the phone. |

Used by the Atlas suites (`Prototype/atlas-tests/gen-fixtures.mjs`) and by the three detector
parity checks (Kotlin `DetectorParityTest`, `tools/replay/test_parity.py`, Atlas suite 12).

This is the **only real ride data in the repository**. It was trimmed on purpose, and the
repository is public: never add another real session here. Generate synthetic data instead.

Files here are byte-exact inputs, so `.gitattributes` marks them `-text`. The script that cut
the ride (`workbench/scripts/make-fixture.mjs`) is in the `workbench-v2-final` tag. Its old
`expected/calibration.json` and `simulated.json` came from the TypeScript detector, which
predates the ticket 28–29 rebase. They were dropped because they no longer describe the
current detector. Slice S1 replaced them with `detector.json`, generated from Kotlin.
