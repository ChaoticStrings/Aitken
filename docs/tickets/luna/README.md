# Luna — ticket set

Local-markdown tracker. `issues/` is numbered in dependency order, blockers first,
with one exception noted below.

## Status (reconciled 2026-12-30)

The `Status:` line inside each ticket file was never updated and still says
`ready-for-agent`. This table is the real status, from the verification notes in
`docs/verification/`, the commit history and the code itself.

| Ticket | Status | Evidence |
|---|---|---|
| 01 DSP port | done | `TICKET_01_VERIFICATION.md`. Its four DSP test files are **not in the repo** (see `docs/CLEANUP_ROADMAP.md`) |
| 02 GpsProvider, 03 SafStorageAdapter, 04 SegmentDetector | done | verification notes 02–04 |
| 05 SessionRecorder, 06 TagMatcher | done | `TICKET_05_06_VERIFICATION.md` |
| 07 ClassifierConfigLoader, 08 BackupAgent | done | `TICKET_07_08_VERIFICATION.md` |
| 09 ClassifierRunner | **deferred** | needs a tagged corpus first (Aitken phase) |
| 10 Continuous recording session | done | `TICKET_10_VERIFICATION.md` |
| 11 Manual tagging UI | done | shipped inside ticket 20 |
| 12 Backup + config sync wiring | backup half done | `BackupAgent` is called from `AitkenRecordingService`; `ClassifierConfigLoader` is not wired (belongs with 13) |
| 13 Auto-tagging integration | **deferred** | blocked on 09 |
| 14–18 Workbench | **superseded** | built as `Prototype/workbench.html` instead (see `docs/verification/PROTOTYPE_*`) |
| 19 NoiseFloorCalibrator | done | `TICKET_19_VERIFICATION.md` |
| 20 App shell, MainActivity, permissions | done | `TICKET_20_VERIFICATION.md` (no ticket file) |
| 21–27 Field feedback | see `../field-feedback/FEEDBACK_MAP.md` | 21, 22, 24 in code; 23 hidden, not deleted; 25 not found in code; 26 is an open decision; 27 partly (`MScale`) |
| 28–29 Sensor readout, detector/calibration rebase | done | `TICKET_28_29_VERIFICATION.md` (no ticket files) |

**19 — NoiseFloorCalibrator** was added after the fact, once calibration intent
was clarified in conversation — it wasn't part of the original 18. It logically
sits between 01 and 04/10 (SegmentDetector consumes its output; ticket 10's
recording pipeline runs it at session start) despite the higher number; kept
appended rather than renumbered so it doesn't disturb tickets already merged.


**Deliberately not ticketed**, per SPEC.md's own Out of Scope section and map.md's
"Not yet specified" list:
- `VerificationHarness` — explicitly deferred until SegmentDetector (04) exists and
  produces real output to verify against.
- The Colab calibration/classifier-fitting notebook — never designed to pseudocode
  level (T1 only ratified the stack choice), and needs Luna's first real sessions to
  be specifiable at all.

Both are natural candidates for their own wayfinder map once real ride data exists.

