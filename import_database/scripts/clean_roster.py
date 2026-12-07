#!/usr/bin/env python3
"""Clean the legacy roster with explicit, evidence-based corrections.

The roster stays the source of truth. This script only fixes the anomalies that
were confirmed during reconciliation:

- four 15-digit parent NIKs that lost a zero (repaired by inserting the zero at
  the position that keeps the original region and produces a valid NIK),
- one 10-digit child NIK with no recoverable source (cleared; child NIK optional),
- one duplicated parent NIK that belongs to a different household (cleared),
- one parent-name variant that otherwise creates a false warning (standardised),
- two birth dates that are impossible given the measurement dates,
- one placeholder child name and one duplicated child row.

Only the cleaned copy is written unless --apply is passed. All console and
report output masks names, NIKs, phone numbers, and KK numbers.
"""

from __future__ import annotations

import csv
import datetime as dt
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ROSTER = ROOT / "data" / "import-data-byname.csv"
CLEANED = ROOT / "data" / "import-data-byname.cleaned.csv"
REPORT_DIR = ROOT / "reports"


def clean(value: object) -> str:
    return str(value or "").replace("\u00a0", " ").strip()


def digits(value: object) -> str:
    return re.sub(r"\D", "", clean(value))


def norm_name(value: object) -> str:
    return re.sub(r"[^a-z0-9]+", " ", clean(value).lower()).strip()


def mask_name(value: object) -> str:
    text = clean(value)
    return f"{text[0]}***" if text else "-"


def mask_digits(value: object) -> str:
    text = digits(value)
    return f"****{text[-4:]}" if text else "-"


def decode_nik(value: object) -> dict[str, object] | None:
    text = digits(value)
    if len(text) != 16:
        return None
    try:
        day = int(text[6:8])
        month = int(text[8:10])
        short_year = int(text[10:12])
    except ValueError:
        return None
    gender = "P" if day > 40 else "L"
    if day > 40:
        day -= 40
    # The legacy roster contains children born after 2020 and parents born in
    # the 1960s-2000s. Two-digit years 27-99 are treated as 1900s.
    century = 2000 if short_year <= 26 else 1900
    try:
        birth = dt.date(century + short_year, month, day)
    except ValueError:
        return None
    return {
        "birth": birth,
        "gender": gender,
        "region": text[:6],
        "serial": text[12:],
        "raw": text,
    }


def decode_date_part(value: str) -> dt.date | None:
    """Decode the DDMMYY part of a NIK without requiring the serial."""
    text = digits(value)
    if len(text) < 12:
        return None
    try:
        day = int(text[6:8])
        month = int(text[8:10])
        short_year = int(text[10:12])
    except ValueError:
        return None
    if day > 40:
        day -= 40
    century = 2000 if short_year <= 26 else 1900
    try:
        return dt.date(century + short_year, month, day)
    except ValueError:
        return None


def repair_15_digit_nik(value: object) -> tuple[str, str]:
    """Return (repaired_nik, reason).

    A 15-digit NIK usually lost one zero. Insert it where it keeps the original
    6-digit region and produces a valid birth date. If the date part is already
    valid, the zero belongs in the 3-digit serial; otherwise try the date part,
    preferring an insertion after the existing day digits so the day is kept.
    """
    raw = digits(value)
    if len(raw) != 15:
        return raw, "bukan 15 digit"

    if decode_date_part(raw[:12]) is not None:
        candidates = [raw[:12] + "0" + raw[12:]]
    else:
        candidates = []
        # Prefer keeping the first two date digits (the day) unchanged.
        for position in (8, 9, 10, 11, 7, 6):
            candidate = raw[:position] + "0" + raw[position:]
            if decode_nik(candidate) is not None:
                candidates.append(candidate)

    for candidate in candidates:
        decoded = decode_nik(candidate)
        if decoded is not None and 1950 <= decoded["birth"].year <= 2010:
            return candidate, f"nol disisipkan; decode {decoded['birth']} {decoded['gender']}"

    # Last resort: keep the original region and pad the serial. This is still
    # 16 digits, so the importer accepts it, but the report flags the decode.
    fallback = raw[:12] + "0" + raw[12:]
    return fallback, "16 digit dipaksakan; tanggal lahir NIK tidak valid"


