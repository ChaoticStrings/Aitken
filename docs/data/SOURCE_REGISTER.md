# Open-access source register: India road works and contractor data

> **This file is the master copy from 2027-01-01** (owner's decision). It began as a snapshot of the Claude Doc
> "Open-access source register" (rev 6, prepared 2026-10-17); the Doc is frozen at rev 6 with a pointer here.
> Edit this file, not the Doc. The first run from the owner's own network is recorded in
> [`REGISTER_RUN_2027-01-01.md`](REGISTER_RUN_2027-01-01.md).
> This is a register of where data can be obtained openly and legally. It contains no fetched data: that stays in
> the owner's data folder, outside the repository.

## Atlas status (repo-side)

How each register row stands against Atlas. A source is "in Atlas" when `Datasets/tools/make_packs.py` (or a future importer) emits an `aitken-datasource` pack for it that imports cleanly. See [`datasets.md`](datasets.md).

| Rank | Source | In Atlas? | Pack |
|---|---|---|---|
| 1 | Vonter/blr-tenders-bids | Yes, as candidate matches | `datasource_blr_awards.json` (308 roads, 1,659 awards; 569 awards shown by default, the rest are names not recognised as firms) |
| 2 | MoRTH Data Lake | Yes, snapshot of 2026-10-07 | `datasource_nh_morth.json` (403 whole-highway lines + 48 located sections) |
| 3 | NHAI project status PDF, status 01-Oct-2025 | Yes, since 2027-01-01 | `datasource_nh_nhai.json` (295 roads: 270 highway-in-state lines + 25 located sections; 811 awards, 444 contractors) |
| 7 | World Bank India contract awards | Yes, since 2027-01-01: only contracts whose description names an NH | `datasource_nh_worldbank.json` (15 roads: 11 highway lines + 4 located sections; 20 awards) |
| 22 | OpenStreetMap | Geometry only, inside the packs above | `datasource_pune_osm_roads.json` is the Pune baseline (3,217 named roads, no contractor data) |
| 23 | pothole-reporter | Input to ranks 1, 2 and 22 via `build_data.py`, `compile_contracts.py`, `build_highways.py` | none of its own |
| 4-6, 8-21, 24-30 | everything else | No importer yet | |

Handling rules that apply to every importer written from this register are the "Handling rules for this run" below, plus: contact fields (emails, phones) are dropped at ingest, individual names are held by default (`make_packs.py` does this unless `--keep-individuals` is given, and per partner for joint ventures), and every source cited in a public-facing figure is archived first.

### Status changes on 2027-01-01

From the run on the owner's network ([details](REGISTER_RUN_2027-01-01.md)). The ranked table below is rev 6 as it was; these override it.

| Rank | Source | Now | What changed |
|---|---|---|---|
| 3 | NHAI status PDFs | **Verified** | Oct-2025 PDF downloaded and parsed: 1,003 projects, 1,001 with a contractor, 100 in Maharashtra. robots.txt is a 404. Terms **unconfirmed**: the terms pages are served only through an encrypted API. No plain listing page; the public JSON feeds have no contractor names. Archived (Wayback copy of 14 Oct 2026) |
| 4 | PMGSY OMMAS | Partly verified | omms.nic.in does not resolve in public DNS from the owner's network (2027-01-01). Untested beyond that |
| 5 | NHIDCL | Verified, archived | Archived on Wayback 2027-01-01. Direct download from the owner's PC failed TLS certificate validation (not bypassed). None of its works are in Maharashtra |
| 6 | KPPP | Partly verified | robots.txt is a 404 (nothing disallowed) |
| 7 | World Bank awards | **Verified** | CSV downloaded (35,604 rows, as of 2026-12-31). About 1,250 road works contracts, none in Maharashtra; only those naming an NH reach the map. Its dataset page could not be archived (Wayback saved a 404) |
| 8 | ADB | Blocked | Its data site returns a Cloudflare challenge to automated clients; not worked around. Wayback save failed (520) |
| 21 | ForceGT/india-toll-plazas | Verified, rejected as km anchors | Cloned and tested as chainage anchors: 286 usable plazas, 3 of 1,122 MoRTH sections placed. Carries contractor and in-charge names and phone numbers |
| 26 | Wayback Machine | Partly verified | 6 of 10 cited URLs archived from the owner's PC. web.archive.org cannot be allowed in the cloud workspace, so archiving runs on the PC |

---

Contractor-to-road data can be had openly and legally for national highways and some lender-funded roads, partly for Karnataka, and not yet for Pune's city roads. NHIDCL alone names contractors on 358 civil road works to 31 May 2026, and the World Bank and ADB publish award data under CC BY licences. The volume that would make this "at scale" sits in state e-procurement award pages behind CAPTCHAs, which this run did not touch.

This run extended the 18 seed rows to 30 and re-ranked all of them by expected road-level links per unit of effort and legal risk. Status now stands at 5 Verified, 17 Partly verified and 8 Unverified. Seed rows for MoRTH Data Lake and OpenStreetMap moved from Verified to Partly verified, because only a snapshot was inspected, not the live source. Nothing is archived on the Wayback Machine yet: the sandbox cannot reach it, so that is the first job on your network.

Prepared 2026-10-17. Source-gathering run for the Crater/Artemis feasibility work. This is a register of where data can be obtained openly and legally. It is not a scraping run and contains no scraped data.

## How to read this

RoV means return on value: how much of the gap between road geometry and the contractor responsible for it a source closes, per unit of effort and legal risk. Rank 1 is the highest.

Status is one of three values. Verified means the data was inspected directly in the feasibility sessions. Partly verified means a snapshot or sample was seen, but not the live source. Unverified means the source is listed from prior knowledge or search results and has not been reached.

## Ranked register

| Rank | Source | What it yields for the contractor-road link | Access | Licence and terms | Status |
|---|---|---|---|---|---|
| 1 | [Vonter/blr-tenders-bids](https://github.com/Vonter/blr-tenders-bids) (GitHub) | 16,715 awarded Bengaluru road-work records with bidders and award amounts. Gives 308 unique road matches (1,659 award links, 814 contractors). 13,353 titles name a ward, so ward polygons are the next gain | Git clone | ODbL, share-alike on derived databases | Verified. Compiled and matched in the feasibility project (DATA_LEDGER.md) |
| 2 | MoRTH Data Lake, projects under implementation | 1,122 of 2,193 records name a contractor (762 distinct); NH number and chainage text on 928. Only 48 located on OSM so far, because chainage cannot be placed without kilometre markers | Public web pages. Respect rate limits and terms. Snapshot via pothole-reporter (2026-10-07); live endpoint not reached from the sandbox | Government open-data terms. Check the page footer | Partly verified. Snapshot inspected; live endpoint not reached. Was marked Verified; changed to match the definition |
| 3 | [NHAI project status PDFs](https://nhai.gov.in/nhai/sites/default/files/mix_file/Under_implementation_jan25.pdf) (nhai.gov.in, mix_file folder) | Per project: name with chainage range, NH number, length, start or award date, mode (EPC, HAM, BOT), concessionaire or contractor, stage, state. Three families seen: under implementation, completed (PCC/PCOD issued), awarded but not started. Row counts and overlap with rank 2 not measured | Anonymous PDF download; needs table extraction | NHAI site terms not read; no open licence seen | Partly verified. Text of ten PDFs (status dates Dec 2021 to Apr 2025) read through search extracts on 2026-10-17; files not downloaded, current listing page not opened |
| 4 | PMGSY OMMAS public reports (omms.nic.in) plus [datameet/pmgsy-geosadak](https://github.com/datameet/pmgsy-geosadak) | Rural roads. A published study scraped omms.nic.in in 2014 and got a contractor name per road project (46,027 road-contractor rows, seven states). Road geometry is open in Geosadak (2.5 GB). Whether any public report still shows the contractor is untested; the pothole-reporter Maharashtra agreements snapshot has no contractor field | Public reports; test one report first for CAPTCHA and terms. eMARG contractor data is login-gated per its user manual: do not use | Government terms not read. Geosadak repo declares no licence | Partly verified. Journal appendix opened ([Cambridge](https://static.cambridge.org/content/id/urn:cambridge.org:id:article:S0007123418000376/resource/name/S0007123418000376sup001.pdf)); eMARG and Geosadak notes from the ledger; live site not reached |
| 5 | [NHIDCL project status, 31 May 2026](https://www.nhidcl.com/sites/default/files/2026-06/nhidcl-projects-status-as_on_31.05.2026_for_website.pdf) | 358 civil road works (201 completed, 157 ongoing): NH number, chainage range in the title, length, awarded cost, award date, progress, contractor name. Mostly North East, J&K, Ladakh, Andaman, Uttarakhand and West Bengal; none in Maharashtra | Anonymous PDF on nhidcl.com, one file per month | Site terms not read. The file lists contractor emails and some proprietors' names: drop emails, hold individual names for legal review | Verified. Opened the whole PDF on 2026-10-17; counts are from its summary table |
| 6 | Karnataka KPPP (kppp.karnataka.gov.in) | Statewide awarded works (98,499 rows per the repo receipt). The repo keeps only a road-scope subset with almost no awardees outside Bengaluru, so a wider scope needs a rerun. Titles mostly name wards, not roads | Public site and anonymous endpoints. Check terms before bulk use | Check site terms | Partly verified. Repo snapshot read; live API not reached |
| 7 | [World Bank: Contract Awards in Investment Project Financing, India projects](https://financesone.worldbank.org/Contract%20Awards%20in%20Investment%20Project%20Financing%20-%20India%20Projects/DS01137) | Prior-reviewed Bank-funded contracts since FY2020: supplier, description, amount, contract number. Road contracts under state road and rural-road projects are expected; road-specific counts not measured. Excludes subcontractors | Query tool, API and bulk download, anonymous. Daily updates | CC BY 4.0 (stated on the page) | Partly verified. Dataset page opened 2026-10-17 (licence, access, update cadence); no rows sampled; API host not resolvable from the sandbox |
| 8 | [ADB Operational Procurement Database 2014 to 2024](https://data.adb.org/node/1081) | Goods, works and consulting contracts awarded under ADB projects, as of 30 June 2024; works rows should name the contractor. ADB-funded Indian road projects (for example Maharashtra rural roads in Satara, project 52328-001) show named contractors on third-party copies of ADB notices; the ADB originals were not opened. Some awardees are individuals | XLSX download | Dataset page says Open Data Commons Attribution Licence; ADB data terms say CC BY 3.0 IGO. Attribute under both | Partly verified. Dataset page and terms read through search extracts; XLSX not downloaded, columns unseen |
| 9 | [geohacker/toll-plazas-india](https://github.com/geohacker/toll-plazas-india) (scrapes NHAI's Toll Information System) | Per plaza: name, coordinates, project type, fee contractor name. The 30 June 2020 snapshot has 551 plazas, 543 with a contractor name (336 distinct). Links a contractor to a point, not a stretch. No parseable snapshot after 1 March 2022 (712 plazas, 130 names); monthly files from May to October 2026 are empty, so the scraper is broken | Git clone | No licence in the repo; the author says it should fall under GODL. Treat as unlicensed until confirmed. The file has contact names and phone numbers: drop them. Some contractors are individuals | Verified. Cloned and measured on 2026-10-17 |
| 10 | Listed road developers and InvITs (IRB InvIT, Cube Highways, National Highways Infra Trust, others) | Project tables in annual reports and investor decks: SPV, NH number, state, km length, concession dates (IRB InvIT reports 15 toll-road assets). Named concessionaires on BOT, HAM and TOT highways | Public PDFs on company sites and exchange filings | Company copyright. Use facts with a citation; do not copy tables. Check BSE and NSE terms before automated downloads | Partly verified. IRB InvIT annual-report text read through search extracts; other issuers not checked |
| 11 | Right to Information requests (rtionline.gov.in and state routes) | Formal route to municipal and authority registers where no portal exists: PMC and PMRDA defect-liability registers, award letters, work orders. Press reported in 2022 that PMC's road department had a list of roads under liability | Written request with fee. Central bodies via rtionline.gov.in; state and municipal bodies by their own route (Maharashtra portal not confirmed) | Statutory right | Unverified. Not started; route taken from a third-party RTI guide |
| 12 | Parliament and assembly question-answer PDFs (eparlib.nic.in, rsdebate.nic.in, state assembly sites) | Replies list toll agencies and BOT concessionaires by plaza and state (Lok Sabha unstarred Q.2642, 26 Aug 2013, annexures A and B); newer replies give plaza counts and agency types. Ad hoc contractor names for named highways | Public PDF download | Public record | Partly verified. Two replies read through search extracts |
| 13 | PMRDA, PMC and other municipal publications | PMRDA published a defect-liability road list: 148 km in 92 projects by taluka ([press, 5 Dec 2024](https://www.mypunepulse.com/pune-contractors-held-responsible-for-road-repairs-announces-pmrda/)), then 140 roads (press, 30 Apr 2025). The list itself is not located and it is unknown whether it names contractors. PMC blacklisted 13 contractors for 17 roads in 2022 from a road-department list. Pune Smart City RFPs name no winner. BMC and other city bodies not checked | Public web pages. PMRDA says complaints can be filed through its website | Check each site's terms | Partly verified. Two press reports read (one opened in full); the documents themselves not found |
| 14 | State PWD and rural-works portals | Contractor-named road lists in PDFs, often Hindi and needing OCR (Bihar example seen earlier). Enlistment registers (Punjab PWD B&R) list firms and individuals with addresses but name no roads: skip those | Public PDF download | State government terms | Partly verified. Bihar PDF seen in an earlier search; Punjab register seen in this run's search extracts |
| 15 | Roadside defect-liability boards | Kerala PWD puts boards at both ends of roads and bridges under DLP, naming the contractor (press, 2022: over 2,150 works). A rider's photo of a board is a contractor-to-road link with place and date. Whether Maharashtra bodies do the same is unknown | Field photos from public roads | Your own photos | Partly verified. Press report only; no board seen |
| 16 | MSRDC package lists | Package-level contractors for Samruddhi Mahamarg (16 civil packages) and bidding for Pune Ring Road (9 packages: W1 to W5, E1, E2, E3A, E3B, E4). Only press and blog copies were read; Pune Ring Road names are not confirmed | MSRDC tender and award pages | Check MSRDC terms | Unverified. Seen only in press and blog extracts |
| 17 | CAG audit reports (cag.gov.in) | Named contractors and road stretches in case paragraphs (for example Kerala Report 6 of 2018, Chapter 3, PWD contract management). Few roads, strong evidence for the multi-source match rule | Public PDF download | CAG site terms not read | Partly verified. One chapter's text seen in search extracts; contractor names not checked |
| 18 | [data.gov.in open datasets](https://data.open-contracting.org/en/publication/131) | MoRTH toll plaza list by state, PIU and regional office (a mirror shows data as of 3 Aug 2026: plaza type and coordinates, no concessionaire name). Assam public procurement dataset: 34,232 tenders, 0 awards, no update since Sep 2022. Other road and PMGSY summaries are unlikely to name contractors | Public download; data.gov.in is not reachable from the sandbox | GODL-India: attribution, no endorsement, no warranty (terms read on the Open Contracting Partnership registry page) | Partly verified. Registry page opened; toll list seen only on a mirror (dataful.in); live portal not reached |
| 19 | State proactive-disclosure portals and works pages (Rajasthan Jan Soochna, Delhi PWD works reports) | Works records by department. Whether they name contractors is untested | Public pages | State terms | Unverified. Delhi PWD report pages seen in search results, unopened; Jan Soochna from prior knowledge |
| 20 | DataMeet, CivicDataLab and OpenCity | Ward and locality polygons for ward-level joins. CivicDataLab's Assam OCDS has 0 awards; its Himachal data stops Aug 2020 and was collected by cracking CAPTCHAs, which we do not repeat. OpenCity's BBMP tenders 2013 to 2018 CSVs state no licence | Public repositories, registry pages and the India Data Platform (CKAN) | Per dataset | Partly verified. Registry and portal pages read through search extracts; ward polygons not downloaded |
| 21 | [ForceGT/india-toll-plazas](https://github.com/ForceGT/india-toll-plazas) | Chainage anchors, not contractors: 1,674 plazas in 26 states and UTs with highway number, chainage and coordinates (dataset dated 7 Jul 2026). Might let NH chainage be placed on geometry for ranks 2 and 5; untested | Git clone or one JSON file | README badge says Government Open Data; no licence file read | Partly verified. README read; data not sampled |
| 22 | OpenStreetMap via Geofabrik India extract, or the Planet torrent | Road geometry, NH refs (143,123 highway ways), 305,906-place gazetteer. Kilometre-stone points not yet checked. Planet files also come as torrents with a .md5 per file (OSM wiki) | Geofabrik PBF download, or Planet torrent and mirrors | ODbL, share-alike on derived databases | Partly verified. Repo copy of the 2026-10-06 extract inspected; live download and torrent not tried (hosts unreachable) |
| 23 | pothole-reporter repository (coding-parrot, MIT code) | Snapshots with source hashes and fetch receipts: MoRTH (already compiled), GePNIC notices (6,185 notices, 29 states, no awardees), PMGSY Maharashtra agreements (1,224, no contractor field), KPPP road subset. Adds no new contractor links beyond what is compiled; use its refresh tools | Git clone | Code is MIT. Data inherits each source's terms, recorded per file in docs/SOURCES.md | Verified. Cloned and compiled in the feasibility project |
| 24 | GePNIC central portals and state instances (tenders.gov.in, eprocure.gov.in, assamtenders.gov.in, hptenders.gov.in and others) | Result-of-tender pages carry awardees, and an aggregator claims 53,95,265 awards since 2018, so the volume exists. Open routes: ask each state's finance or procurement department for a bulk export (Assam published one through data.gov.in, though without awards), or RTI | Public, but search is CAPTCHA-gated. Do not solve or bypass CAPTCHAs | Government terms | Partly verified. Notices seen in the repo (no awardees); CAPTCHA gating from CivicDataLab's README and the ledger; aggregator figure unverified |
| 25 | MCA21 company master data (mca.gov.in) | Identifies contractor companies, registered office and status. Enrichment only, not a road link | Public lookup. Some fields are paid or CAPTCHA-gated | Government terms. Personal data rules apply | Unverified. Listed from prior knowledge; not reached |
| 26 | Internet Archive and Wayback Machine | Archive every cited source at citation time (Artemis rule). Recover dead tender pages | Public API and Save Page Now | Archive terms | Unverified. web.archive.org does not resolve from the sandbox (tested 2026-10-17) and the fetch tool refused a Save Page Now URL. No source here is archived yet |
| 27 | Common Crawl | Historical crawl to locate tender pages that cannot be reached live | Public index and WARC files | Common Crawl terms | Unverified. Not reachable from the sandbox (no response, 2026-10-17) |
| 28 | Hugging Face and Kaggle | Search for existing India tender or road datasets and check their licences | Public download | Per dataset | Unverified. Not reachable from the sandbox (no response, 2026-10-17) |
| 29 | GitHub search for scrapers and datasets | Leads only. Found: ranks 9 and 21, datameet/pmgsy-geosadak, answerquest/pmgsy_osm_comparison (MIT). Sarthak-Sidhant/eprocure-scrape scrapes GePNIC; not run, CAPTCHA handling unchecked | Public search (GitHub API) | Per repository | Verified. Ran ten repository searches on 2026-10-17: pmgsy 124 repos, nhai 649, gepnic 7; the combined contractor and awards queries found nothing |
| 30 | Academic Torrents and Internet Archive torrents | Only openly licensed datasets with published checksums. No India road-contractor torrent found; the one clear fit is the OSM Planet torrent (rank 22). Skip any tender dump of unknown origin | Torrent client, checksum verification | Per dataset. Verify the licence first | Unverified. Academic Torrents not reachable from the sandbox |

## Sources ruled out

- Third-party tender aggregators and paid databases (infralens, BidsFactory, DevelopmentAid, CRISIL Quantix). Terms and provenance are unclear, or access is paid or login-gated. infralens claims 53,95,265 mirrored awards; use that only as evidence that the volume exists.
- Any scraper that cracks CAPTCHAs, including the method CivicDataLab used for Himachal Pradesh. Do not run or copy it.
- eMARG contractor-per-road data. It needs a registered stakeholder login, and registering under a role you do not hold is ruled out.
- Contractor enlistment registers with individuals' names, addresses and phone numbers (Punjab PWD). They hold personal data and no road link.
- Contact fields in the NHIDCL and toll-plaza files (emails, names, phone numbers). Drop them at ingest.

## Run log, 2026-10-17

- Requests to source sites from the sandbox: none. Only github.com, api.github.com and raw.githubusercontent.com were reached: one repository clone, ten repository searches (spaced 8 seconds apart), two README reads and one directory listing.
- The User-Agent on those GitHub calls named the project and the Aitken repository URL as contact. The burner address was not used and no registrations were made. Put a monitored contact in the User-Agent before your own runs.
- The fetch tool read single pages that came up in search: the World Bank India awards page, the Open Contracting registry page for Assam, one Pune Pulse article, one Cambridge appendix and one NHIDCL PDF. No crawling.
- robots.txt is unchecked for every site in the register. The fetch tool refused a robots.txt URL that had not appeared in search.
- Wayback: web.archive.org does not resolve from the sandbox and the fetch tool refused a Save Page Now URL. No source is archived yet.
- No response from the sandbox on 2026-10-17: web.archive.org, archive.org, search.worldbank.org, data.adb.org, omms.nic.in, nhai.gov.in, planet.openstreetmap.org, commoncrawl.org, academictorrents.com, huggingface.co, kaggle.com, data.gov.in.

## Handling rules for this run

- Open access only: public pages, anonymous endpoints and open licences. No CAPTCHA solving, no logins, no registering under a role the user does not hold.
- Check robots.txt and terms of use before any request. Rate-limit requests and identify the client with a real contact address in the User-Agent.
- Personal names: the Digital Personal Data Protection Act 2023 applies. Keep firm names in the register. Individual names stay out of any public-facing output and need legal review first.
- Archive every source at citation time, through the Wayback Machine, before it is cited.
- Record each source's licence per file. ODbL share-alike applies to derived databases.
- Do not register on any portal unless no other route exists. Log every registration.

For counsel: DPDP Act section 3(c)(ii)(B) excludes personal data that a person is legally obliged to publish, and CVC Office Order 13/3/05 tells central bodies to post monthly contract summaries with contractor name and value. Whether either covers re-use here is a legal question. Both were read through secondary copies only.

## Next steps (updated 2027-01-01)

Done on 2027-01-01: most of steps 1, 2 and 4 below (robots.txt, archive, NHAI PDF, World Bank). What is left, in order:

1. Save NHAI's terms and copyright pages from a browser and record what they say about re-use.
2. Kilometre markers: check whether OSM kilometre-stone points (rank 22) can place point jobs such as the NH-48 FOBs near Pune. Toll plazas could not.
3. Look for NHAI's "completed" and "awarded" editions, and a newer edition than Oct-2025.
4. File the two RTI requests (PMC, PMRDA) drafted for the owner; drafts are in the project files, not here.
5. Steps 3, 5 and 6 below are unchanged.

## Next steps for your own network (rev 6, 2026-10-17)

1. Before any download: put a monitored contact in the User-Agent, read robots.txt and terms for nhai.gov.in, nhidcl.com, omms.nic.in and kppp.karnataka.gov.in, then archive every URL cited here with Save Page Now and record the snapshot links.
2. Pull the highway files: NHAI status PDFs and NHIDCL monthly PDFs. Extract the tables, drop email and phone columns, keep firm names, and set individual names aside for counsel. Try the toll-plaza anchors (rank 21) to place chainage on geometry.
3. Open one public OMMAS report and note whether it shows the contractor, asks for a CAPTCHA or blocks automated access. If it shows contractors with no gate, start with Maharashtra and join to Geosadak. If it needs a login or CAPTCHA, stop there.
4. Pull the World Bank India awards by API and the ADB XLSX, filter to roads, and record the attribution lines. Rerun the Vonter pipeline with a wider KPPP department scope.
5. For Pune: look for the PMRDA defect-liability list on pmrda.gov.in. If it names no contractors, file RTI requests with PMC and PMRDA for defect-liability registers, work orders and award letters, asking for road name, contractor and defect-liability end date.
6. Put one question to counsel: whether the DPDP Act and the CVC publication order let you re-use individuals' names that public bodies publish. Until then, publish firm names only.
