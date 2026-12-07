#!/usr/bin/env python3
"""Export measurement history from the Posyandu Bonto Ulu workbook.

This is a one-off helper for the legacy import. It reads the workbook without
modifying it, matches children to the current roster CSV by child NIK and
normalized name + birth date, and writes import_database/data/measurements.csv
in the format expected by import_database/lib/importer.js.

Only measurements for children that already exist in the roster are exported.
Children in the workbook that are not in the roster are listed in a masked
reconciliation report for manual review. Clear unit/column entry mistakes are
corrected; ambiguous values are left unchanged and reported.
"""

from __future__ import annotations

import csv
import datetime as dt
import os
import re
import sys
import zipfile
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
XLSX = ROOT / "data" / "source" / "posyandubontoulu2025.xlsx"
ROSTER = Path(os.environ.get("ROSTER_CSV", ROOT / "data" / "import-data-byname.csv"))
OUTPUT = Path(os.environ.get("MEASUREMENTS_CSV", ROOT / "data" / "measurements.csv"))
REPORT = Path(os.environ.get(
    "RECONCILIATION_REPORT",
    ROOT / "reports" / f"excel-reconciliation-{dt.datetime.now():%Y%m%d-%H%M%S}.md",
))

# Excel rows whose child identity is confirmed by exact parent + exact/full child
# name, but whose birth date or spelling differs from the current roster. The
# value is the roster child NIK, which is stable even when roster line numbers
# move. Measurements are attached to the roster child without changing its
# birth date, except for the two impossible-birth cases already fixed in the
# roster clean-up script.
MANUAL_MATCHES: dict[int, str] = {
    97: "7308210607249310",   # Muh Alfatir / MUH ALFATIR
    106: "7308211208243958",  # Muh Syahril / MUH SYAHRIL
    107: "7308214603239440",  # Safaira Maryam Azzahra
    108: "7308210702222273",  # Muhammad Arsya Al Ghazali
    109: "7308214605249618",  # Nurul Lulu Hilyahtul Jannah
    110: "7308215106234520",  # Nurul Annisa Kasturi Naim
    111: "7308210507229104",  # Rafkha Zaydan Nadif
    112: "7308210901243796",  # Muhammad Ahzan
    114: "7308210906231419",  # Muhammad Almutakabbir
    115: "7308211110237386",  # Muhammad Arham
    116: "7308210803246752",  # Muhammad Alfahri
    118: "7308214501222471",  # Nurfadilla
    119: "7308214807244316",  # Hadeeqa Alana Azzahra
    122: "7308214602241598",  # Arsyila Faizah Rezky
    128: "7308215003259156",  # Sumayyah Khaerunnisa / KHAIRUNNISA
    53: "7308214412212518",   # Mirnawati / MIRNAWATI
    120: "7308211104211059",  # Ahmad Ghibran S / AHMAD GHIBRAN S
    136: "7308211105256580",  # Muhammad Al-Abrar R / AL ABRAR RUSLI
    137: "7308210601259126",  # Muhammad Yusuf / MINARTI
    142: "7308210508259780",  # Muhammad Adrian / MUH ADRIAN
    143: "7308214909252054",  # Kkaneysha naura ansar / KANEYSHA
    145: "7308211209257561",  # Muhammad Rafisqy Akbar / RAFISQI
}

SHEET_NAME = "BALITA EPPGBM"
M = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
R = "{http://schemas.openxmlformats.org/officeDocument/2006/relationships}"

MONTHS = {
    "JANUARI": 1, "JANUARY": 1, "JAN": 1,
    "FEBRUARI": 2, "FEBRUARY": 2, "FEB": 2,
    "MARET": 3, "MARCH": 3, "MAR": 3,
    "APRIL": 4, "APR": 4,
    "MEI": 5, "MAY": 5,
    "JUNI": 6, "JUNE": 6, "JUN": 6,
    "JULI": 7, "JULY": 7, "JUL": 7,
    "AGUSTUS": 8, "AUGUST": 8, "AGU": 8, "AUG": 8,
    "SEPTEMBER": 9, "SEPT": 9, "SEP": 9,
    "OKTOBER": 10, "OCTOBER": 10, "OKT": 10, "OCT": 10,
    "NOVEMBER": 11, "NOV": 11,
    "DESEMBER": 12, "DECEMBER": 12, "DES": 12, "DEC": 12,
}

TODAY = dt.date.today()


def die(message: str) -> None:
    print(f"ERROR: {message}", file=sys.stderr)
    raise SystemExit(1)


def colnum(ref: str) -> int:
    letters = re.match(r"([A-Z]+)", ref).group(1)
    n = 0
    for ch in letters:
        n = n * 26 + (ord(ch) - 64)
    return n


def colname(n: int) -> str:
    s = ""
    while n:
        n, r = divmod(n - 1, 26)
        s = chr(65 + r) + s
    return s


def cell(vals: dict[int, object], c: int) -> str:
    value = vals.get(c, "")
    if isinstance(value, tuple):
        return str(value[0]).strip()
    return str(value).strip()