# Key = (normalized child name, birth). Keys are stable even if line numbers move.
CHANGES: list[dict[str, object]] = [
    {
        "key": ("a keinara", "2021-03-31"),
        "field": "parent_nik",
        "repair_15": True,
        "reason": "NIK orang tua 15 digit; nol hilang dipulihkan",
    },
    {
        "key": ("aiman yusuf abduh", "2025-06-01"),
        "field": "parent_nik",
        "repair_15": True,
        "reason": "NIK orang tua 15 digit; nol hilang dipulihkan",
    },
    {
        "key": ("dhafi", "2024-05-03"),
        "field": "parent_nik",
        "repair_15": True,
        "reason": "NIK orang tua 15 digit; nol hilang dipulihkan",
    },
    {
        "key": ("qurrata ayyun", "2022-05-29"),
        "field": "parent_nik",
        "repair_15": True,
        "reason": "NIK orang tua 15 digit; nol hilang dipulihkan",
    },
    {
        "key": ("ganesya", "2025-09-09"),
        "field": "child_nik",
        "value": "",
        "reason": "NIK anak hanya 10 digit dan tidak ada sumber pembanding; NIK anak opsional",
    },
    {
        "key": ("rima", "2023-01-04"),
        "field": "parent_nik",
        "value": "",
        "reason": "NIK orang tua sama dengan rumah tangga lain; KK dan nama orang tua berbeda, jadi dipisah",
    },
    {
        "key": ("keysha laura", "2024-08-09"),
        "field": "mom_name",
        "value": "M ANSAR ABBAS HS",
        "reason": "Satu KK dan NIK orang tua dengan baris 47; nama diseragamkan agar tidak memicu peringatan palsu",
    },
    {
        "key": ("nur sulaikah", "2021-03-22"),
        "field": "mom_name",
        "value": "MUH SYAHRIL/HASNI B",
        "reason": "Ejaan nama orang tua berbeda titik saja dari baris 80; alamat sama dan tanpa NIK/KK, jadi diseragamkan",
    },
    {
        "key": ("ahmad abidzar sufianto", "2025-05-01"),
        "field": "tgl_lahir",
        "value": "2025-01-05",
        "reason": "Pengukuran 2025-04-08 berada sebelum tanggal lahir 2025-05-01; tanggal EPPGBM dipakai",
    },
    {
        "key": ("sultan muhammad alfatih", "2025-07-02"),
        "field": "tgl_lahir",
        "value": "2025-02-07",
        "reason": "Pengukuran 2025-07-02 menunjukkan 69 cm/7,6 kg, tidak mungkin usia 0 hari; tanggal EPPGBM dipakai",
    },
    {
        "key": ("by ny nahariah", "2025-07-11"),
        "field": "nama_anak",
        "value": "MUH ABIDZAR ALFARIZKY",
        "reason": "Nama roster hanya placeholder; EPPGBM memberi nama anak dengan NIK orang tua dan tanggal lahir yang sama",
    },
    {
        "key": ("muhammad attharazka", "2025-03-13"),
        "field": "nama_anak",
        "value": "MUHAMMAD ATTHARAZKA RAMADHAN",
        "reason": "Nama lengkap dari EPPGBM; baris 93 adalah duplikat anak yang sama",
    },
]

REMOVE_KEYS: set[tuple[str, str]] = {
    ("muhammad attharazka ramadhan", "2025-01-03"),
}


def read_rows() -> tuple[list[str], list[list[str]]]:
    with ROSTER.open(encoding="utf-8-sig", newline="") as handle:
        rows = list(csv.reader(handle))
    if not rows:
        raise SystemExit("roster kosong")
    return rows[0], rows[1:]


def row_key(row: list[str], header: list[str]) -> tuple[str, str]:
    index = {name.strip(): i for i, name in enumerate(header)}
    name = row[index["nama_anak"]] if len(row) > index["nama_anak"] else ""
    birth = row[index["tgl_lahir"]] if len(row) > index["tgl_lahir"] else ""
    return (norm_name(name), clean(birth))


