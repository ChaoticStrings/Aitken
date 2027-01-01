"""Shared parsing for contract importers (nhai_pdf.py, worldbank_awards.py). Stdlib only.

Every importer writes the same intermediate: a JSON file {"source": ..., "funnel": ..., "contracts": [...]}, whose
contract records have the fields build_highways.py already reads from pothole-reporter's MoRTH snapshot
(record_id, contractor, title, chainages, state_code, highway_refs, lifecycle_status, start_date, ...). So one
geometry step serves every highway source, and a new source needs only an importer.
"""
import datetime, re

# Codes follow build_highways.py (which follows the state outlines it uses): Telangana is TS, Odisha OD, Ladakh LA.
STATES = {
    "andaman and nicobar islands": "AN", "andaman and nicobar": "AN", "andhra pradesh": "AP", "arunachal pradesh": "AR", "assam": "AS",
    "bihar": "BR", "chandigarh": "CH", "chhattisgarh": "CG", "dadra and nagar haveli": "DH", "daman and diu": "DH", "goa": "GA",
    "gujarat": "GJ", "haryana": "HR", "himachal pradesh": "HP", "jammu and kashmir": "JK", "jharkhand": "JH", "karnataka": "KA",
    "kerala": "KL", "ladakh": "LA", "lakshadweep": "LD", "madhya pradesh": "MP", "maharashtra": "MH", "manipur": "MN",
    "meghalaya": "ML", "mizoram": "MZ", "delhi": "DL", "nct of delhi": "DL", "nagaland": "NL", "odisha": "OD", "orissa": "OD",
    "puducherry": "PY", "punjab": "PB", "rajasthan": "RJ", "sikkim": "SK", "tamil nadu": "TN", "telangana": "TS", "tripura": "TR",
    "uttar pradesh": "UP", "uttarakhand": "UK", "uttaranchal": "UK", "west bengal": "WB",
}
_STATE_RE = re.compile(r"\b(" + "|".join(sorted((re.escape(k).replace(r"\ ", r"\s+") for k in STATES), key=len, reverse=True)) + r")\b", re.I)


def _norm(s):
    return " ".join((s or "").replace("&", " and ").lower().split())


def state_codes(cell):
    """A State cell ("Maharashtra", "Gujarat,\\nMaharashtra") -> codes. Each comma- or line-separated part must be a
    whole state name: the Jan-2025 PDF cuts cells at the edge ("ujarat, Maharashtr"), and guessing from a fragment
    would put a contract in the wrong state without anyone noticing."""
    out = []
    for part in re.split(r"[,/]", cell or ""):
        if not part.strip(): continue
        # "Himachal\nPradesh" is one name wrapped by the PDF; "Gujarat\nMaharashtra" is two. Try the whole part first.
        whole = STATES.get(_norm(part))
        codes = [whole] if whole else [STATES.get(_norm(line)) for line in part.split("\n") if line.strip()]
        if not codes or None in codes: return []     # one unreadable part makes the whole cell unreadable
        for code in codes:
            if code not in out: out.append(code)
    return out


def state_codes_in_text(text):
    """States named anywhere in free text ("... in the State of Himachal Pradesh"), in order of first mention."""
    out = []
    for m in _STATE_RE.finditer(" ".join((text or "").replace("&", " and ").split())):
        code = STATES[_norm(m.group(1))]
        if code not in out: out.append(code)
    return out


