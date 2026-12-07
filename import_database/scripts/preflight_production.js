#!/usr/bin/env node
'use strict';

/**
 * Simulasi merge import production tanpa menulis ke database.
 *
 * Script ini membaca snapshot production lewat koneksi read-only, mengisi
 * MemoryStore, lalu menjalankan logika importer yang sama dengan `import.js`.
 * Hasilnya memperkirakan berapa orang tua/anak/pengukuran yang akan dibuat,
 * ditautkan, atau dilewati, plus risiko pencocokan sebelum DDL/import live.
 *
 * Sumber koneksi:
 *   1. --env-file <path>
 *   2. import_database/.env.production
 *   3. .env.local di root repository (khusus SUPABASE_DB_URL)
 *   4. import_database/.env
 *
 * Script tidak memerlukan service role key dan tidak melakukan penulisan.
 * Jangan menaruh password di argumen CLI; gunakan environment variable atau
 * file env yang sudah gitignored.
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const { readCsv } = require('../lib/csv');
const { normalizeFamilyRows, runImport } = require('../lib/importer');
const { createReport } = require('../lib/report');
const { MemoryStore } = require('../lib/store');
const {
  formatDateInWita,
  formatWitaTimestamp,
  maskEmail,
  maskName,
  maskNik,
  normalizeName,
} = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');

function parseArgs(argv) {
  const args = {
    csvPath: null,
    envFile: null,
    fixesPath: null,
    reportDir: path.join(ROOT, 'reports'),
    help: false,
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg === '--env-file') {
      args.envFile = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--csv') {
      args.csvPath = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--fixes') {
      args.fixesPath = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--report-dir') {
      args.reportDir = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  return args;
}

function printHelp() {
  console.log(`Usage: node scripts/preflight_production.js [options]

Options:
  --csv <path>         CSV roster turunan (mis. import-data-byname.production.csv)
  --fixes <path>       JSON koreksi production yang disimulasikan di memori
  --env-file <path>    File env berisi SUPABASE_DB_URL (opsional)
  --report-dir <path>  Folder laporan (default: import_database/reports)

Membaca production lewat SUPABASE_DB_URL dan mensimulasikan import tanpa
menulis data. Service role key tidak diperlukan.`);
}

function loadDatabaseUrl(args) {
  const candidates = args.envFile
    ? [args.envFile]
    : [
      path.join(ROOT, '.env.production'),
      path.resolve(ROOT, '..', '.env.local'),
      path.join(ROOT, '.env'),
    ];

  for (const file of candidates) {
    if (!fs.existsSync(file)) {
      continue;
    }

    dotenv.config({ path: file, quiet: true });
    if (process.env.SUPABASE_DB_URL) {
      return { file, url: process.env.SUPABASE_DB_URL };
    }
  }

  if (process.env.SUPABASE_DB_URL) {
    return { file: null, url: process.env.SUPABASE_DB_URL };
  }

  throw new Error(
    'SUPABASE_DB_URL tidak ditemukan. Set environment variable atau isi '
    + 'import_database/.env.production / .env.local.',
  );
}

function toNumber(value) {
  if (value === null || value === undefined || value === '') {
    return null;
  }

  const number = Number(value);
  return Number.isFinite(number) ? number : null;
}

function isoOrNull(value) {
  if (!value) {
    return null;
  }

  return value instanceof Date ? value.toISOString() : String(value);
}

async function readColumns(client) {
  const result = await client.query(
    `select table_name, column_name
     from information_schema.columns
     where table_schema = 'public'
       and table_name in ('users', 'children', 'measurements')`,
  );

  const columns = new Map();
  for (const row of result.rows) {
    if (!columns.has(row.table_name)) {
      columns.set(row.table_name, new Set());
    }
    columns.get(row.table_name).add(row.column_name);
  }

  return columns;
}

async function readSnapshot(client) {
  const columns = await readColumns(client);
  const childColumns = columns.get('children') ?? new Set();
  const measurementColumns = columns.get('measurements') ?? new Set();

  const users = await client.query(
    `select id_users::text as id_users, email, nik, name, role, status_user
     from public.users
     order by id_users`,
  );

  // Migrasi 202611300004 menambahkan kolom validasi dan menandai semua anak
  // lama sebagai verified dengan catatan 'migrasi'. Saat preflight dijalankan
  // sebelum migrasi, kolom itu belum ada; gunakan kondisi pasca-migrasi.
  const validationSelect = childColumns.has('validation_status')
    ? 'validation_status'
    : "'verified'::text as validation_status";
  const verifiedAtSelect = childColumns.has('verified_at')
    ? 'verified_at'
    : 'created_at as verified_at';
  const verificationNoteSelect = childColumns.has('verification_note')
    ? 'verification_note'
    : "'migrasi'::text as verification_note";
  const armSelect = childColumns.has('armCm')
    ? '"armCm" as "armCm"'
    : 'null::double precision as "armCm"';

  const children = await client.query(
    `select id::text as id,
            users_id::text as users_id,
            name,
            nik,
            to_char(birth, 'YYYY-MM-DD') as birth,
            gender,
            status,
            ${validationSelect},
            ${verifiedAtSelect},
            ${verificationNoteSelect},
            "heightCm" as "heightCm",
            "weightKg" as "weightKg",
            "headCm" as "headCm",
            ${armSelect},
            child_no,
            created_at
     from public.children
     order by id`,
  );

  // Migrasi 202611300005 mengisi measure_date dari measured_at. Saat preflight
  // sebelum migrasi, pakai measured_at agar konflik pengukuran lama terdeteksi.
  const measureDateSelect = measurementColumns.has('measure_date')
    ? `to_char(coalesce(measure_date, measured_at), 'YYYY-MM-DD') as measure_date`
    : `to_char(measured_at, 'YYYY-MM-DD') as measure_date`;

  const measurements = await client.query(
    `select id::text as id,
            children_id::text as children_id,
            ${measureDateSelect}
     from public.measurements
     order by id`,
  );

  const authUsers = await client.query(
    `select id::text as id, lower(email) as email
     from auth.users
     where email is not null
     order by email`,
  );

  const maxChild = await client.query(
    'select coalesce(max(id), 0)::text as max_id from public.children',
  );
  const maxMeasurement = await client.query(
    'select coalesce(max(id), 0)::text as max_id from public.measurements',
  );

  return {
    users: users.rows.map((row) => ({
      ...row,
      nik: row.nik ? String(row.nik) : null,
    })),
    children: children.rows.map((row) => ({
      ...row,
      armCm: toNumber(row.armCm),
      birth: row.birth ? String(row.birth) : null,
      child_no: toNumber(row.child_no),
      created_at: isoOrNull(row.created_at),
      headCm: toNumber(row.headCm),
      heightCm: toNumber(row.heightCm),
      id: toNumber(row.id),
      nik: row.nik ? String(row.nik) : null,
      verification_note: row.verification_note,
      verified_at: isoOrNull(row.verified_at),
      weightKg: toNumber(row.weightKg),
    })),
    measurements: measurements.rows.map((row) => ({
      children_id: toNumber(row.children_id),
      id: toNumber(row.id),
      measure_date: row.measure_date ? String(row.measure_date) : null,
    })),
    authUsers: authUsers.rows,
    maxChildId: Number(maxChild.rows[0]?.max_id ?? 0),
    maxMeasurementId: Number(maxMeasurement.rows[0]?.max_id ?? 0),
  };
}

function seedStore(snapshot) {
  const store = new MemoryStore();
  // Clone rows: importer menambah/mengubah isi array store, dan snapshot harus
  // tetap menjadi kondisi "sebelum import".
  store.users = snapshot.users.map((row) => ({ ...row }));
  store.authUsers = snapshot.authUsers.map((row) => ({ ...row }));
  store.children = snapshot.children.map((row) => ({ ...row }));
  store.measurements = snapshot.measurements.map((row) => ({ ...row }));
  store.nextChildId = snapshot.maxChildId + 1;
  store.nextMeasurementId = snapshot.maxMeasurementId + 1;
  return store;
}

function applyFixes(snapshot, fixes) {
  for (const childFix of fixes.children ?? []) {
    const child = snapshot.children.find((row) => row.id === childFix.id);
    if (!child) {
      continue;
    }

    for (const change of childFix.fixes ?? []) {
      child[change.field] = change.to;
    }
  }

  for (const userFix of fixes.users ?? []) {
    const user = snapshot.users.find((row) => row.id_users === userFix.id_users);
    if (user) {
      user.nik = userFix.to;
    }
  }
}

function fieldChanges(before, after) {
  const fields = [
    'armCm',
    'child_no',
    'headCm',
    'heightCm',
    'nik',
    'validation_status',
    'verification_note',
    'weightKg',
  ];

  const changes = [];
  for (const field of fields) {
    const oldValue = before[field] ?? null;
    const newValue = after[field] ?? null;
    if (oldValue !== newValue) {
      changes.push({ field, from: oldValue, to: newValue });
    }
  }

  return changes;
}

function statusCounts(children) {
  const counts = new Map();
  for (const child of children) {
    const status = child.status ?? '-';
    counts.set(status, (counts.get(status) ?? 0) + 1);
  }

  return Object.fromEntries([...counts.entries()].sort());
}

function nikIssueCounts(rows) {
  const counts = { kosong: 0, valid16: 0, lainnya: 0 };
  for (const row of rows) {
    const nik = row.nik ? String(row.nik) : '';
    if (!nik) {
      counts.kosong += 1;
    } else if (/^\d{16}$/.test(nik)) {
      counts.valid16 += 1;
    } else {
      counts.lainnya += 1;
    }
  }

  return counts;
}

function analyze(snapshot, store, report, groups) {
  const seedUserIds = new Set(snapshot.users.map((user) => user.id_users));
  const seedChildIds = new Set(snapshot.children.map((child) => String(child.id)));
  const seedMeasurementKeys = new Set(
    snapshot.measurements.map((row) => `${row.children_id}|${row.measure_date}`),
  );

  const newUsers = store.users.filter((user) => !seedUserIds.has(user.id_users));
  const newChildren = store.children.filter((child) => !seedChildIds.has(String(child.id)));
  const newMeasurements = store.measurements.filter(
    (row) => !seedMeasurementKeys.has(`${row.children_id}|${row.measure_date}`),
  );

  const updatedChildren = [];
  for (const before of snapshot.children) {
    const after = store.children.find((child) => child.id === before.id);
    if (!after) {
      continue;
    }

    const changes = fieldChanges(before, after);
    if (changes.length > 0) {
      updatedChildren.push({ before, after, changes });
    }
  }

  const parents = [];
  for (const group of groups) {
    const parent = group.parent;
    const beforeByNik = parent.nik
      ? snapshot.users.find((user) => user.nik === parent.nik)
      : null;
    const beforeByEmail = snapshot.users.find((user) => user.email === parent.email);
    const before = beforeByNik ?? beforeByEmail;
    const authUser = snapshot.authUsers.find(
      (user) => user.email === parent.email.toLowerCase(),
    );

    let after = null;
    if (before) {
      after = store.users.find((user) => user.id_users === before.id_users) ?? null;
    }

    if (!after) {
      after = store.users.find((user) => user.email === parent.email)
        ?? (parent.nik ? store.users.find((user) => user.nik === parent.nik) : null);
    }

    let outcome = 'created';
    if (before) {
      outcome = 'skipped';
    } else if (authUser) {
      outcome = 'linked';
    }

    const flags = [];
    if (beforeByEmail && parent.nik && beforeByEmail.nik !== parent.nik) {
      flags.push({
        type: 'parent-nik-mismatch',
        detail: `profil cocok lewat email; NIK production ${maskNik(beforeByEmail.nik)} != CSV ${maskNik(parent.nik)}`,
      });
    }

    if (before && normalizeName(before.name) !== normalizeName(parent.name)) {
      flags.push({
        type: 'parent-name-mismatch',
        detail: `nama production ${maskName(before.name)} != CSV ${maskName(parent.name)}`,
      });
    }

    if (!before) {
      const lookalike = snapshot.users.find(
        (user) => normalizeName(user.name) === normalizeName(parent.name),
      );
      if (lookalike) {
        flags.push({
          type: 'parent-lookalike',
          detail: `akan dibuat baru, tetapi profil ${maskName(lookalike.name)} ${maskEmail(lookalike.email)} sudah ada dengan NIK ${maskNik(lookalike.nik)}`,
        });
      }

      if (authUser) {
        flags.push({
          type: 'parent-auth-without-profile',
          detail: `auth user ${maskEmail(authUser.email)} sudah ada tanpa profil; akan ditautkan`,
        });
      }
    }

    const childOutcomes = [];
    for (const childRow of group.rows) {
      if (childRow.action !== 'import') {
        childOutcomes.push({ action: childRow.action, child: childRow.child });
        continue;
      }

      const child = childRow.child;
      const beforeByChildNik = child.nik
        ? snapshot.children.find((row) => row.nik === child.nik)
        : null;
      const beforeByIdentity = after
        ? snapshot.children.find(
          (row) => row.users_id === after.id_users
            && row.birth === child.birth
            && normalizeName(row.name) === normalizeName(child.name),
        )
        : null;
      const beforeChild = beforeByChildNik ?? beforeByIdentity;

      let childOutcome = 'created';
      if (beforeByChildNik && after && beforeByChildNik.users_id !== after.id_users) {
        childOutcome = 'review-nik-owned';
      } else if (beforeChild) {
        const changes = fieldChanges(
          beforeChild,
          store.children.find((row) => row.id === beforeChild.id) ?? beforeChild,
        );
        childOutcome = changes.length > 0 ? 'updated' : 'skipped';
      }

      const childFlags = [];
      if (beforeByIdentity && !beforeByIdentity.nik) {
        childFlags.push({
          type: 'child-matched-without-nik',
          detail: `cocok lewat orang tua+nama+tanggal lahir: ${maskName(child.name)} ${child.birth}`,
        });
      }

      if (beforeChild && !beforeChild.nik && child.nik) {
        childFlags.push({
          type: 'child-nik-backfill',
          detail: `NIK ${maskNik(child.nik)} akan diisi ke anak ${maskName(child.name)}`,
        });
      }

      if (beforeChild && beforeChild.nik && child.nik && beforeChild.nik !== child.nik) {
        childFlags.push({
          type: 'child-nik-conflict',
          detail: `NIK production ${maskNik(beforeChild.nik)} != CSV ${maskNik(child.nik)} untuk ${maskName(child.name)}`,
        });
      }

      if (childOutcome === 'review-nik-owned') {
        childFlags.push({
          type: 'child-nik-owned-by-other-parent',
          detail: `NIK ${maskNik(child.nik)} sudah dipakai anak lain (${maskName(beforeByChildNik.name)}); baris akan review`,
        });
      }

      if (!beforeChild) {
        const lookalike = snapshot.children.find(
          (row) => row.birth === child.birth
            && normalizeName(row.name) === normalizeName(child.name),
        );
        if (lookalike) {
          childFlags.push({
            type: 'child-lookalike',
            detail: `akan dibuat baru, tetapi ${maskName(lookalike.name)} ${child.birth} sudah ada di keluarga lain`,
          });
        }
      }

      childOutcomes.push({
        action: childOutcome,
        child,
        flags: childFlags,
      });
    }

    parents.push({
      after,
      authUser,
      before,
      childOutcomes,
      flags,
      group,
      outcome,
    });
  }

  const parentSummary = { created: 0, linked: 0, skipped: 0 };
  for (const parent of parents) {
    parentSummary[parent.outcome] += 1;
  }

  const childSummary = {
    created: 0,
    updated: 0,
    skipped: 0,
    review: 0,
    'skip-duplicate': 0,
  };
  for (const parent of parents) {
    for (const child of parent.childOutcomes) {
      if (child.action === 'review-nik-owned') {
        childSummary.review += 1;
      } else {
        childSummary[child.action] = (childSummary[child.action] ?? 0) + 1;
      }
    }
  }

  const allParentFlags = parents.flatMap((parent) => parent.flags.map((flag) => ({
    ...flag,
    parent: parent.group.parent,
  })));
  const allChildFlags = parents.flatMap((parent) => parent.childOutcomes.flatMap(
    (child) => (child.flags ?? []).map((flag) => ({
      ...flag,
      child: child.child,
      parent: parent.group.parent,
    })),
  ));

  const badParentNiks = snapshot.users.filter(
    (user) => user.nik && !/^\d{16}$/.test(String(user.nik)),
  );
  const badChildNiks = snapshot.children.filter(
    (child) => child.nik && !/^\d{16}$/.test(String(child.nik)),
  );

  const missingProfiles = snapshot.authUsers.filter(
    (authUser) => !snapshot.users.some(
      (user) => user.email && user.email.toLowerCase() === authUser.email.toLowerCase(),
    ),
  );

  return {
    allChildFlags,
    allParentFlags,
    badChildNiks,
    badParentNiks,
    childSummary,
    missingProfiles,
    newChildren,
    newMeasurements,
    newUsers,
    parentSummary,
    parents,
    updatedChildren,
  };
}

function renderFlagList(flags, render) {
  if (flags.length === 0) {
    return '_Tidak ada._';
  }

  return flags.map(render).join('\n');
}

function parentOutcomeCount(parents, outcome) {
  return parents.filter((parent) => parent.outcome === outcome).length;
}

function buildMarkdown(result) {
  const {
    analysis,
    finishedAt,
    snapshot,
    startedAt,
    store,
  } = result;
  const { report } = result.run;

  const lines = [];
  lines.push('# Preflight Merge Production');
  lines.push('');
  lines.push('- **Status:** SIMULASI (tidak menulis ke database)');
  lines.push(`- **Target:** production`);
  lines.push(`- **CSV:** ${result.csvPath ?? '(default)'}`);
  lines.push(`- **Koreksi disimulasikan:** ${result.fixesPath ?? 'tidak ada'}`);
  lines.push(`- **Mulai:** ${startedAt}`);
  lines.push(`- **Selesai:** ${finishedAt}`);
  lines.push(`- **Sumber skema:** snapshot langsung dari koneksi Postgres`);
  lines.push('');

  lines.push('## Snapshot production');
  lines.push('');
  lines.push('| Item | Jumlah |');
  lines.push('|---|---:|');
  lines.push(`| users | ${snapshot.users.length} |`);
  lines.push(`| children | ${snapshot.children.length} |`);
  lines.push(`| measurements | ${snapshot.measurements.length} |`);
  lines.push(`| auth users | ${snapshot.authUsers.length} |`);
  lines.push(`| auth tanpa profil | ${analysis.missingProfiles.length} |`);
  lines.push('');

  lines.push('## Prediksi import');
  lines.push('');
  lines.push('| Tahap | Dibuat | Ditautkan | Dilewati | Diperbarui | Review |');
  lines.push('|---|---:|---:|---:|---:|---:|');
  lines.push(`| Orang tua | ${analysis.parentSummary.created} | ${analysis.parentSummary.linked} | ${analysis.parentSummary.skipped} | - | - |`);
  lines.push(`| Anak | ${analysis.childSummary.created} | - | ${analysis.childSummary.skipped} | ${analysis.childSummary.updated} | ${analysis.childSummary.review} |`);
  lines.push(`| Pengukuran (importer) | ${report.counts.measurements.created} | - | ${report.counts.measurements.skippedExisting} | - | ${report.counts.measurements.review} |`);
  lines.push('');

  lines.push('### Kecocokan dengan laporan importer');
  lines.push('');
  lines.push(`- Orang tua: importer dibuat ${report.counts.parents.created}, ditautkan ${report.counts.parents.linked}, dilewati ${report.counts.parents.skipped}, gagal ${report.counts.parents.failed}.`);
  lines.push(`- Anak: importer dibuat ${report.counts.children.created}, diperbarui ${report.counts.children.updated}, dilewati ${report.counts.children.skipped}, review ${report.counts.children.review}, gagal ${report.counts.children.failed}.`);
  lines.push(`- Pengukuran: importer dibuat ${report.counts.measurements.created}, sudah ada ${report.counts.measurements.skippedExisting}, duplikat ${report.counts.measurements.skippedDuplicate}, review ${report.counts.measurements.review}, gagal ${report.counts.measurements.failed}.`);
  lines.push('');

  const parentMismatch = analysis.parentSummary.created !== report.counts.parents.created
    || analysis.parentSummary.linked !== report.counts.parents.linked
    || analysis.parentSummary.skipped !== report.counts.parents.skipped;
  const childMismatch = analysis.childSummary.created !== report.counts.children.created
    || analysis.childSummary.updated !== report.counts.children.updated
    || analysis.childSummary.skipped !== report.counts.children.skipped
    || analysis.childSummary.review !== report.counts.children.review;
  if (parentMismatch || childMismatch) {
    lines.push('> **Perhatian:** hitungan analisis lokal berbeda dari laporan importer. Periksa detail sebelum live.');
    lines.push('');
  }

  lines.push('## Dampak ke data production');
  lines.push('');
  lines.push('| Item | Sebelum | Sesudah simulasi |');
  lines.push('|---|---:|---:|');
  lines.push(`| users | ${snapshot.users.length} | ${store.users.length} |`);
  lines.push(`| children | ${snapshot.children.length} | ${store.children.length} |`);
  lines.push(`| measurements | ${snapshot.measurements.length} | ${store.measurements.length} |`);
  lines.push('');
  lines.push(`- Profil orang tua baru: ${analysis.newUsers.length}.`);
  lines.push(`- Anak baru: ${analysis.newChildren.length}.`);
  lines.push(`- Anak production yang berubah: ${analysis.updatedChildren.length}.`);
  lines.push(`- Pengukuran baru: ${analysis.newMeasurements.length}.`);
  lines.push(`- Status anak production: ${JSON.stringify(statusCounts(snapshot.children))}.`);
  lines.push(`- NIK orang tua production: ${JSON.stringify(nikIssueCounts(snapshot.users))}.`);
  lines.push(`- NIK anak production: ${JSON.stringify(nikIssueCounts(snapshot.children))}.`);
  lines.push('');

  lines.push('## Risiko pencocokan orang tua');
  lines.push('');
  lines.push('### Profil akan dibuat baru padahal nama sama dengan profil lama');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allParentFlags.filter((flag) => flag.type === 'parent-lookalike'),
    (flag) => `- ${maskName(flag.parent.name)}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### Cocok lewat email tetapi NIK berbeda');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allParentFlags.filter((flag) => flag.type === 'parent-nik-mismatch'),
    (flag) => `- ${maskName(flag.parent.name)}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### Nama production berbeda dari CSV');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allParentFlags.filter((flag) => flag.type === 'parent-name-mismatch'),
    (flag) => `- ${maskName(flag.parent.name)}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### Auth user tanpa profil yang akan ditautkan');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allParentFlags.filter((flag) => flag.type === 'parent-auth-without-profile'),
    (flag) => `- ${maskName(flag.parent.name)}: ${flag.detail}`,
  ));
  lines.push('');

  lines.push('## Risiko pencocokan anak');
  lines.push('');
  lines.push('### Cocok tanpa NIK (lewat orang tua+nama+tanggal lahir)');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allChildFlags.filter((flag) => flag.type === 'child-matched-without-nik'),
    (flag) => `- ${maskName(flag.child.name)} ${flag.child.birth}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### NIK anak akan diisi ke data lama');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allChildFlags.filter((flag) => flag.type === 'child-nik-backfill'),
    (flag) => `- ${maskName(flag.child.name)} ${flag.child.birth}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### NIK anak berbeda / dipakai keluarga lain');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allChildFlags.filter(
      (flag) => flag.type === 'child-nik-conflict'
        || flag.type === 'child-nik-owned-by-other-parent',
    ),
    (flag) => `- ${maskName(flag.child.name)} ${flag.child.birth}: ${flag.detail}`,
  ));
  lines.push('');
  lines.push('### Anak baru yang mirip anak lama di keluarga lain');
  lines.push('');
  lines.push(renderFlagList(
    analysis.allChildFlags.filter((flag) => flag.type === 'child-lookalike'),
    (flag) => `- ${maskName(flag.child.name)} ${flag.child.birth}: ${flag.detail}`,
  ));
  lines.push('');

  lines.push('## Data production yang tidak diperbaiki oleh import');
  lines.push('');
  lines.push(`- NIK orang tua tidak valid: ${analysis.badParentNiks.length}.`);
  lines.push(`- NIK anak tidak valid: ${analysis.badChildNiks.length}.`);
  lines.push('- Import hanya mengisi NIK yang kosong; NIK lama yang salah tidak ditimpa.');
  lines.push('');
  if (analysis.badParentNiks.length > 0) {
    lines.push('### NIK orang tua tidak valid');
    lines.push('');
    for (const user of analysis.badParentNiks) {
      lines.push(`- ${maskName(user.name)} ${maskEmail(user.email)}: ${maskNik(user.nik)} (${String(user.nik).length} digit)`);
    }
    lines.push('');
  }
  if (analysis.badChildNiks.length > 0) {
    lines.push('### NIK anak tidak valid');
    lines.push('');
    for (const child of analysis.badChildNiks) {
      lines.push(`- ${maskName(child.name)} ${child.birth}: ${maskNik(child.nik)} (${String(child.nik).length} digit)`);
    }
    lines.push('');
  }

  lines.push('## Review importer');
  lines.push('');
  for (const [section, entries] of Object.entries(report.review)) {
    if (entries.length === 0) {
      continue;
    }

    lines.push(`### ${section} (${entries.length})`);
    lines.push('');
    for (const entry of entries.slice(0, 20)) {
      lines.push(`- Baris ${entry.row ?? '-'}${entry.ref ? ` (${entry.ref})` : ''}: ${entry.message}`);
    }
    if (entries.length > 20) {
      lines.push(`- ... ${entries.length - 20} item lainnya`);
    }
    lines.push('');
  }

  lines.push('## Error dan catatan');
  lines.push('');
  if (report.fatal) {
    lines.push(`- **Fatal:** ${report.fatal.message}`);
  }
  for (const error of report.errors) {
    lines.push(`- Error baris ${error.row ?? '-'} (${error.stage}): ${error.message}`);
  }
  if (!report.fatal && report.errors.length === 0) {
    lines.push('- Tidak ada error.');
  }
  lines.push('');

  return `${lines.join('\n')}\n`;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    printHelp();
    return;
  }

  const startedAt = new Date();
  const source = loadDatabaseUrl(args);

  const client = new Client({
    application_name: 'smartgrowth-preflight-production',
    connectionString: source.url,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();
  let snapshot;
  try {
    snapshot = await readSnapshot(client);
  } finally {
    await client.end();
  }

  console.log(`Snapshot production: ${snapshot.users.length} users, ${snapshot.children.length} children, ${snapshot.measurements.length} measurements, ${snapshot.authUsers.length} auth users.`);

  let fixesApplied = 0;
  if (args.fixesPath) {
    const fixes = JSON.parse(fs.readFileSync(args.fixesPath, 'utf8'));
    applyFixes(snapshot, fixes);
    fixesApplied = (fixes.children?.length ?? 0) + (fixes.users?.length ?? 0);
    console.log(`Koreksi disimulasikan: ${fixesApplied} operasi dari ${args.fixesPath}`);
  }

  const store = seedStore(snapshot);
  const logs = [];
  const logger = {
    error: (...parts) => logs.push(parts.join(' ')),
    log: (...parts) => logs.push(parts.join(' ')),
  };

  const run = await runImport({
    cwd: ROOT,
    csvPath: args.csvPath ?? undefined,
    dryRun: false,
    env: {
      ...process.env,
      CONFIRM_PRODUCTION_IMPORT: 'YES',
      IMPORT_TARGET: 'production',
    },
    logger,
    store,
    target: 'production',
    writeReport: false,
  });

  if (!run.report) {
    throw new Error(`Importer gagal sebelum membuat laporan: ${logs.join(' | ')}`);
  }

  const config = run.config;
  const familyRows = await readCsv(config.familyFile);
  const scratchReport = createReport({
    familyFile: config.familyFile,
    measurementsFile: null,
    mode: 'dry-run',
    startedAt: new Date(),
    target: 'preflight',
  });
  const groups = normalizeFamilyRows(
    familyRows,
    scratchReport,
    formatDateInWita(new Date()),
  );

  const analysis = analyze(snapshot, store, run.report, groups);
  const finishedAt = new Date().toISOString();
  const stamp = formatWitaTimestamp(startedAt);

  await fs.promises.mkdir(args.reportDir, { recursive: true });
  const baseName = `preflight-production-${stamp}`;
  const markdownPath = path.join(args.reportDir, `${baseName}.md`);
  const jsonPath = path.join(args.reportDir, `${baseName}.json`);

  const payload = {
    analysis: {
      ...analysis,
      parents: analysis.parents.map((parent) => ({
        childOutcomes: parent.childOutcomes.map((child) => ({
          action: child.action,
          child: child.child ? {
            birth: child.child.birth,
            name: maskName(child.child.name),
            nik: maskNik(child.child.nik),
          } : null,
          flags: child.flags ?? [],
        })),
        flags: parent.flags,
        outcome: parent.outcome,
        parent: {
          email: maskEmail(parent.group.parent.email),
          name: maskName(parent.group.parent.name),
          nik: maskNik(parent.group.parent.nik),
        },
      })),
    },
    csvPath: args.csvPath,
    finishedAt,
    fixesApplied,
    fixesPath: args.fixesPath,
    run: {
      counts: run.report.counts,
      errors: run.report.errors,
      fatal: run.report.fatal,
      review: run.report.review,
      status: run.report.status,
      totals: run.report.totals,
    },
    snapshot: {
      authUsers: snapshot.authUsers.length,
      children: snapshot.children.length,
      measurements: snapshot.measurements.length,
      users: snapshot.users.length,
    },
    startedAt: startedAt.toISOString(),
  };

  fs.writeFileSync(markdownPath, buildMarkdown({
    analysis,
    csvPath: args.csvPath,
    finishedAt,
    fixesPath: args.fixesPath,
    run,
    snapshot,
    startedAt: startedAt.toISOString(),
    store,
  }), 'utf8');
  fs.writeFileSync(jsonPath, `${JSON.stringify(payload, null, 2)}\n`, 'utf8');

  console.log('');
  console.log('Prediksi merge:');
  console.log(`  Orang tua : dibuat ${analysis.parentSummary.created}, ditautkan ${analysis.parentSummary.linked}, dilewati ${analysis.parentSummary.skipped}`);
  console.log(`  Anak      : dibuat ${analysis.childSummary.created}, diperbarui ${analysis.childSummary.updated}, dilewati ${analysis.childSummary.skipped}, review ${analysis.childSummary.review}`);
  console.log(`  Pengukuran: dibuat ${run.report.counts.measurements.created}, sudah ada ${run.report.counts.measurements.skippedExisting}, review ${run.report.counts.measurements.review}`);
  console.log('');
  console.log(`Risiko orang tua: ${analysis.allParentFlags.length} temuan`);
  console.log(`Risiko anak     : ${analysis.allChildFlags.length} temuan`);
  console.log(`NIK production  : ${analysis.badParentNiks.length} orang tua, ${analysis.badChildNiks.length} anak tidak valid (tidak diperbaiki import)`);
  console.log(`Laporan         : ${markdownPath}`);
  console.log(`JSON            : ${jsonPath}`);

  if (run.report.fatal || run.report.errors.length > 0) {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