def cell_style(vals: dict[int, object], c: int) -> str | None:
    value = vals.get(c)
    if isinstance(value, tuple):
        return value[1]
    return None


def digits(value: object) -> str:
    return re.sub(r"\D", "", str(value or ""))


def nik16(value: object) -> str:
    d = digits(value)
    return d if len(d) == 16 else ""


def norm_name(value: object) -> str:
    return re.sub(r"[^a-z0-9]+", " ", str(value or "").lower()).strip()


def mask_name(value: object) -> str:
    s = str(value or "").strip()
    return f"{s[0]}***" if s else ""


def mask_nik(value: object) -> str:
    d = digits(value)
    return f"****{d[-4:]}" if d else ""


def parse_birth(value: object) -> dt.date | None:
    s = str(value or "").strip()
    if not s:
        return None
    try:
        n = float(s)
        if 20000 <= n <= 80000:
            return dt.date(1899, 12, 30) + dt.timedelta(days=n)
    except ValueError:
        pass
    for fmt in ("%d/%m/%Y", "%d-%m-%Y", "%Y-%m-%d", "%Y/%m/%d"):
        try:
            return dt.datetime.strptime(s, fmt).date()
        except ValueError:
            continue
    return None


def parse_number(value: object) -> float | None:
    s = str(value or "").strip()
    if not s or s.upper() in {"#NUM!", "#VALUE!", "#DIV/0!", "-", "N/A"}:
        return None
    s = s.replace(",", ".")
    s = re.sub(r"\s+", "", s)
    s = re.sub(r"[^0-9.\-]", "", s)
    try:
        x = float(s)
        return x if x > 0 else None
    except ValueError:
        return None


def fmt_number(value: float | None) -> str:
    if value is None:
        return ""
    return f"{value:.2f}".rstrip("0").rstrip(".")


def parse_measure_date(value: object) -> dt.date | None:
    s = str(value or "").strip()
    if not s:
        return None
    try:
        n = float(s)
        if 20000 <= n <= 80000:
            return dt.date(1899, 12, 30) + dt.timedelta(days=n)
    except ValueError:
        pass

    t = s.replace("\u2026", " ")
    t = re.sub(r"[^A-Za-z0-9]+", " ", t).strip().upper()
    year_match = re.search(r"\b(20\d{2})\b", t)
    year = int(year_match.group(1)) if year_match else None
    month = None
    for name, number in MONTHS.items():
        if re.search(r"\b" + re.escape(name) + r"\b", t):
            month = number
            break
    if not year or not month:
        return None

    without_year = re.sub(r"\b20\d{2}\b", " ", t)
    numbers = re.findall(r"\b(\d{1,2})\b", without_year)
    day = int(numbers[0]) if numbers else 2
    try:
        return dt.date(year, month, day)
    except ValueError:
        return None


def fix_date_sequence(dates: list[dt.date | None]) -> list[dt.date]:
    fixed: list[dt.date] = []
    for index, value in enumerate(dates):
        if value is None:
            die(f"tanggal pengukuran kolom ke-{index + 1} tidak bisa dibaca")
        if fixed and value <= fixed[-1]:
            try:
                candidate = value.replace(year=value.year + 1)
            except ValueError:
                candidate = None
            if candidate and candidate > fixed[-1]:
                value = candidate
        fixed.append(value)
    for previous, current in zip(fixed, fixed[1:]):
        if current <= previous:
            die(f"urutan tanggal pengukuran tidak naik: {previous} lalu {current}")
    return fixed


def time_to_decimal(value: float) -> float:
    """Convert an Excel time fraction (e.g. 10:05) to the literal decimal 10.05."""
    total_minutes = round(value * 24 * 60)
    hours, minutes = divmod(total_minutes, 60)
    return round(hours + minutes / 100, 2)


def correct_measurements(
    weight: float | None,
    height: float | None,
    head: float | None,
    arm: float | None,
    weight_is_time: bool = False,
    arm_is_time: bool = False,
) -> tuple[
    float | None,
    float | None,
    float | None,
    float | None,
    list[tuple[str, float, float, str]],
]:
    """Fix clear unit/column entry errors without inventing new measurements."""
    notes: list[tuple[str, float, float, str]] = []

    if weight_is_time and weight is not None and 0 < weight < 1:
        corrected = time_to_decimal(weight)
        notes.append(("weightKg", weight, corrected, "sel berformat waktu dibaca sebagai desimal"))
        weight = corrected

    if arm_is_time and arm is not None and 0 < arm < 1:
        corrected = time_to_decimal(arm)
        notes.append(("armCm", arm, corrected, "sel berformat waktu dibaca sebagai desimal"))
        arm = corrected

    # Newborn columns are sometimes filled as TB=gram, BB=cm.
    if weight is not None and height is not None and height > 150 and 20 <= weight <= 150:
        corrected_weight = round(height / 1000, 2)
        corrected_height = weight
        notes.append(("weightKg", weight, corrected_weight, "TB berisi berat lahir (gram), BB berisi panjang (cm)"))
        notes.append(("heightCm", height, corrected_height, "TB berisi berat lahir (gram), BB berisi panjang (cm)"))
        weight, height = corrected_weight, corrected_height

    # Weight and height entered in the wrong columns.
    if weight is not None and height is not None and weight > 30 and height < 20:
        notes.append(("weightKg", weight, height, "kolom BB dan TB tertukar"))
        notes.append(("heightCm", height, weight, "kolom BB dan TB tertukar"))
        weight, height = height, weight

    # Birth weight in grams.
    if weight is not None and height is not None and weight > 1000 and height < 60:
        corrected = round(weight / 1000, 2)
        notes.append(("weightKg", weight, corrected, "berat lahir dalam gram"))
        weight = corrected

    # Decimal point shifted two places (e.g. 1275 -> 12.75).
    if weight is not None and height is not None and weight > 1000 and height >= 60:
        corrected = round(weight / 100, 2)
        notes.append(("weightKg", weight, corrected, "titik desimal bergeser dua digit"))
        weight = corrected

    # Head and arm circumference entered in the wrong columns.
    if head is not None and arm is not None and head < 20 and arm > 30:
        notes.append(("headCm", head, arm, "kolom lingkar kepala dan lingkar lengan tertukar"))
        notes.append(("armCm", arm, head, "kolom lingkar kepala dan lingkar lengan tertukar"))
        head, arm = arm, head

    return weight, height, head, arm, notes


