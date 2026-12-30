# Decisions log

Repo-wide decisions: what was decided, why, and what was rejected. Design decisions about the
product itself live in `spec/decisions/T1`…`T7` and the verification notes; this file covers
how the repository and its work are run.

Each entry is **confirmed** (the owner said so) or **default** (proposed by an agent and in
force until the owner says otherwise). Newest first. Add an entry whenever a choice would
otherwise be re-asked in a later session.

---

## D-2026-12-30 · Cleanup session (first Claude Code session on this machine)

Built on the 2026-12-29 cleanup plan, whose detailed handoff files were lost; only its summary
survived.

### Docs live in `docs/`, with no spaces in any path · default
`Documentation/Core Docs`, `Progress Docs`, `Other Docs/Aitken Repo Fork Verification Artifacts`
and the hidden `.scratch/` tracker became `docs/spec`, `docs/verification`, `docs/tickets`, and so on
(see `docs/README.md`). **Why:** paths with spaces break unquoted shell commands and agent
tools, and a tracker inside `.scratch/` looked disposable. **Rejected:** merging documents
together, because the verification notes are an evidence trail and work better as one note per ticket.
`Prototype/` and `Datasets/` keep their names, because renaming them would cost too much churn for
little gain.

### Kotlin folders follow package names; ids unchanged · default
Files were moved from `com/chaotic/*` to `com/aitken/*` to match their `package` lines.
`applicationId` and `namespace` stay `com.chaotic.aitken`. **Why:** Kotlin doesn't require it,
but every reader expects it. **Rejected:** renaming the packages to `com.chaotic.*`, which would edit
every file, the manifest and the tests, and contradict SPEC.md. **Never** change
`applicationId`: it installs a second app with no data and no folder grant.

### `Prototype/workbench.html` stays one hand-edited file · default
No `atlas-src/` or build script exists (searched the whole home folder). **Why:** it runs from any
static server with nothing installed. **Rejected for now:** splitting it into sources with a
bundler, which is worth revisiting only if the file keeps growing. Navigation comes from
`Prototype/README.md` and the existing section banners.

### CARTO key is user-supplied, kept in localStorage · default
**Why:** CARTO has refused keyless raster tiles since Sep 2026, so simply deleting the key would
have killed the dark basemap. A browser tile key is visible in every request anyway, so the
problem was having it in a public repo, not that the key is secret. **Rejected:** dropping CARTO
(it would lose a feature the owner set up), and storing the key in Atlas Prefs (it would land in
SQLite exports). Rotating the old key in the CARTO dashboard is optional and only protects quota.

### CI covers what is live · default
New `prototype-ci.yml` runs the Datasets tests and all Atlas/Review browser suites. Android CI
runs only on Android/Gradle changes, on pushes to `main` and on PRs. **Why:** the tool that
review actually runs on had no CI, while every docs edit triggered an APK build twice.
**Caveat:** path filters are safe only because no branch protection exists. If a check becomes
required, drop its filters.

### Workbench v2 archived · confirmed
The owner said "Yes, remove from main" on 2026-12-30. The code is kept in the annotated tag
`workbench-v2-final` (commit `795c9d0`). `docs/plans/WORKBENCH_PLAN.md` and
`docs/tickets/workbench-v2/` stay as a design record. The real-ride fixture moved to `fixtures/`
first, because the Atlas suites and the replay depend on it. **Why:** the single-file Prototype
overtook the rewrite. Keeping two review tools meant keeping two detector mirrors. **Rejected:**
deleting it without a tag, which would lose a cheap restore path; keeping it on `main` as
"paused", which keeps paying for CI and confuses newcomers.
Restore with `git checkout workbench-v2-final -- workbench`.

### Git history is left alone · confirmed
The owner confirmed "Default is fine" on 2026-12-30. **Why:** the commit history is the TDD and
verification record that the docs cite. The logcat removed from the tree (it held the test
phone's serial number) and the old CARTO key therefore remain in old commits. If that ever has
to change, use `git filter-repo` on those two items only, then force-push, and only with the
owner's explicit yes.

### Agents push branches; the owner merges · default
Agents work on a branch and never push to `main`. Whether agents also open PRs is the owner's
call each time.

### Pending owner answers
- **Licence**: the repo has none, so nobody can legally contribute yet.
- **USB phone**: is it the daily device, and where do its session folders live? This must be
  answered before any agent installs a build on it.
