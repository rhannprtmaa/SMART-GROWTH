#!/usr/bin/env node
'use strict';

/**
 * Dump detail kasus rekonsiliasi production ke reports/ (gitignored).
 * Hanya untuk analisis lokal; jangan dicetak ke log publik.
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const { readCsv } = require('../lib/csv');
const { normalizeFamilyRows } = require('../lib/importer');
const { createReport } = require('../lib/report');
const { formatDateInWita, normalizeName } = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');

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

async function main() {
  const client = new Client({
    application_name: 'smartgrowth-inspect-reconciliation',
    connectionString: loadDatabaseUrl(),
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });
  await client.connect();

  const users = await client.query('select * from public.users order by id_users');
  const children = await client.query(
    `select id, users_id::text as users_id, name, nik, gender,
            to_char(birth, 'YYYY-MM-DD') as birth, status,
            "heightCm", "weightKg", "headCm", child_no, created_at
     from public.children order by id`,
  );
  const measurements = await client.query(
    `select id, children_id,
            to_char(coalesce(measured_at, current_date), 'YYYY-MM-DD') as measured_at,
            "heightCm", "weightKg", "headCm", "armCm"
     from public.measurements order by children_id, measured_at`,
  );
  await client.end();

  const familyRows = await readCsv(path.join(ROOT, 'data', 'import-data-byname.csv'));
  const csvMeasurements = await readCsv(path.join(ROOT, 'data', 'measurements.csv'));
  const scratch = createReport({
    familyFile: 'inspect',
    measurementsFile: null,
    mode: 'dry-run',
    startedAt: new Date(),
    target: 'inspect',
  });
  const groups = normalizeFamilyRows(familyRows, scratch, formatDateInWita(new Date()));

  const production = {
    users: users.rows,
    children: children.rows.map((row) => ({
      ...row,
      birth: row.birth ? String(row.birth) : null,
      nik: row.nik ? String(row.nik) : null,
    })),
    measurements: measurements.rows,
  };

  const childrenByIdentity = new Map();
  const childrenByNik = new Map();
  for (const child of production.children) {
    if (child.nik) {
      childrenByNik.set(String(child.nik), child);
    }
    const key = `${normalizeName(child.name)}|${child.birth}`;
    if (!childrenByIdentity.has(key)) {
      childrenByIdentity.set(key, []);
    }
    childrenByIdentity.get(key).push(child);
  }

  const cases = [];
  for (const group of groups) {
    const parent = group.parent;
    const directNik = parent.nik
      ? production.users.find((user) => user.nik === parent.nik) ?? null
      : null;
    const directEmail = production.users.find((user) => user.email === parent.email) ?? null;
    const evidenceParentIds = new Set();
    const childDetails = [];

    for (const childRow of group.rows) {
      if (childRow.action !== 'import') {
        continue;
      }

      const child = childRow.child;
      const identityMatches = childrenByIdentity.get(
        `${normalizeName(child.name)}|${child.birth}`,
      ) ?? [];
      const nikMatch = child.nik ? childrenByNik.get(String(child.nik)) ?? null : null;

      if (nikMatch) {
        evidenceParentIds.add(nikMatch.users_id);
      }
      for (const match of identityMatches) {
        evidenceParentIds.add(match.users_id);
      }

      childDetails.push({
        child,
        identityMatches,
        nikMatch,
        rowNumber: childRow.rowNumber,
      });
    }

    const isConflict = evidenceParentIds.size > 1
      || (directNik && directEmail && directNik.id_users !== directEmail.id_users)
      || (evidenceParentIds.size === 1
        && [directNik, directEmail].filter(Boolean).some(
          (user) => !evidenceParentIds.has(user.id_users),
        ));

    const nikConflict = childDetails.some((detail) => detail.nikMatch
      && !detail.identityMatches.some((match) => match.id === detail.nikMatch.id));

    if (!isConflict && !nikConflict) {
      continue;
    }

    const involvedUserIds = new Set([
      ...evidenceParentIds,
      ...(directNik ? [directNik.id_users] : []),
      ...(directEmail ? [directEmail.id_users] : []),
    ]);
    const involvedChildIds = new Set();
    for (const detail of childDetails) {
      if (detail.nikMatch) involvedChildIds.add(detail.nikMatch.id);
      for (const match of detail.identityMatches) involvedChildIds.add(match.id);
    }

    cases.push({
      childDetails,
      directEmail,
      directNik,
      evidenceParentIds: [...evidenceParentIds],
      group: {
        parent,
        rows: group.rows.map((row) => ({
          action: row.action,
          child: row.child,
          rowNumber: row.rowNumber,
        })),
      },
      involvedChildren: production.children.filter((child) => involvedChildIds.has(child.id)),
      involvedParents: production.users.filter((user) => involvedUserIds.has(user.id_users)),
      nikConflict,
      productionMeasurements: production.measurements.filter(
        (measurement) => involvedChildIds.has(measurement.children_id),
      ),
    });
  }

  // Anak CSV yang tidak cocok pasti: sertakan pengukuran CSV dan kandidat production.
  const ambiguousChildren = [];
  for (const group of groups) {
    for (const childRow of group.rows) {
      if (childRow.action !== 'import') {
        continue;
      }

      const child = childRow.child;
      const identity = childrenByIdentity.get(
        `${normalizeName(child.name)}|${child.birth}`,
      ) ?? [];
      const nikMatch = child.nik ? childrenByNik.get(String(child.nik)) ?? null : null;
      if (identity.length > 0 || nikMatch) {
        continue;
      }

      const csvMeasures = csvMeasurements.filter(
        (row) => (row.child_nik && row.child_nik === child.nik)
          || (normalizeName(row.child_name) === normalizeName(child.name)
            && row.child_birth === child.birth),
      );

      ambiguousChildren.push({
        csvMeasurements: csvMeasures,
        groupParent: group.parent,
        identity,
        nikMatch,
        row: childRow,
      });
    }
  }

  const payload = {
    cases,
    generatedAt: new Date().toISOString(),
    production: {
      children: production.children,
      measurements: production.measurements,
      users: production.users,
    },
    ambiguousChildren,
  };

  const reportDir = path.join(ROOT, 'reports');
  fs.mkdirSync(reportDir, { recursive: true });
  const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
  const out = path.join(reportDir, `production-reconciliation-detail-${stamp}.json`);
  fs.writeFileSync(out, `${JSON.stringify(payload, null, 2)}\n`, 'utf8');
  console.log(out);
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
