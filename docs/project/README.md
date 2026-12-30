# Project

What Luna is, in the project's own words, and the planning that shaped it.

| Document | What | Kind |
|---|---|---|
| [`CONTEXT.md`](CONTEXT.md) | The glossary: segment, tag, M/D/V, calibration, rough patch… and which old terms to avoid | current |
| [`SPEC.md`](SPEC.md) | What Luna is supposed to do: 30 user stories, module decisions, testing philosophy | current, with known drift (below) |
| [`map.md`](map.md) | The Luna wayfinder map: destination, resolved fog, what was deliberately left unspecified | record |
| [`decisions/`](decisions/) | The seven planning decisions behind SPEC.md: stack (T1), **architecture invariants (T2)**, map rendering (T3), background location (T4), pipeline modules (T5), Workbench modules (T6), app frontend (T7) | record |

## Known drift between SPEC.md and the code

- The Workbench described in SPEC.md (Luna tickets 14–18) was built as the single-file
  Prototype instead, and goes further than the spec in places ([`../workbench/`](../workbench/README.md)).
- `SPEC.md` predates tickets 20–29. Their notes ([`../application/`](../application/README.md),
  [`../detector/v2/`](../detector/v2/)) describe what changed, notably the gravity-deviation fix and
  the motion-gated calibration.