def load_sheet_rows(path: Path, sheet_name: str) -> tuple[list[tuple[int, dict[int, tuple[str, str | None]]]], set[str]]:
    with zipfile.ZipFile(path) as z:
        workbook = ET.fromstring(z.read("xl/workbook.xml"))
        rels = ET.fromstring(z.read("xl/_rels/workbook.xml.rels"))
        relmap = {rel.get("Id"): rel.get("Target") for rel in rels}
        shared: list[str] = []
        if "xl/sharedStrings.xml" in z.namelist():
            sst = ET.fromstring(z.read("xl/sharedStrings.xml"))
            for si in sst.findall(M + "si"):
                shared.append("".join(t.text or "" for t in si.iter(M + "t")))

        sheet = next((s for s in workbook.findall(".//" + M + "sheet") if s.get("name") == sheet_name), None)
        if sheet is None:
            die(f"sheet {sheet_name!r} tidak ditemukan")
        target = relmap[sheet.get(R + "id")]
        if not target.startswith("xl/"):
            target = "xl/" + target.lstrip("/")
        root = ET.fromstring(z.read(target))

        styles = ET.fromstring(z.read("xl/styles.xml"))
        number_formats = {
            int(nf.get("numFmtId")): nf.get("formatCode")
            for nf in styles.findall(".//" + M + "numFmt")
        }
        cell_xfs = styles.find(M + "cellXfs").findall(M + "xf")
        time_styles: set[str] = set()
        for index, xf in enumerate(cell_xfs):
            number_format_id = int(xf.get("numFmtId", "0"))
            number_format = (number_formats.get(number_format_id) or "").lower()
            if number_format_id in {18, 19, 20, 21, 45, 46, 47} or (
                "h" in number_format and "m" in number_format
            ):
                time_styles.add(str(index))

        rows: list[tuple[int, dict[int, tuple[str, str | None]]]] = []
        for row in root.findall(".//" + M + "sheetData/" + M + "row"):
            values: dict[int, tuple[str, str | None]] = {}
            for c in row.findall(M + "c"):
                ref = c.get("r")
                cell_type = c.get("t")
                v = c.find(M + "v")
                value = v.text if v is not None else ""
                if cell_type == "s":
                    value = shared[int(value)]
                elif cell_type == "inlineStr":
                    value = "".join(x.text or "" for x in c.iter(M + "t"))
                values[colnum(ref)] = (value, c.get("s"))
            rows.append((int(row.get("r")), values))
        return rows, time_styles


def read_roster(path: Path) -> tuple[dict[tuple[str, str], dict[str, str]], dict[str, dict[str, str]], list[dict[str, str]]]:
    with path.open(encoding="utf-8-sig", newline="") as handle:
        reader = csv.DictReader(handle)
        rows = [
            {(key or "").strip(): (value or "").strip() for key, value in raw.items()}
            for raw in reader
        ]
    by_key: dict[tuple[str, str], dict[str, str]] = {}
    by_nik: dict[str, dict[str, str]] = {}
    duplicate_keys: list[tuple[str, str]] = []
    duplicate_niks: list[str] = []
    for row in rows:
        key = (norm_name(row.get("nama_anak")), row.get("tgl_lahir", ""))
        if key[0] and key[1]:
            if key in by_key:
                duplicate_keys.append(key)
            else:
                by_key[key] = row
        nik = nik16(row.get("child_nik"))
        if nik:
            if nik in by_nik:
                duplicate_niks.append(nik)
            else:
                by_nik[nik] = row
    if duplicate_keys:
        die(f"roster punya nama+tanggal lahir duplikat: {duplicate_keys[:5]}")
    if duplicate_niks:
        die(f"roster punya NIK anak duplikat: {duplicate_niks[:5]}")
    return by_key, by_nik, rows


