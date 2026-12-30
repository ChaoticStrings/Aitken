# Documentation

Start with the root [`README.md`](../README.md) for what the project is, and
[`../CLAUDE.md`](../CLAUDE.md) for how to work in the repo. Every other document lives in this
tree, in exactly one topic folder. Each folder's `README.md` lists what is in it.

## Where to read about something

| If you want to know about… | Read | Folder |
|---|---|---|
| What the project's words mean, what Luna is meant to do, the planning decisions (T1–T7) | [`project/`](project/README.md) | `CONTEXT.md`, `SPEC.md`, `map.md`, `decisions/` |
| How bumps are detected: the current detector, its three copies, the parity check, how a new detector plugs in, how to get the old one back | [`detector/`](detector/README.md) | one folder per detector version: `v1/`, `v2/` |
| The Android app: seams, session files, recording service, screens | [`application/`](application/README.md) | |
| The Prototype Workbench (Review and Atlas) and its browser tests | [`workbench/`](workbench/README.md) | |
| Road and contractor datasets, their sources and findings, and the shared test ride | [`data/`](data/README.md) | |
| Repo-wide decisions, the cleanup plan, open tickets | [`development/`](development/README.md) | `DECISIONS.md`, `CLEANUP_ROADMAP.md`, `tickets/` |

The code folders (`app/`, `Prototype/`, `Datasets/`, `fixtures/`, `tools/replay/`) keep only a
short README or `CLAUDE.md` that points back here.

## Conventions

- **Current or record.** A *current* document is kept true as the code changes (the folder
  READMEs, `CONTEXT.md`, `DECISIONS.md`, the tickets tracker). A *record* (a verification note,
  the ride analysis, T1–T7) was true when it was written and is kept for its reasoning; it is
  not updated, so check its date against later notes.
- **A verification note goes in the folder of what it verifies**: `TICKET_NN_VERIFICATION.md`
  for a ticket, `CLEANUP_Sn.md` (in `development/`) for a cleanup slice, `PROTOTYPE_…` for the
  Workbench. Detector notes go in the folder of the detector version they belong to.
- **Every verification note opens with one header**, under its title: the date, the commit it
  was built on (`base`, or `added in` for notes older than the habit), its scope, and for
  older notes the reminder that they are records.
- **Versioned by folder.** A new detector gets its own folder under `detector/`; the old
  version's folder stays as its record. Nothing is renumbered.
- File names never change when a document moves, so a name you remember is a name `find` will
  show you.
