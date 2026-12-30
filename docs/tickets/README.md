# Tickets

Open and future work only. Finished work is recorded in `docs/verification/`, not here.
Everything this folder used to hold (Luna tickets 01–19, field-feedback 21–27, the Workbench v2
set) is in the `detector-v2-final` tag.

## Where the project is (2026-12-30)

Still the Luna phase. The current detector (v2: motion-gated calibration, then amplitude
segments and distance-based rough patches; tickets 28–29) works, and its three copies are
proven equal by the parity checks (`docs/verification/CLEANUP_S1.md`). The owner is designing a
new **road-surface detector** to replace it. Until that detector and a data model exist,
Aitken's automatic tagging and Crater's map have nothing solid to build on, and Artemis is
further off still (a server, client and services product, not an app).

**Back to the current detector:** the `detector-v2-final` tag is main as it stood before this
pruning. If the new detector replaces this one and doesn't work out, restore
`app/src/main/java/com/aitken/{dsp,segment}`, `DSP MIRROR` and `tools/replay/` from that tag.

**A new detector plugs in through the parity harness:** `DetectorParityTest` writes
`fixtures/session_trimmed_90s/expected/detector.json` from the Kotlin pipeline, and Python and
Atlas suite 12 check themselves against it. A new detector regenerates the file
(`-PupdateDetectorGolden=true`) and brings its own copies, or drops the copies it doesn't need.

## Open

| # | What | Blocked by | Notes |
|---|---|---|---|
| [26](26-mdv-data-model-decision.md) | Decide the M/D/V data model: what a segment carries, and whether speed changes the threshold, the reported M, or both | the owner's new detector | A decision made with the owner, not by an agent. Written before tickets 28–29, so its description of `SegmentDetector` (std trigger, 30 s window) is out of date; the questions at the end still stand. Tickets 25 and 27, which were to feed it, were dropped. Green/amber/red is the intended colour naming for severity, as on Crater's future map |

## Future (Aitken phase: the app tags segments itself)

| # | What | Blocked by | Notes |
|---|---|---|---|
| [09](09-classifier-runner.md) | `ClassifierRunner`: a closed segment plus the calibrated config gives an auto-tag and a confidence score | 26, and a reviewed, tagged corpus | Pure logic, unit-tested like the DSP code |
| [13](13-auto-tagging-integration.md) | Run `ClassifierRunner` on closed segments during a session and show the confidence | 09 | Also wires `ClassifierConfigLoader`, which loads at session start today but nothing reads |

## Not ticketed on purpose

- **The Colab calibration and classifier notebook.** T1 chose Python and Colab; nothing past that
  is designed, and it needs a reviewed corpus to be specifiable.
- **A sync seam for Crater.** The Crater brainstorm expects a small opt-in upload path, a
  sibling of `BackupAgent`. It would change the "no data leaves the device" architecture
  invariant, so it waits for Crater's own design.
- **Crater and Artemis.** Design-only, kept in the project's brainstorm notes, not in this repo.

## How to add a ticket

One file per ticket, `NN-short-name.md`, numbered after the highest number ever used (the next
is 30). Its row here is the real status; don't keep a `Status:` line in the file.