def roster_identity(row: dict[str, str]) -> tuple[object, ...]:
    nik = nik16(row.get("child_nik"))
    if nik:
        return ("nik", nik)
    return ("key", norm_name(row.get("nama_anak")), row.get("tgl_lahir", ""))


def measurement_groups(rows: list[tuple[int, dict[int, tuple[str, str | None]]]]) -> tuple[int, int, int, list[dict[str, object]]]:
    rowmap = {rn: vals for rn, vals in rows}
    header_row = None
    for rn, vals in rows:
        if "NAMA ANAK" in cell(vals, 5).upper() and "TANGGAL LAHIR" in cell(vals, 6).upper():
            header_row = rn
            break
    if header_row is None:
        die("baris header (NAMA ANAK / TANGGAL LAHIR) tidak ditemukan")

    date_row = header_row + 1
    sub_row = header_row + 2
    data_start = sub_row + 1
    max_col = max((max(vals) for _, vals in rows if vals), default=0)

    groups: list[dict[str, object]] = []
    start = 16
    while start <= max_col:
        headers = [cell(rowmap.get(sub_row, {}), start + i).upper() for i in range(5)]
        if not any(h in {"BB", "TB"} for h in headers):
            break
        weight = height = arm = head = None
        for i, header in enumerate(headers):
            if header == "BB":
                weight = start + i
            elif header == "TB":
                height = start + i
            elif header.startswith("LILA"):
                arm = start + i
            elif header.startswith("L KEP") or header.startswith("LK"):
                head = start + i
        if weight is None or height is None:
            die(f"grup pengukuran {colname(start)}..{colname(start + 4)} tidak punya BB/TB")
        groups.append({
            "start": start,
            "end": start + 4,
            "date_raw": cell(rowmap.get(date_row, {}), start),
            "weight": weight,
            "height": height,
            "arm": arm,
            "head": head,
        })
        start += 5

    if not groups:
        die("tidak ada grup pengukuran BB/TB")

    parsed_dates = fix_date_sequence([parse_measure_date(g["date_raw"]) for g in groups])
    for group, date in zip(groups, parsed_dates):
        group["date"] = date

    return header_row, date_row, data_start, groups