def highway_refs(column, title):
    """-> ["NH-48", ...] in OSM's spelling. The NH column wins; the title is the fallback.
    "4 [New NH-48]": after the 2010 renumbering OSM carries the new number, so the new one is taken."""
    col = (column or "").strip()
    m = re.search(r"new\s*nh[-\s]*(\d+)\s?([A-Z]{1,2})?\b", col, re.I)
    if m: return [f"NH-{m.group(1)}{(m.group(2) or '').upper()}"]
    out = []
    for m in re.finditer(r"(?:\b(?i:(NE|NH))[-\s]*)?(?<![\d.])(\d{1,4})\s?([A-Z]{1,2})?\b", col):
        r = f"{(m.group(1) or 'NH').upper()}-{m.group(2)}{m.group(3) or ''}"
        if r not in out: out.append(r)
    if out: return out
    for m in re.finditer(r"\b(?i:(NE|NH))[-\s]?(\d{1,4})([A-Z]{0,2})\b", title or ""):
        r = f"{m.group(1).upper()}-{m.group(2)}{m.group(3)}"
        if r not in out: out.append(r)
    return out


_NUM = r"(-?\d+(?:[.+/]\d+)?)(?![\dA-Za-z])"          # an expressway can start before its zero: "Km -0.600"
_KEY = r"\b(?:km|ch)\b\.?\s*"
_RANGE = re.compile(_KEY + _NUM + r"\s*(?:to|-|–)\s*(?:" + _KEY + r")?" + _NUM, re.I)
_POINT = re.compile(_KEY + _NUM, re.I)


def _km(s):
    """'865+350' and '20/400' are km+metres (865.35, 20.4); '50.700' is already km. '12+68' is 12 km 68 m."""
    m = re.fullmatch(r"(-?)(\d+)[+/](\d+)", s)    # "-0+342" (Sr. 842 of the Oct-2025 PDF) is 342 m before zero
    if not m: return round(float(s), 3)
    return round((-1 if m.group(1) else 1) * (int(m.group(2)) + int(m.group(3)) / 1000), 3)


_LENGTH = re.compile(r"\blength\b[\s:=-]*(?:km\b\.?\s*)?-?\d+(?:[.+/]\d+)?", re.I)


def parse_chainages(text):
    """Chainage ranges and points named in a project title -> [{"start_km", "end_km"}], in order of appearance.
    A point job (an underpass at one km) is a zero-length span. Only numbers after "Km" or "Ch" count, so blackspot
    ids like MH-04-27, lane counts and NH numbers are never read as kilometres."""
    # "length km 140.350" says how long, not where: blank it out (same width, so positions still line up)
    t = _LENGTH.sub(lambda m: " " * len(m.group(0)), text or ""); found, used = [], []
    for m in _RANGE.finditer(t):
        a, b = sorted((_km(m.group(1)), _km(m.group(2)))); found.append((m.start(), a, b)); used.append((m.start(), m.end()))
    pts = [m for m in _POINT.finditer(t) if not any(s <= m.start() < e for s, e in used)]
    i = 0
    while i < len(pts):
        p = pts[i]
        if i + 1 < len(pts):
            q = pts[i + 1]; gap = t[p.end():q.start()]
            # "(Design Km 32.910) to Bbb (Design Km 89.090)": a range whose ends sit in separate brackets
            if len(gap) <= 40 and re.search(r"\bto\b", gap, re.I):
                a, b = sorted((_km(p.group(1)), _km(q.group(1)))); found.append((p.start(), a, b)); i += 2; continue
        v = _km(p.group(1)); found.append((p.start(), v, v)); i += 1
    return [{"start_km": a, "end_km": b} for _, a, b in sorted(found)]


def iso_date(s):
    """Day-first dates as Indian sources print them (15/10/2020, 08-02-2022), or ISO; None when not a real date."""
    s = (s or "").strip()
    m = re.match(r"^(\d{4})-(\d{2})-(\d{2})", s) or None
    try:
        if m: return datetime.date(int(m.group(1)), int(m.group(2)), int(m.group(3))).isoformat()
        m = re.fullmatch(r"(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})", s)
        if m: return datetime.date(int(m.group(3)), int(m.group(2)), int(m.group(1))).isoformat()
    except ValueError:
        return None
    return None


def tidy(s):
    """PDF cells break inside names ("G R Infraprojects\\nLimited"); one space everywhere."""
    return " ".join((s or "").split())
