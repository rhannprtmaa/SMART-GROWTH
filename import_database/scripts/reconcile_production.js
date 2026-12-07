#!/usr/bin/env node
'use strict';

/**
 * Rekonsiliasi identitas production sebelum import.
 *
 * Script ini:
 *   1. Membaca roster CSV dan snapshot production (read-only).
 *   2. Memilih profil orang tua production untuk setiap grup CSV memakai
 *      bukti berlapis: NIK, email, lalu NIK/nama+tanggal lahir anak.
 *   3. Mencocokkan setiap anak ke data production dan menandai koreksi yang
 *      diperlukan (nama, tanggal lahir, NIK).
 *   4. Menulis CSV turunan dengan override `parent_email`, rencana koreksi
 *      SQL/JSON, dan laporan.
 *
 * Tidak ada penulisan ke database. File output berada di data/ dan reports/
 * yang sudah gitignored.
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const { readCsv } = require('../lib/csv');
const { normalizeFamilyRows } = require('../lib/importer');
const { createReport } = require('../lib/report');
const {
  formatDateInWita,
  formatWitaTimestamp,
  maskEmail,
  maskName,
  maskNik,
  normalizeName,
} = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');
const DEFAULT_CSV = path.join(ROOT, 'data', 'import-data-byname.csv');
const DEFAULT_OUTPUT = path.join(ROOT, 'data', 'import-data-byname.production.csv');

// Pemisahan yang sudah diputuskan saat pembersihan roster. Anak RIMA tetap
// berada di keluarga Rinaldi/Irmawati, bukan digabung ke profil Lutfia/AQILA.
// Pencocokan berbasis anak akan mengarahkan RIMA ke Lutfia karena data
// production masih lama; aturan ini mencegah penggabungan itu.
const FORCED_SPLITS = [
  {
    reason: 'RIMA dipisahkan dari AQILA sesuai keputusan pembersihan roster',
    test: (group) => !group.parent.nik
      && normalizeName(group.parent.name).includes('rinaldi')
      && group.rows.some(
        (row) => row.child?.name && normalizeName(row.child.name) === 'rima',
      ),
  },
];

function parseArgs(argv) {
  const args = {
    csv: DEFAULT_CSV,
    output: DEFAULT_OUTPUT,
    reportDir: path.join(ROOT, 'reports'),
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--csv') {
      args.csv = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--output') {
      args.output = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--report-dir') {
      args.reportDir = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  return args;
}

function loadDatabaseUrl() {
  for (const file of [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
    path.join(ROOT, '.env'),
  ]) {
    dotenv.config({ path: file, quiet: true });
    if (process.env.SUPABASE_DB_URL) {
      return process.env.SUPABASE_DB_URL;
    }
  }

  throw new Error('SUPABASE_DB_URL tidak ditemukan');
}

async function readProduction(client) {
  const users = await client.query(
    `select id_users::text as id_users, email, nik, name, role, status_user
     from public.users
     order by id_users`,
  );
  const children = await client.query(
    `select id::text as id, users_id::text as users_id, name, nik,
            to_char(birth, 'YYYY-MM-DD') as birth, gender, status
     from public.children
     order by id`,
  );

  return {
    users: users.rows.map((row) => ({
      ...row,
      email: row.email ? String(row.email) : null,
      nik: row.nik ? String(row.nik) : null,
    })),
    children: children.rows.map((row) => ({
      ...row,
      birth: row.birth ? String(row.birth) : null,
      id: Number(row.id),
      nik: row.nik ? String(row.nik) : null,
    })),
  };
}

function buildIndexes(production) {
  const usersByNik = new Map();
  const usersByEmail = new Map();
  const childrenByNik = new Map();
  const childrenByIdentity = new Map();
  const childrenByParent = new Map();

  for (const user of production.users) {
    if (user.nik) {
      usersByNik.set(user.nik, user);
    }
    if (user.email) {
      usersByEmail.set(user.email.toLowerCase(), user);
    }
  }

  for (const child of production.children) {
    if (child.nik) {
      childrenByNik.set(child.nik, child);
    }

    const identity = `${normalizeName(child.name)}|${child.birth}`;
    if (!childrenByIdentity.has(identity)) {
      childrenByIdentity.set(identity, []);
    }
    childrenByIdentity.get(identity).push(child);

    if (!childrenByParent.has(child.users_id)) {
      childrenByParent.set(child.users_id, []);
    }
    childrenByParent.get(child.users_id).push(child);
  }

  return {
    childrenByIdentity,
    childrenByNik,
    childrenByParent,
    usersByEmail,
    usersByNik,
  };
}

function addScore(scores, user, points, reason) {
  if (!scores.has(user.id_users)) {
    scores.set(user.id_users, {
      reasons: new Set(),
      score: 0,
      user,
    });
  }

  const entry = scores.get(user.id_users);
  entry.score += points;
  entry.reasons.add(reason);
}

function chooseParent(group, indexes, production) {
  const parent = group.parent;
  const scores = new Map();
  const childEvidence = [];

  if (parent.nik) {
    const user = indexes.usersByNik.get(parent.nik);
    if (user) {
      addScore(scores, user, 6, 'nik');
    }
  }

  if (parent.email) {
    const user = indexes.usersByEmail.get(parent.email.toLowerCase());
    if (user) {
      addScore(scores, user, 4, 'email');
    }
  }

  for (const childRow of group.rows) {
    if (childRow.action !== 'import') {
      continue;
    }

    const child = childRow.child;
    const nikMatch = child.nik ? indexes.childrenByNik.get(child.nik) ?? null : null;
    const identityMatches = child.birth
      ? indexes.childrenByIdentity.get(`${normalizeName(child.name)}|${child.birth}`) ?? []
      : [];

    if (nikMatch && identityMatches.some((match) => match.id === nikMatch.id)) {
      const user = production.users.find((row) => row.id_users === nikMatch.users_id);
      if (user) {
        addScore(scores, user, 10, 'child-nik-identity');
        childEvidence.push({
          child,
          match: nikMatch,
          rowNumber: childRow.rowNumber,
          type: 'nik-identity',
        });
      }
    } else if (nikMatch) {
      const user = production.users.find((row) => row.id_users === nikMatch.users_id);
      if (user) {
        addScore(scores, user, 1, 'child-nik-conflict');
      }
      childEvidence.push({
        child,
        match: nikMatch,
        rowNumber: childRow.rowNumber,
        type: 'nik-conflict',
      });
    }

    if (identityMatches.length === 1) {
      const match = identityMatches[0];
      const user = production.users.find((row) => row.id_users === match.users_id);
      if (user) {
        addScore(scores, user, 8, 'child-identity');
      }
      childEvidence.push({
        child,
        match,
        rowNumber: childRow.rowNumber,
        type: 'identity',
      });
    } else if (identityMatches.length > 1) {
      for (const match of identityMatches) {
        const user = production.users.find((row) => row.id_users === match.users_id);
        if (user) {
          addScore(scores, user, 3, 'child-identity-ambiguous');
        }
      }
      childEvidence.push({
        child,
        matches: identityMatches,
        rowNumber: childRow.rowNumber,
        type: 'identity-ambiguous',
      });
    }
  }

  const ranked = [...scores.values()].sort((a, b) => b.score - a.score);
  if (ranked.length === 0) {
    return { action: 'create', childEvidence, ranked };
  }

  if (ranked.length > 1 && ranked[0].score === ranked[1].score) {
    return {
      action: 'manual',
      childEvidence,
      ranked,
      reason: 'skor kandidat orang tua sama',
    };
  }

  return {
    action: 'link',
    childEvidence,
    chosen: ranked[0].user,
    ranked,
    reasons: [...ranked[0].reasons].sort(),
  };
}

function sqlLiteral(value) {
  if (value === null || value === undefined) {
    return 'null';
  }

  return `'${String(value).replace(/'/g, "''")}'`;
}

function csvEscape(value) {
  const text = value === null || value === undefined ? '' : String(value);
  if (/[",\r\n]/.test(text)) {
    return `"${text.replace(/"/g, '""')}"`;
  }
  return text;
}

function writeCsv(filePath, rows) {
  const headers = [];
  for (const row of rows) {
    for (const key of Object.keys(row)) {
      if (!headers.includes(key)) {
        headers.push(key);
      }
    }
  }

  if (!headers.includes('parent_email')) {
    headers.push('parent_email');
  }

  const lines = [headers.map(csvEscape).join(',')];
  for (const row of rows) {
    lines.push(headers.map((header) => csvEscape(row[header])).join(','));
  }

  fs.writeFileSync(filePath, `${lines.join('\n')}\n`, 'utf8');
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    console.log('Usage: node scripts/reconcile_production.js [--csv path] [--output path] [--report-dir path]');
    return;
  }

  const client = new Client({
    application_name: 'smartgrowth-reconcile-production',
    connectionString: loadDatabaseUrl(),
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();
  let production;
  try {
    production = await readProduction(client);
  } finally {
    await client.end();
  }

  const rawRows = await readCsv(args.csv);
  const scratch = createReport({
    familyFile: args.csv,
    measurementsFile: null,
    mode: 'dry-run',
    startedAt: new Date(),
    target: 'reconcile',
  });
  const groups = normalizeFamilyRows(rawRows, scratch, formatDateInWita(new Date()));
  const indexes = buildIndexes(production);

  const mappings = [];
  const parentNikRepairs = [];
  const childFixes = [];
  const childMoves = [];
  const manualParents = [];
  const newParents = [];

  for (const group of groups) {
    let decision = chooseParent(group, indexes, production);
    const forcedSplit = FORCED_SPLITS.find((split) => split.test(group));
    if (forcedSplit) {
      decision = {
        action: 'create',
        childEvidence: decision.childEvidence,
        forcedSplit: forcedSplit.reason,
        ranked: decision.ranked,
      };
    }

    const parent = group.parent;
    const chosen = decision.chosen ?? null;

    if (decision.action === 'manual') {
      manualParents.push({ decision, group });
    } else if (decision.action === 'create') {
      newParents.push(group);
    }

    if (chosen && parent.nik && /^\d{16}$/.test(parent.nik) && chosen.nik !== parent.nik) {
      const conflict = production.users.find(
        (user) => user.nik === parent.nik && user.id_users !== chosen.id_users,
      );
      if (conflict) {
        manualParents.push({
          decision: {
            ...decision,
            reason: `NIK ${maskNik(parent.nik)} sudah dipakai profil lain`,
          },
          group,
        });
      } else if (!chosen.nik) {
        parentNikRepairs.push({
          action: 'backfill',
          apply: false,
          from: chosen.nik,
          rowNumber: group.rows[0]?.rowNumber ?? null,
          to: parent.nik,
          user: chosen,
        });
      } else if (!/^\d{16}$/.test(chosen.nik)) {
        parentNikRepairs.push({
          action: 'repair',
          apply: true,
          from: chosen.nik,
          rowNumber: group.rows[0]?.rowNumber ?? null,
          to: parent.nik,
          user: chosen,
        });
      } else {
        manualParents.push({
          decision: {
            ...decision,
            reason: `NIK production ${maskNik(chosen.nik)} berbeda dari CSV ${maskNik(parent.nik)}`,
          },
          group,
        });
      }
    }

    const childMappings = [];
    for (const childRow of group.rows) {
      if (childRow.action !== 'import') {
        childMappings.push({
          action: childRow.action,
          child: childRow.child,
          rowNumber: childRow.rowNumber,
        });
        continue;
      }

      const child = childRow.child;
      const nikMatch = child.nik ? indexes.childrenByNik.get(child.nik) ?? null : null;
      const identityMatches = child.birth
        ? indexes.childrenByIdentity.get(`${normalizeName(child.name)}|${child.birth}`) ?? []
        : [];
      const identityUnderChosen = chosen
        ? identityMatches.find((match) => match.users_id === chosen.id_users) ?? null
        : null;

      if (nikMatch && identityUnderChosen && nikMatch.id === identityUnderChosen.id) {
        childMappings.push({
          action: 'existing',
          child,
          productionChild: nikMatch,
          rowNumber: childRow.rowNumber,
        });
        continue;
      }

      if (nikMatch) {
        if (decision.forcedSplit) {
          childMoves.push({
            child,
            fromUserId: nikMatch.users_id,
            productionChild: nikMatch,
            rowNumber: childRow.rowNumber,
            toParentEmail: parent.email,
          });
          childMappings.push({
            action: 'move-after-import',
            child,
            productionChild: nikMatch,
            rowNumber: childRow.rowNumber,
          });
          continue;
        }

        if (chosen && nikMatch.users_id === chosen.id_users) {
          const fixes = [];
          if (normalizeName(nikMatch.name) !== normalizeName(child.name)) {
            fixes.push({ field: 'name', from: nikMatch.name, to: child.name });
          }
          if (nikMatch.birth !== child.birth) {
            fixes.push({ field: 'birth', from: nikMatch.birth, to: child.birth });
          }

          if (fixes.length > 0) {
            childFixes.push({
              child,
              fixes,
              productionChild: nikMatch,
              rowNumber: childRow.rowNumber,
            });
            childMappings.push({
              action: 'fix-existing',
              child,
              fixes,
              productionChild: nikMatch,
              rowNumber: childRow.rowNumber,
            });
          } else {
            childMappings.push({
              action: 'existing',
              child,
              productionChild: nikMatch,
              rowNumber: childRow.rowNumber,
            });
          }
          continue;
        }

        childMappings.push({
          action: 'manual-nik-owned',
          child,
          productionChild: nikMatch,
          rowNumber: childRow.rowNumber,
        });
        manualParents.push({
          decision: {
            ...decision,
            reason: `NIK anak ${maskNik(child.nik)} dipakai anak keluarga lain`,
          },
          group,
        });
        continue;
      }

      if (identityUnderChosen) {
        const fixes = [];
        if (identityUnderChosen.nik && !/^\d{16}$/.test(identityUnderChosen.nik)) {
          fixes.push({ field: 'nik', from: identityUnderChosen.nik, to: null });
        }

        if (fixes.length > 0) {
          childFixes.push({
            child,
            fixes,
            productionChild: identityUnderChosen,
            rowNumber: childRow.rowNumber,
          });
        }

        childMappings.push({
          action: 'existing',
          child,
          fixes,
          productionChild: identityUnderChosen,
          rowNumber: childRow.rowNumber,
        });
        continue;
      }

      if (identityMatches.length > 0) {
        childMappings.push({
          action: 'manual-parent-mismatch',
          child,
          matches: identityMatches,
          rowNumber: childRow.rowNumber,
        });
        manualParents.push({
          decision: {
            ...decision,
            reason: `anak ${maskName(child.name)} cocok dengan keluarga lain`,
          },
          group,
        });
        continue;
      }

      childMappings.push({
        action: 'create',
        child,
        rowNumber: childRow.rowNumber,
      });
    }

    mappings.push({
      action: decision.action,
      childMappings,
      chosen,
      decision,
      group,
    });
  }

  // Tulis parent_email hasil rekonsiliasi ke CSV turunan.
  const enrichedRows = rawRows.map((row) => ({ ...row, parent_email: '' }));
  for (const mapping of mappings) {
    if (!mapping.chosen) {
      continue;
    }

    for (const row of mapping.group.rows) {
      const index = row.rowNumber - 2;
      if (enrichedRows[index]) {
        enrichedRows[index].parent_email = mapping.chosen.email ?? '';
      }
    }
  }

  fs.mkdirSync(path.dirname(args.output), { recursive: true });
  writeCsv(args.output, enrichedRows);

  const stamp = formatWitaTimestamp(new Date());
  fs.mkdirSync(args.reportDir, { recursive: true });

  const mappedUsers = new Set(
    mappings.filter((mapping) => mapping.chosen).map((mapping) => mapping.chosen.id_users),
  );
  const unmappedUsers = production.users.filter((user) => !mappedUsers.has(user.id_users));
  const csvChildIds = new Set();
  for (const mapping of mappings) {
    for (const child of mapping.childMappings) {
      if (child.productionChild) {
        csvChildIds.add(child.productionChild.id);
      }
    }
  }
  const productionOnlyChildren = production.children.filter(
    (child) => !csvChildIds.has(child.id),
  );

  const fixOps = {
    children: childFixes.map((fix) => ({
      fixes: fix.fixes,
      id: fix.productionChild.id,
      rowNumber: fix.rowNumber,
    })),
    moves: childMoves.map((move) => ({
      from_users_id: move.fromUserId,
      id: move.productionChild.id,
      rowNumber: move.rowNumber,
      to_parent_email: move.toParentEmail,
    })),
    users: parentNikRepairs
      .filter((repair) => repair.apply)
      .map((repair) => ({
        from: repair.from,
        id_users: repair.user.id_users,
        rowNumber: repair.rowNumber,
        to: repair.to,
      })),
  };

  const fixesJsonPath = path.join(args.reportDir, `production-fixes-${stamp}.json`);
  const fixesSqlPath = path.join(args.reportDir, `production-fixes-${stamp}.sql`);
  fs.writeFileSync(fixesJsonPath, `${JSON.stringify(fixOps, null, 2)}\n`, 'utf8');

  const sql = [];
  sql.push('-- Koreksi identitas production sebelum import.');
  sql.push(`-- Dibuat: ${new Date().toISOString()}`);
  sql.push('-- Jalankan hanya setelah backup production dan review laporan.');
  sql.push('-- Semua update dijaga kondisi lama agar idempotent.');
  sql.push('');
  sql.push('begin;');
  sql.push('');
  for (const repair of parentNikRepairs.filter((item) => item.apply)) {
    sql.push(`-- Baris CSV ${repair.rowNumber}: ${maskName(repair.user.name)} NIK ${maskNik(repair.from)} -> ${maskNik(repair.to)}`);
    sql.push(`update public.users set nik = ${sqlLiteral(repair.to)}`);
    sql.push(`where id_users = ${sqlLiteral(repair.user.id_users)} and nik = ${sqlLiteral(repair.from)};`);
    sql.push('');
  }
  for (const fix of childFixes) {
    const sets = [];
    for (const change of fix.fixes) {
      sets.push(`${change.field} = ${sqlLiteral(change.to)}`);
    }
    sql.push(`-- Baris CSV ${fix.rowNumber}: anak ${maskName(fix.child.name)} ${fix.child.birth}`);
    sql.push(`update public.children set ${sets.join(', ')}`);
    sql.push(`where id = ${fix.productionChild.id} and nik = ${sqlLiteral(fix.productionChild.nik)};`);
    sql.push('');
  }
  sql.push('commit;');
  sql.push('');
  fs.writeFileSync(fixesSqlPath, `${sql.join('\n')}\n`, 'utf8');

  // Perpindahan anak dilakukan setelah import karena profil orang tua baru
  // dibuat oleh importer (butuh service role/auth admin).
  const postImportSqlPath = path.join(args.reportDir, `production-post-import-${stamp}.sql`);
  const postSql = [];
  postSql.push('-- Pemisahan keluarga setelah import production.');
  postSql.push(`-- Dibuat: ${new Date().toISOString()}`);
  postSql.push('-- Jalankan setelah import live dan setelah profil orang tua baru dibuat.');
  postSql.push('-- Update dijaga kondisi lama agar idempotent.');
  postSql.push('');
  postSql.push('begin;');
  postSql.push('');
  for (const move of childMoves) {
    postSql.push(`-- Baris CSV ${move.rowNumber}: ${maskName(move.child.name)} ${move.child.birth}`);
    postSql.push('update public.children');
    postSql.push(`set users_id = (select id_users from public.users where email = ${sqlLiteral(move.toParentEmail)})`);
    postSql.push(`where id = ${move.productionChild.id}`);
    postSql.push(`  and users_id = ${sqlLiteral(move.fromUserId)}`);
    postSql.push(`  and nik = ${sqlLiteral(move.productionChild.nik)};`);
    postSql.push('');
  }
  postSql.push('commit;');
  postSql.push('');
  fs.writeFileSync(postImportSqlPath, `${postSql.join('\n')}\n`, 'utf8');

  const linkByNik = mappings.filter(
    (mapping) => mapping.action === 'link' && mapping.decision.reasons.includes('nik'),
  ).length;
  const linkByEmailOnly = mappings.filter(
    (mapping) => mapping.action === 'link'
      && !mapping.decision.reasons.includes('nik')
      && mapping.decision.reasons.includes('email'),
  ).length;
  const linkByChild = mappings.filter(
    (mapping) => mapping.action === 'link'
      && !mapping.decision.reasons.includes('nik')
      && !mapping.decision.reasons.includes('email'),
  ).length;
  const createdParentCount = mappings.filter((mapping) => mapping.action === 'create').length;
  const childCreate = mappings.reduce(
    (total, mapping) => total + mapping.childMappings.filter((child) => child.action === 'create').length,
    0,
  );
  const childExisting = mappings.reduce(
    (total, mapping) => total + mapping.childMappings.filter(
      (child) => child.action === 'existing'
        || child.action === 'fix-existing'
        || child.action === 'move-after-import',
    ).length,
    0,
  );

  const lines = [];
  lines.push('# Rekonsiliasi Production Sebelum Import');
  lines.push('');
  lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
  lines.push(`- **Roster:** ${args.csv}`);
  lines.push(`- **CSV turunan:** ${args.output}`);
  lines.push(`- **Mode:** read-only; belum ada perubahan database`);
  lines.push('');
  lines.push('## Ringkasan');
  lines.push('');
  lines.push('| Keputusan | Jumlah |');
  lines.push('|---|---:|');
  lines.push(`| Tautkan lewat NIK | ${linkByNik} |`);
  lines.push(`| Tautkan lewat email | ${linkByEmailOnly} |`);
  lines.push(`| Tautkan lewat bukti anak | ${linkByChild} |`);
  lines.push(`| Buat orang tua baru | ${createdParentCount} |`);
  lines.push(`| Perlu keputusan manual | ${manualParents.length} |`);
  lines.push('');
  lines.push(`- Anak yang sudah ada: ${childExisting}.`);
  lines.push(`- Anak baru: ${childCreate}.`);
  lines.push(`- Koreksi anak: ${childFixes.length}.`);
  lines.push(`- Anak dipindahkan setelah import: ${childMoves.length}.`);
  lines.push(`- Perbaikan NIK orang tua: ${parentNikRepairs.filter((item) => item.apply).length}.`);
  lines.push(`- Profil production tidak terpakai: ${unmappedUsers.length}.`);
  lines.push(`- Anak production di luar CSV: ${productionOnlyChildren.length}.`);
  lines.push('');

  lines.push('## Koreksi anak');
  lines.push('');
  if (childFixes.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const fix of childFixes) {
      const detail = fix.fixes
        .map((change) => `${change.field}: ${change.from ?? '-'} -> ${change.to ?? '-'}`)
        .join('; ');
      lines.push(`- Baris ${fix.rowNumber} | ${maskName(fix.child.name)} ${fix.child.birth} | ${detail}`);
    }
  }
  lines.push('');

  lines.push('## Perbaikan NIK orang tua');
  lines.push('');
  const appliedRepairs = parentNikRepairs.filter((repair) => repair.apply);
  if (appliedRepairs.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const repair of appliedRepairs) {
      lines.push(`- Baris ${repair.rowNumber} | ${maskName(repair.user.name)} | ${maskNik(repair.from)} -> ${maskNik(repair.to)}`);
    }
  }
  lines.push('');

  lines.push('## Pemisahan keluarga');
  lines.push('');
  if (childMoves.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const move of childMoves) {
      lines.push(
        `- Baris ${move.rowNumber} | ${maskName(move.child.name)} ${move.child.birth} | `
        + `dipindah dari profil ${move.fromUserId.slice(0, 8)} ke ${maskEmail(move.toParentEmail)} setelah import`,
      );
    }
  }
  lines.push('');

  lines.push('## Profil production tidak terpakai');
  lines.push('');
  if (unmappedUsers.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const user of unmappedUsers) {
      lines.push(`- ${maskName(user.name)} ${maskEmail(user.email)} ${maskNik(user.nik)} (${user.role})`);
    }
  }
  lines.push('');

  lines.push('## Anak production di luar CSV');
  lines.push('');
  if (productionOnlyChildren.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const child of productionOnlyChildren) {
      lines.push(`- ID ${child.id} | ${maskName(child.name)} ${child.birth} ${maskNik(child.nik)}`);
    }
  }
  lines.push('');

  lines.push('## Perlu keputusan manual');
  lines.push('');
  if (manualParents.length === 0) {
    lines.push('_Tidak ada._');
  } else {
    for (const item of manualParents) {
      lines.push(`- Baris ${item.group.rows[0]?.rowNumber ?? '-'} | ${maskName(item.group.parent.name)} | ${item.decision.reason ?? 'konflik'}`);
    }
  }
  lines.push('');

  lines.push('## File tindak lanjut');
  lines.push('');
  lines.push(`- CSV turunan: \`${args.output}\``);
  lines.push(`- Rencana koreksi SQL: \`${fixesSqlPath}\``);
  lines.push(`- Rencana koreksi JSON: \`${fixesJsonPath}\``);
  lines.push(`- Pemisahan setelah import: \`${postImportSqlPath}\``);
  lines.push('');

  const reportPath = path.join(args.reportDir, `production-reconciliation-${stamp}.md`);
  const jsonPath = path.join(args.reportDir, `production-reconciliation-${stamp}.json`);
  fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');

  const payload = {
    generatedAt: new Date().toISOString(),
    mappings: mappings.map((mapping) => ({
      action: mapping.action,
      childMappings: mapping.childMappings.map((child) => ({
        action: child.action,
        child: child.child,
        fixes: child.fixes ?? null,
        productionChild: child.productionChild ?? null,
        rowNumber: child.rowNumber,
      })),
      chosen: mapping.chosen,
      group: {
        parent: mapping.group.parent,
        rows: mapping.group.rows.map((row) => ({
          action: row.action,
          child: row.child,
          rowNumber: row.rowNumber,
        })),
      },
      reasons: mapping.decision.reasons ?? [],
    })),
    newParents: newParents.map((group) => ({
      parent: group.parent,
      rows: group.rows.map((row) => row.rowNumber),
    })),
    postImportMoves: childMoves.map((move) => ({
      child: move.child,
      fromUserId: move.fromUserId,
      productionChild: move.productionChild,
      rowNumber: move.rowNumber,
      toParentEmail: move.toParentEmail,
    })),
    productionOnlyChildren,
    unmappedUsers,
  };
  fs.writeFileSync(jsonPath, `${JSON.stringify(payload, null, 2)}\n`, 'utf8');

  console.log(`Ringkasan: ${linkByNik} lewat NIK, ${linkByEmailOnly} lewat email, ${linkByChild} lewat bukti anak, ${createdParentCount} baru, ${manualParents.length} manual.`);
  console.log(`Anak: ${childExisting} sudah ada, ${childCreate} baru, ${childFixes.length} koreksi, ${childMoves.length} dipindah setelah import.`);
  console.log(`CSV turunan : ${args.output}`);
  console.log(`Laporan     : ${reportPath}`);
  console.log(`Koreksi SQL : ${fixesSqlPath}`);
  console.log(`Koreksi JSON: ${fixesJsonPath}`);
  console.log(`Post-import : ${postImportSqlPath}`);

  if (manualParents.length > 0) {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