def main() -> None:
    if not XLSX.exists():
        die(f"file Excel tidak ditemukan: {XLSX}")
    if not ROSTER.exists():
        die(f"roster CSV tidak ditemukan: {ROSTER}")

    rows, time_styles = load_sheet_rows(XLSX, SHEET_NAME)
    header_row, date_row, data_start, groups = measurement_groups(rows)
    roster_by_key, roster_by_nik, roster_rows = read_roster(ROSTER)

    data_rows = [(rn, vals) for rn, vals in rows if rn >= data_start and cell(vals, 5)]
    if not data_rows:
        die("tidak ada baris data anak")

    # Parse and correct measurements once per Excel row. Corrections are limited
    # to clear unit/column mistakes; ambiguous values are left untouched and
    # reported for manual review.
    measurements_by_row: dict[int, list[dict[str, object]]] = {}
    corrections: list[dict[str, object]] = []
    for rn, vals in data_rows:
        birth = parse_birth(cell(vals, 6))
        row_measurements: list[dict[str, object]] = []
        for group in groups:
            weight_col = int(group["weight"])
            height_col = int(group["height"])
            head_col = int(group["head"]) if group["head"] else None
            arm_col = int(group["arm"]) if group["arm"] else None
            weight = parse_number(cell(vals, weight_col))
            height = parse_number(cell(vals, height_col))
            head = parse_number(cell(vals, head_col)) if head_col else None
            arm = parse_number(cell(vals, arm_col)) if arm_col else None
            weight_is_time = cell_style(vals, weight_col) in time_styles
            arm_is_time = bool(arm_col and cell_style(vals, arm_col) in time_styles)
            weight, height, head, arm, notes = correct_measurements(
                weight,
                height,
                head,
                arm,
                weight_is_time=weight_is_time,
                arm_is_time=arm_is_time,
            )
            for field, original, corrected, reason in notes:
                corrections.append({
                    "row": rn,
                    "name": cell(vals, 5),
                    "birth": birth,
                    "date": group["date"],
                    "field": field,
                    "original": original,
                    "corrected": corrected,
                    "reason": reason,
                })
            row_measurements.append({
                "date": group["date"],
                "weightKg": weight,
                "heightCm": height,
                "headCm": head,
                "armCm": arm,
            })
        measurements_by_row[rn] = row_measurements

    # Build candidates, grouped by roster identity. A child NIK is the strongest
    # key. If NIK and name+birth disagree, prefer name+birth and record the
    # conflict, because a wrong NIK would attach measurements to another child.
    candidates: dict[tuple[object, ...], list[dict[str, object]]] = defaultdict(list)
    unmatched: list[dict[str, object]] = []
    invalid_birth: list[dict[str, object]] = []
    nik_only_matches: list[dict[str, object]] = []
    name_birth_conflicts: list[dict[str, object]] = []
    manual_matches: list[dict[str, object]] = []
    manual_conflicts: list[dict[str, object]] = []

    for rn, vals in data_rows:
        birth = parse_birth(cell(vals, 6))
        if birth is None:
            invalid_birth.append({"row": rn, "name": cell(vals, 5), "birth_raw": cell(vals, 6), "ket": cell(vals, 2)})
            continue
        key = (norm_name(cell(vals, 5)), birth.isoformat())
        excel_nik = nik16(cell(vals, 4)) or nik16(cell(vals, 3))
        nik_match = roster_by_nik.get(excel_nik) if excel_nik else None
        key_match = roster_by_key.get(key)

        if nik_match is not None and key_match is not None:
            if nik_match is key_match:
                roster = nik_match
                match_type = "nik+name"
            else:
                roster = key_match
                match_type = "name (NIK conflict)"
                name_birth_conflicts.append({
                    "row": rn,
                    "excel_name": cell(vals, 5),
                    "excel_birth": birth,
                    "excel_nik": excel_nik,
                    "nik_roster": nik_match,
                    "key_roster": key_match,
                    "ket": cell(vals, 2),
                })
        elif nik_match is not None:
            roster = nik_match
            match_type = "nik"
            nik_only_matches.append({
                "row": rn,
                "excel_name": cell(vals, 5),
                "excel_birth": birth,
                "excel_nik": excel_nik,
                "roster": nik_match,
                "ket": cell(vals, 2),
            })
        elif key_match is not None:
            roster = key_match
            match_type = "name"
        else:
            manual_nik = MANUAL_MATCHES.get(rn)
            manual_roster = roster_by_nik.get(manual_nik) if manual_nik else None
            if manual_nik and manual_roster is None:
                manual_conflicts.append({
                    "row": rn,
                    "excel_name": cell(vals, 5),
                    "excel_birth": birth,
                    "roster_nik": manual_nik,
                    "reason": "NIK roster untuk manual match tidak ditemukan",
                })
                manual_roster = None
            elif manual_nik and candidates.get(roster_identity(manual_roster), []):
                manual_conflicts.append({
                    "row": rn,
                    "excel_name": cell(vals, 5),
                    "excel_birth": birth,
                    "roster_nik": manual_nik,
                    "reason": "Anak sudah cocok dengan baris Excel lain",
                })
                manual_roster = None

            if manual_roster is not None:
                roster = manual_roster
                match_type = "manual"
                manual_matches.append({
                    "row": rn,
                    "excel_name": cell(vals, 5),
                    "excel_birth": birth,
                    "excel_parent": cell(vals, 9),
                    "roster": manual_roster,
                    "ket": cell(vals, 2),
                })
            else:
                unmatched.append({
                    "row": rn,
                    "name": cell(vals, 5),
                    "birth": birth,
                    "birth_raw": cell(vals, 6),
                    "parent": cell(vals, 9),
                    "parent_nik": cell(vals, 10),
                    "ket": cell(vals, 2),
                })
                continue

        count = sum(
            1
            for measurement in measurements_by_row[rn]
            if measurement["weightKg"] is not None and measurement["heightCm"] is not None
        )
        candidates[roster_identity(roster)].append({
            "row": rn,
            "vals": vals,
            "ket": cell(vals, 2).strip(),
            "measurement_count": count,
            "roster": roster,
            "birth": birth,
            "match_type": match_type,
        })

    # Choose one Excel row per roster child. Prefer rows without an administrative
    # note (Lulus/Pindah/Ganda/etc.), then the row with the most measurements.
    chosen: dict[tuple[str, str], dict[str, object]] = {}
    skipped_candidates: list[dict[str, object]] = []
    for key, items in candidates.items():
        ranked = sorted(
            items,
            key=lambda item: (
                1 if item["ket"] else 0,
                -int(item["measurement_count"]),
                int(item["row"]),
            ),
        )
        chosen[key] = ranked[0]
        for skipped in ranked[1:]:
            skipped_candidates.append({
                "key": key,
                "chosen_row": ranked[0]["row"],
                "skipped_row": skipped["row"],
                "skipped_ket": skipped["ket"],
                "skipped_measurements": skipped["measurement_count"],
            })

    output_rows: list[dict[str, object]] = []
    duplicate_outputs: list[dict[str, object]] = []
    unmatchable: list[dict[str, object]] = []
    skipped_missing = 0
    out_of_range: list[dict[str, object]] = []
    before_birth: list[dict[str, object]] = []
    seen: set[tuple[str, str]] = set()

    for key, item in sorted(chosen.items(), key=lambda pair: int(pair[1]["row"])):
        roster = item["roster"]
        child_nik = nik16(roster.get("child_nik"))
        parent_nik = nik16(roster.get("parent_nik")) if not child_nik else ""
        if not child_nik and not parent_nik:
            unmatchable.append({
                "row": item["row"],
                "name": roster.get("nama_anak"),
                "birth": roster.get("tgl_lahir"),
                "child_nik": roster.get("child_nik"),
                "parent_nik": roster.get("parent_nik"),
            })
            continue

        for measurement in measurements_by_row[int(item["row"])]:
            weight = measurement["weightKg"]
            height = measurement["heightCm"]
            if weight is None or height is None:
                skipped_missing += 1
                continue
            head = measurement["headCm"]
            arm = measurement["armCm"]
            measure_date = measurement["date"]
            assert isinstance(measure_date, dt.date)

            roster_birth = parse_birth(roster.get("tgl_lahir"))
            if roster_birth and measure_date < roster_birth:
                before_birth.append({
                    "row": item["row"],
                    "child": roster.get("nama_anak"),
                    "birth": roster_birth,
                    "date": measure_date,
                    "weightKg": weight,
                    "heightCm": height,
                })
                continue

            if not (0.5 <= weight <= 50):
                out_of_range.append({"row": item["row"], "child": roster.get("nama_anak"), "date": measure_date, "field": "weightKg", "value": weight})
            if not (20 <= height <= 150):
                out_of_range.append({"row": item["row"], "child": roster.get("nama_anak"), "date": measure_date, "field": "heightCm", "value": height})
            if head is not None and not (20 <= head <= 60):
                out_of_range.append({"row": item["row"], "child": roster.get("nama_anak"), "date": measure_date, "field": "headCm", "value": head})
            if arm is not None and not (5 <= arm <= 30):
                out_of_range.append({"row": item["row"], "child": roster.get("nama_anak"), "date": measure_date, "field": "armCm", "value": arm})

            ref = child_nik or parent_nik
            dedupe_key = (ref, measure_date.isoformat())
            if dedupe_key in seen:
                duplicate_outputs.append({"row": item["row"], "child": roster.get("nama_anak"), "date": measure_date, "ref": ref})
                continue
            seen.add(dedupe_key)

            output_rows.append({
                "child_nik": child_nik,
                "parent_nik": parent_nik,
                "child_name": roster.get("nama_anak", ""),
                "child_birth": roster.get("tgl_lahir", ""),
                "measure_date": measure_date.isoformat(),
                "weightKg": weight,
                "heightCm": height,
                "headCm": head,
                "armCm": arm,
                "excel_row": item["row"],
            })

    # Write the measurement CSV.
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    if OUTPUT.exists():
        backup = OUTPUT.with_name(OUTPUT.name + f".bak-{dt.datetime.now():%Y%m%d-%H%M%S}")
        OUTPUT.replace(backup)
        print(f"Backup file lama: {backup}")

    header = ["child_nik", "parent_nik", "child_name", "child_birth", "measure_date", "weightKg", "heightCm", "headCm", "armCm"]
    with OUTPUT.open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.writer(handle, lineterminator="\r\n")
        writer.writerow(header)
        for row in output_rows:
            writer.writerow([
                row["child_nik"],
                row["parent_nik"],
                row["child_name"],
                row["child_birth"],
                row["measure_date"],
                fmt_number(row["weightKg"]),
                fmt_number(row["heightCm"]),
                fmt_number(row["headCm"]),
                fmt_number(row["armCm"]),
            ])

    dates = sorted({row["measure_date"] for row in output_rows})
    children = {(row["child_nik"] or row["parent_nik"], row["child_name"], row["child_birth"]) for row in output_rows}
    matched_keys = len(chosen)
    matched_rows = sum(len(items) for items in candidates.values())
    unmatched_by_ket = Counter(item["ket"].strip().lower() or "(kosong)" for item in unmatched)
    unmatched_by_year = Counter(item["birth"].year for item in unmatched)

    # Masked reconciliation report for manual review.
    REPORT.parent.mkdir(parents=True, exist_ok=True)
    lines: list[str] = []
    lines.append("# Rekonsiliasi Excel Posyandu Bonto Ulu")
    lines.append("")
    lines.append(f"- **Dibuat:** {dt.datetime.now():%Y-%m-%d %H:%M:%S}")
    lines.append(f"- **Excel:** `{XLSX}`")
    lines.append(f"- **Roster:** `{ROSTER}`")
    lines.append(f"- **Output pengukuran:** `{OUTPUT}`")
    lines.append("")
    lines.append("## Ringkasan")
    lines.append("")
    lines.append("| Tahap | Jumlah |")
    lines.append("|---|---:|")
    lines.append(f"| Baris data Excel | {len(data_rows)} |")
    lines.append(f"| Baris Excel yang cocok ke roster | {matched_rows} |")
    lines.append(f"| Anak unik yang cocok | {matched_keys} |")
    lines.append(f"| Baris cocok lewat NIK saja | {len(nik_only_matches)} |")
    lines.append(f"| Baris cocok manual (nama orang tua + nama anak) | {len(manual_matches)} |")
    lines.append(f"| Konflik NIK vs nama+tanggal lahir | {len(name_birth_conflicts)} |")
    lines.append(f"| Koreksi nilai otomatis | {len(corrections)} |")
    lines.append(f"| Baris pengukuran dibuat | {len(output_rows)} |")
    lines.append(f"| Anak dengan pengukuran | {len(children)} |")
    lines.append(f"| Baris Excel tidak cocok | {len(unmatched)} |")
    lines.append(f"| Baris dengan tanggal lahir invalid | {len(invalid_birth)} |")
    lines.append(f"| Duplikat Excel yang dilewati | {len(skipped_candidates)} |")
    lines.append(f"| Duplikat output yang dilewati | {len(duplicate_outputs)} |")
    lines.append(f"| Bulan tanpa BB/TB | {skipped_missing} |")
    lines.append(f"| Pengukuran sebelum tanggal lahir (dilewati) | {len(before_birth)} |")
    lines.append("")
    lines.append("## Tanggal pengukuran yang dipakai")
    lines.append("")
    for group in groups:
        lines.append(f"- `{group['date']}` (kolom {colname(int(group['start']))}-{colname(int(group['end']))})")
    lines.append("")
    lines.append("## Cocok lewat NIK saja")
    lines.append("")
    lines.append("NIK anak sama, tetapi ejaan nama atau tanggal lahir di Excel berbeda dari roster.")
    lines.append("Pengukuran tetap ditempelkan lewat NIK anak.")
    lines.append("")
    if nik_only_matches:
        lines.append("| Baris | Nama Excel | Tgl lahir Excel | NIK | Nama roster | Tgl lahir roster | KET |")
        lines.append("|---:|---|---|---|---|---|---|")
        for item in sorted(nik_only_matches, key=lambda x: x["row"]):
            roster = item["roster"]
            lines.append(
                f"| {item['row']} | {mask_name(item['excel_name'])} | {item['excel_birth']} | "
                f"{mask_nik(item['excel_nik'])} | {mask_name(roster.get('nama_anak'))} | "
                f"{roster.get('tgl_lahir')} | {item['ket'] or '-'} |"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Cocok manual")
    lines.append("")
    lines.append("Nama anak dan orang tua sama, tetapi tanggal lahir/ejaan di Excel berbeda dari roster.")
    lines.append("Pengukuran ditempelkan ke anak roster tanpa mengubah tanggal lahir roster.")
    lines.append("")
    if manual_matches:
        lines.append("| Baris | Nama Excel | Tgl lahir Excel | Nama roster | Tgl lahir roster | KET |")
        lines.append("|---:|---|---|---|---|---|")
        for item in sorted(manual_matches, key=lambda x: x["row"]):
            roster = item["roster"]
            lines.append(
                f"| {item['row']} | {mask_name(item['excel_name'])} | {item['excel_birth']} | "
                f"{mask_name(roster.get('nama_anak'))} | {roster.get('tgl_lahir')} | "
                f"{item['ket'] or '-'} |"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    if manual_conflicts:
        lines.append("### Konflik cocok manual")
        lines.append("")
        lines.append("| Baris | Nama Excel | Tgl lahir | NIK roster | Alasan |")
        lines.append("|---:|---|---|---|---|")
        for item in sorted(manual_conflicts, key=lambda x: x["row"]):
            lines.append(
                f"| {item['row']} | {mask_name(item['excel_name'])} | {item['excel_birth']} | "
                f"{mask_nik(item['roster_nik'])} | {item['reason']} |"
            )
        lines.append("")
    lines.append("## Konflik NIK")
    lines.append("")
    lines.append("NIK di Excel mengarah ke anak yang berbeda dari nama+tanggal lahir.")
    lines.append("Untuk baris seperti ini, nama+tanggal lahir dipakai; NIK Excel tidak dipakai.")
    lines.append("")
    if name_birth_conflicts:
        lines.append("| Baris | Nama Excel | Tgl lahir | NIK Excel | NIK mengarah ke | Nama+tgl lahir mengarah ke |")
        lines.append("|---:|---|---|---|---|---|")
        for item in sorted(name_birth_conflicts, key=lambda x: x["row"]):
            nik_roster = item["nik_roster"]
            key_roster = item["key_roster"]
            lines.append(
                f"| {item['row']} | {mask_name(item['excel_name'])} | {item['excel_birth']} | "
                f"{mask_nik(item['excel_nik'])} | {mask_name(nik_roster.get('nama_anak'))} "
                f"({nik_roster.get('tgl_lahir')}) | {mask_name(key_roster.get('nama_anak'))} "
                f"({key_roster.get('tgl_lahir')}) |"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Baris Excel tidak cocok dengan roster")
    lines.append("")
    lines.append("Nama dan NIK disamarkan. Gunakan nomor baris untuk membuka Excel.")
    lines.append("")
    lines.append("| Baris | Nama | Tgl lahir | Umur (bln) | Orang tua | KET | Perlu dicek |")
    lines.append("|---:|---|---|---:|---|---|---|")
    for item in sorted(unmatched, key=lambda x: (x["ket"].strip().lower(), x["birth"], x["row"])):
        birth = item["birth"]
        age_months = (TODAY.year - birth.year) * 12 + (TODAY.month - birth.month) - (1 if TODAY.day < birth.day else 0)
        potential = "Ya" if not item["ket"].strip() and age_months <= 60 else ""
        lines.append(
            f"| {item['row']} | {mask_name(item['name'])} | {birth.isoformat()} | {age_months} | "
            f"{mask_name(item['parent'])} | {item['ket'] or '-'} | {potential} |"
        )
    lines.append("")
    lines.append("## Rekap baris tidak cocok")
    lines.append("")
    lines.append("### Berdasarkan KET")
    lines.append("")
    for ket, count in unmatched_by_ket.most_common():
        lines.append(f"- {ket}: {count}")
    lines.append("")
    lines.append("### Berdasarkan tahun lahir")
    lines.append("")
    for year, count in sorted(unmatched_by_year.items()):
        lines.append(f"- {year}: {count}")
    lines.append("")
    lines.append("## Duplikat Excel yang dilewati")
    lines.append("")
    if skipped_candidates:
        for item in skipped_candidates:
            lines.append(
                f"- Baris {item['skipped_row']} dilewati; dipakai baris {item['chosen_row']} "
                f"(KET: {item['skipped_ket'] or '-'}, pengukuran: {item['skipped_measurements']})."
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Koreksi nilai otomatis")
    lines.append("")
    lines.append("Hanya koreksi yang jelas (satuan/kolom tertukar) yang diterapkan. Nilai yang meragukan tidak diubah.")
    lines.append("")
    if corrections:
        lines.append("| Baris | Nama | Tanggal | Kolom | Sebelum | Sesudah | Alasan |")
        lines.append("|---:|---|---|---|---:|---:|---|")
        for item in sorted(corrections, key=lambda x: (int(x["row"]), str(x["date"]), str(x["field"]))):
            date = item["date"]
            date_text = date.isoformat() if isinstance(date, dt.date) else str(date)
            lines.append(
                f"| {item['row']} | {mask_name(item['name'])} | {date_text} | {item['field']} | "
                f"{fmt_number(item['original'])} | {fmt_number(item['corrected'])} | {item['reason']} |"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Pengukuran sebelum tanggal lahir")
    lines.append("")
    lines.append("Nilai ini adalah berat/panjang lahir yang tercatat pada kolom bulan sebelum tanggal lahir. Tidak diekspor sebagai pengukuran bulanan.")
    lines.append("")
    if before_birth:
        lines.append("| Baris | Nama | Tgl lahir | Tanggal kolom | BB | TB |")
        lines.append("|---:|---|---|---|---:|---:|")
        for item in sorted(before_birth, key=lambda x: (int(x["row"]), str(x["date"]))):
            lines.append(
                f"| {item['row']} | {mask_name(item['child'])} | {item['birth']} | {item['date']} | "
                f"{fmt_number(item['weightKg'])} | {fmt_number(item['heightCm'])} |"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Nilai di luar rentang")
    lines.append("")
    if out_of_range:
        for item in out_of_range:
            lines.append(
                f"- Baris {item['row']} ({mask_name(item['child'])}), {item['date']}: "
                f"{item['field']}={item['value']}"
            )
    else:
        lines.append("_Tidak ada._")
    lines.append("")
    lines.append("## Catatan")
    lines.append("")
    lines.append("- Nama, NIK, dan nama orang tua disamarkan; file Excel tetap sumber data lengkap.")
    lines.append("- Hanya anak yang sudah ada di roster CSV yang diekspor pengukurannya.")
    lines.append("- Baris yang cocok lewat NIK saja perlu dicek ejaan nama/tanggal lahirnya di roster.")
    lines.append("- Cocok manual dipakai hanya saat nama anak dan orang tua sama; tanggal lahir roster dipertahankan.")
    lines.append("- Konflik NIK tidak dipakai untuk memindahkan anak; nama+tanggal lahir yang dipakai.")
    lines.append("- Koreksi otomatis hanya untuk satuan/kolom yang jelas tertukar; nilai meragukan dibiarkan.")
    lines.append("- Desember 2024 belum diekspor.")
    lines.append("- Jika Excel masih terbuka dan ada perubahan belum disimpan, simpan lalu jalankan ulang.")
    REPORT.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"Excel rows          : {len(data_rows)}")
    print(f"Matched Excel rows  : {matched_rows}")
    print(f"Matched children    : {matched_keys}")
    print(f"NIK-only matches    : {len(nik_only_matches)}")
    print(f"Manual matches      : {len(manual_matches)}")
    print(f"NIK conflicts       : {len(name_birth_conflicts)}")
    print(f"Auto corrections    : {len(corrections)}")
    print(f"Measurements written: {len(output_rows)}")
    print(f"Children measured   : {len(children)}")
    print(f"Unmatched rows      : {len(unmatched)}")
    print(f"Invalid birth rows  : {len(invalid_birth)}")
    print(f"Dates               : {', '.join(dates)}")
    print(f"Output              : {OUTPUT}")
    print(f"Report              : {REPORT}")
    if skipped_candidates:
        print("Skipped duplicates  :")
        for item in skipped_candidates:
            print(f"  row {item['skipped_row']} (chosen {item['chosen_row']}, KET {item['skipped_ket'] or '-'})")
    if duplicate_outputs:
        print(f"Duplicate outputs   : {len(duplicate_outputs)}")
    if before_birth:
        print(f"Before birth skipped: {len(before_birth)}")
    if unmatchable:
        print(f"Unmatchable children: {len(unmatchable)}")
    if out_of_range:
        print(f"Out-of-range values : {len(out_of_range)} (see report)")


if __name__ == "__main__":
    main()
