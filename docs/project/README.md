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
- `SPEC.md` predates tickets 20–29. Each section they changed carries a **Changed** note saying
  what is true now and where to read more (marked in cleanup slice S6, not rewritten, since the
  new detector will change those sections again).