def main() -> None:
    apply = "--apply" in sys.argv
    header, data = read_rows()
    index = {name.strip(): i for i, name in enumerate(header) if name.strip()}
    required = {"nama_anak", "tgl_lahir", "jenis_kelamin", "child_nik", "mom_name", "parent_nik", "nomor_KK"}
    missing = required - set(index)
    if missing:
        raise SystemExit(f"kolom roster tidak ditemukan: {sorted(missing)}")

    changes_applied: list[dict[str, object]] = []
    keys_seen: Counter[tuple[str, str]] = Counter()
    for position, row in enumerate(data):
        line = position + 2
        key = row_key(row, header)
        keys_seen[key] += 1
        for change in CHANGES:
            if key != change["key"]:
                continue
            field = str(change["field"])
            column = index[field]
            before = clean(row[column]) if column < len(row) else ""
            if change.get("repair_15"):
                after, repair_reason = repair_15_digit_nik(before)
                reason = f"{change['reason']}; {repair_reason}"
            else:
                after = str(change.get("value", ""))
                reason = str(change["reason"])
            if after == before:
                continue
            while len(row) <= column:
                row.append("")
            row[column] = after
            changes_applied.append({
                "line": line,
                "key": key,
                "field": field,
                "before": before,
                "after": after,
                "reason": reason,
            })

    removed: list[dict[str, object]] = []
    kept: list[list[str]] = []
    for position, row in enumerate(data):
        line = position + 2
        key = row_key(row, header)
        if key in REMOVE_KEYS:
            removed.append({
                "line": line,
                "key": key,
                "child_nik": clean(row[index["child_nik"]]),
                "parent_nik": clean(row[index["parent_nik"]]),
            })
            continue
        kept.append(row)

    # Validation summary.
    child_niks: list[str] = []
    parent_niks: list[str] = []
    parent_keys: dict[str, int] = defaultdict(int)
    child_keys: Counter[tuple[str, str]] = Counter()
    for row in kept:
        child_nik = digits(row[index["child_nik"]])
        parent_nik = digits(row[index["parent_nik"]])
        child_niks.append(child_nik)
        parent_niks.append(parent_nik)
        if parent_nik:
            parent_keys[f"nik:{parent_nik}"] += 1
        else:
            parent_keys[f"name:{norm_name(row[index['mom_name']])}"] += 1
        child_keys[row_key(row, header)] += 1

    child_nik_counts = Counter("16" if len(v) == 16 else ("kosong" if not v else f"invalid:{len(v)}") for v in child_niks)
    parent_nik_counts = Counter("16" if len(v) == 16 else ("kosong" if not v else f"invalid:{len(v)}") for v in parent_niks)
    duplicate_parent_niks = {k: v for k, v in Counter(v for v in parent_niks if v).items() if v > 1}
    duplicate_child_niks = {k: v for k, v in Counter(v for v in child_niks if v).items() if v > 1}
    duplicate_child_keys = {k: v for k, v in child_keys.items() if v > 1}

    print("=" * 100)
    print("ROSTER CLEANUP")
    print("=" * 100)
    print(f"rows before: {len(data)}; rows after: {len(kept)}")
    print(f"parents after (by NIK/name): {len(parent_keys)}")
    print(f"child NIK: {dict(child_nik_counts)}")
    print(f"parent NIK: {dict(parent_nik_counts)}")
    print(f"duplicate parent NIK: {len(duplicate_parent_niks)}")
    print(f"duplicate child NIK: {len(duplicate_child_niks)}")
    print(f"duplicate child key: {len(duplicate_child_keys)}")
    print()
    for change in changes_applied:
        before = change["before"]
        after = change["after"]
        if change["field"] in {"parent_nik", "child_nik", "nomor_KK"}:
            before = mask_digits(before)
            after = mask_digits(after)
        elif change["field"] in {"mom_name", "nama_anak"}:
            before = mask_name(before)
            after = mask_name(after)
        print(f"line {change['line']} {change['field']}: {before} -> {after}")
        print(f"  {change['reason']}")
    for item in removed:
        print(f"line {item['line']} removed duplicate: {mask_name(item['key'][0])} {item['key'][1]} "
              f"child_nik={mask_digits(item['child_nik'])} parent_nik={mask_digits(item['parent_nik'])}")

    # Write the cleaned copy.
    CLEANED.parent.mkdir(parents=True, exist_ok=True)
    with CLEANED.open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.writer(handle, lineterminator="\r\n")
        writer.writerow(header)
        writer.writerows(kept)
    print(f"\ncleaned copy: {CLEANED}")

    # Masked report.
    REPORT_DIR.mkdir(parents=True, exist_ok=True)
    report = REPORT_DIR / f"roster-cleanup-{dt.datetime.now():%Y%m%d-%H%M%S}.md"
    lines = [
        "# Pembersihan Roster",
        "",
        f"- **Dibuat:** {dt.datetime.now():%Y-%m-%d %H:%M:%S}",
        f"- **Sumber:** `{ROSTER.name}`",
        f"- **Salinan bersih:** `{CLEANED.name}`",
        f"- **Baris sebelum:** {len(data)}",
        f"- **Baris sesudah:** {len(kept)}",
        f"- **Orang tua sesudah:** {len(parent_keys)}",
        "",
        "## Validasi",
        "",
        "| Pemeriksaan | Hasil |",
        "|---|---|",
        f"| NIK anak 16 digit | {child_nik_counts.get('16', 0)} |",
        f"| NIK anak kosong | {child_nik_counts.get('kosong', 0)} |",
        f"| NIK anak tidak valid | {sum(v for k, v in child_nik_counts.items() if k.startswith('invalid'))} |",
        f"| NIK orang tua 16 digit | {parent_nik_counts.get('16', 0)} |",
        f"| NIK orang tua kosong | {parent_nik_counts.get('kosong', 0)} |",
        f"| NIK orang tua tidak valid | {sum(v for k, v in parent_nik_counts.items() if k.startswith('invalid'))} |",
        f"| NIK orang tua duplikat | {len(duplicate_parent_niks)} |",
        f"| NIK anak duplikat | {len(duplicate_child_niks)} |",
        f"| Nama+tanggal lahir duplikat | {len(duplicate_child_keys)} |",
        "",
        "## Perubahan",
        "",
        "| Baris | Field | Sebelum | Sesudah | Alasan |",
        "|---:|---|---|---|---|",
    ]
    for change in changes_applied:
        before = change["before"]
        after = change["after"]
        if change["field"] in {"parent_nik", "child_nik", "nomor_KK"}:
            before = mask_digits(before)
            after = mask_digits(after)
        elif change["field"] in {"mom_name", "nama_anak"}:
            before = mask_name(before)
            after = mask_name(after)
        lines.append(f"| {change['line']} | {change['field']} | {before} | {after} | {change['reason']} |")
    lines += [
        "",
        "## Baris dihapus",
        "",
        "| Baris | Nama | Tanggal lahir | Alasan |",
        "|---:|---|---|---|",
    ]
    for item in removed:
        lines.append(
            f"| {item['line']} | {mask_name(item['key'][0])} | {item['key'][1]} | "
            "Duplikat anak yang sama; EPPGBM dan tanggal pengukuran mendukung baris pasangan |"
        )
    lines += [
        "",
        "## Catatan",
        "",
        "- Semua nama, NIK, telepon, dan KK di laporan disamarkan.",
        "- NIK 15 digit diperbaiki dengan menyisipkan nol pada posisi yang mempertahankan kode wilayah dan menghasilkan tanggal lahir yang valid.",
        "- NIK anak yang tidak dapat dipulihkan dikosongkan; NIK anak memang opsional.",
        "- Baris 93 dihapus karena merupakan duplikat anak yang sama dengan baris 92 (nama dan ibu sama, jarak lahir 69 hari).",
        "- File asli baru diganti jika script dijalankan dengan `--apply`.",
    ]
    report.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"report: {report}")

    if apply:
        backup = ROSTER.with_name(ROSTER.name + f".bak-{dt.datetime.now():%Y%m%d-%H%M%S}")
        ROSTER.replace(backup)
        CLEANED.replace(ROSTER)
        print(f"applied; backup: {backup}")
        print(f"applied roster: {ROSTER}")


if __name__ == "__main__":
    main()
