#!/usr/bin/env node
'use strict';

/**
 * Diagnostik pencocokan production berbasis bukti anak.
 *
 * Tujuan: mengetahui berapa keluarga yang bisa ditautkan ke profil production
 * lewat NIK/nama+tanggal lahir anak, berapa yang benar-benar baru, dan berapa
 * yang konflik. Script hanya membaca database dan CSV; tidak menulis ke DB.
 */

const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const { readCsv } = require('../lib/csv');
const { normalizeFamilyRows } = require('../lib/importer');
const { createReport } = require('../lib/report');
const {
  formatDateInWita,
  maskEmail,
  maskName,
  maskNik,
  normalizeName,
} = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');

function loadDatabaseUrl() {
  const candidates = [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
    path.join(ROOT, '.env'),
  ];

  for (const file of candidates) {
    dotenv.config({ path: file, quiet: true });
    if (process.env.SUPABASE_DB_URL) {
      return process.env.SUPABASE_DB_URL;
    }
  }

  throw new Error('SUPABASE_DB_URL tidak ditemukan');
}

async function readProduction(client) {
  const users = await client.query(
    `select id_users::text as id_users, email, nik, name
     from public.users
     order by id_users`,
  );
  const children = await client.query(
    `select id::text as id, users_id::text as users_id, name, nik,
            to_char(birth, 'YYYY-MM-DD') as birth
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
      nik: row.nik ? String(row.nik) : null,
    })),
  };
}

function nikKey(nik) {
  return nik ? String(nik) : null;
}

function identityKey(name, birth) {
  if (!name || !birth) {
    return null;
  }

  return `${normalizeName(name)}|${birth}`;
}

function increment(map, key) {
  map.set(key, (map.get(key) ?? 0) + 1);
}

function formatCounts(map) {
  return [...map.entries()]
    .sort((a, b) => b[1] - a[1] || String(a[0]).localeCompare(String(b[0])))
    .map(([key, count]) => `  ${key}: ${count}`)
    .join('\n');
}

function levenshtein(a, b) {
  const left = [...a];
  const right = [...b];
  const costs = Array.from({ length: right.length + 1 }, (_, index) => index);
  for (let i = 1; i <= left.length; i += 1) {
    let previous = costs[0];
    costs[0] = i;
    for (let j = 1; j <= right.length; j += 1) {
      const current = costs[j];
      costs[j] = Math.min(
        costs[j] + 1,
        costs[j - 1] + 1,
        previous + (left[i - 1] === right[j - 1] ? 0 : 1),
      );
      previous = current;
    }
  }
  return costs[right.length];
}

function similarity(a, b) {
  if (a === b) {
    return 1;
  }
  const longest = Math.max(a.length, b.length);
  if (longest === 0) {
    return 1;
  }
  return 1 - (levenshtein(a, b) / longest);
}

function daysBetween(a, b) {
  return Math.abs((Date.parse(a) - Date.parse(b)) / 86400000);
}

function findSimilarChildren(child, productionChildren, limit = 3) {
  const name = normalizeName(child.name);
  return productionChildren
    .map((row) => ({
      birthDelta: child.birth && row.birth ? daysBetween(child.birth, row.birth) : 9999,
      row,
      score: similarity(name, normalizeName(row.name)),
    }))
    .filter((candidate) => candidate.score >= 0.72 && candidate.birthDelta <= 120)
    .sort((a, b) => b.score - a.score || a.birthDelta - b.birthDelta)
    .slice(0, limit);
}

async function main() {
  const url = loadDatabaseUrl();
  const client = new Client({
    application_name: 'smartgrowth-diagnose-production',
    connectionString: url,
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

  const familyRows = await readCsv(path.join(ROOT, 'data', 'import-data-byname.csv'));
  const scratch = createReport({
    familyFile: 'diagnose',
    measurementsFile: null,
    mode: 'dry-run',
    startedAt: new Date(),
    target: 'diagnose',
  });
  const groups = normalizeFamilyRows(familyRows, scratch, formatDateInWita(new Date()));

  const usersByNik = new Map();
  const usersByEmail = new Map();
  for (const user of production.users) {
    if (user.nik) {
      usersByNik.set(nikKey(user.nik), user);
    }
    if (user.email) {
      usersByEmail.set(user.email.toLowerCase(), user);
    }
  }

  const childrenByNik = new Map();
  const childrenByIdentity = new Map();
  for (const child of production.children) {
    if (child.nik) {
      childrenByNik.set(nikKey(child.nik), child);
    }
    const key = identityKey(child.name, child.birth);
    if (!key) {
      continue;
    }
    if (!childrenByIdentity.has(key)) {
      childrenByIdentity.set(key, []);
    }
    childrenByIdentity.get(key).push(child);
  }

  const parentStats = new Map();
  const childStats = new Map();
  const groupsWithoutEvidence = [];
  const groupsWithConflict = [];
  const suspiciousEmailMatches = [];
  const nikConflicts = [];
  const fuzzyCandidates = [];
  const identityOnly = [];

  for (const group of groups) {
    const parent = group.parent;
    const byNik = parent.nik ? usersByNik.get(nikKey(parent.nik)) : null;
    const byEmail = usersByEmail.get(parent.email.toLowerCase()) ?? null;

    const direct = [];
    if (byNik) direct.push(byNik);
    if (byEmail && byEmail.id_users !== byNik?.id_users) direct.push(byEmail);

    const evidenceParents = new Map();
    const childRows = [];
    for (const childRow of group.rows) {
      if (childRow.action !== 'import') {
        continue;
      }

      const child = childRow.child;
      const identityMatches = child.birth
        ? (childrenByIdentity.get(identityKey(child.name, child.birth)) ?? [])
        : [];
      const nikMatch = child.nik ? childrenByNik.get(nikKey(child.nik)) ?? null : null;

      let childType = 'no-match';
      if (nikMatch && identityMatches.some((row) => row.id === nikMatch.id)) {
        childType = 'nik+identity';
      } else if (identityMatches.length === 1) {
        childType = 'identity-only';
      } else if (identityMatches.length > 1) {
        childType = 'identity-duplicate';
      } else if (nikMatch) {
        childType = 'nik-only-different-identity';
      }

      increment(childStats, childType);

      if (childType === 'no-match' || childType === 'nik-only-different-identity') {
        const candidates = findSimilarChildren(child, production.children);
        if (candidates.length > 0) {
          fuzzyCandidates.push({ candidates, child, childType, group });
        }
      }

      if (childType === 'identity-only') {
        identityOnly.push({ child, identityMatches });
      }

      if (nikMatch && !identityMatches.some((row) => row.id === nikMatch.id)) {
        nikConflicts.push({
          child,
          csvGroup: group,
          nikHolder: nikMatch,
          identityMatches: identityMatches.map((row) => ({
            birth: row.birth,
            id: row.id,
            name: maskName(row.name),
            nik: maskNik(row.nik),
            users_id: row.users_id,
          })),
        });
      }

      if (nikMatch && identityMatches.some((row) => row.id === nikMatch.id)) {
        evidenceParents.set(nikMatch.users_id, {
          child,
          source: 'nik+identity',
        });
      }

      for (const match of identityMatches) {
        if (!evidenceParents.has(match.users_id)) {
          evidenceParents.set(match.users_id, {
            child,
            source: nikMatch && nikMatch.id === match.id ? 'nik+identity' : 'identity',
          });
        }
      }

      childRows.push({ child, childType, identityMatches, nikMatch });
    }

    let type;
    if (direct.length > 1) {
      type = 'direct-conflict';
    } else if (direct.length === 1) {
      const directUser = direct[0];
      if (evidenceParents.size === 0) {
        type = 'direct-no-child-evidence';
        suspiciousEmailMatches.push({ directUser, group });
      } else if (evidenceParents.size === 1 && evidenceParents.has(directUser.id_users)) {
        type = 'direct-consistent';
      } else {
        type = 'direct-vs-child-conflict';
      }
    } else if (evidenceParents.size === 1) {
      type = 'child-evidence-link';
    } else if (evidenceParents.size > 1) {
      type = 'child-evidence-conflict';
    } else {
      type = 'no-match';
      groupsWithoutEvidence.push(group);
    }

    increment(parentStats, type);

    if (type.includes('conflict') || type === 'direct-no-child-evidence') {
      groupsWithConflict.push({
        byEmail: Boolean(byEmail),
        byNik: Boolean(byNik),
        directUsers: direct.map((user) => ({
          email: maskEmail(user.email),
          id_users: user.id_users,
          name: maskName(user.name),
          nik: maskNik(user.nik),
        })),
        evidenceParents: [...evidenceParents.entries()].map(([id, evidence]) => ({
          childBirth: evidence.child.birth,
          childName: maskName(evidence.child.name),
          id_users: id,
          source: evidence.source,
        })),
        group,
        type,
      });
    }
  }

  console.log('Production:', production.users.length, 'users,', production.children.length, 'children');
  console.log('CSV     :', familyRows.length, 'rows,', groups.length, 'parent groups');
  console.log('');
  console.log('Status grup orang tua:');
  console.log(formatCounts(parentStats));
  console.log('');
  console.log('Status anak:');
  console.log(formatCounts(childStats));
  console.log('');
  console.log(`Grup tanpa bukti anak sama sekali: ${groupsWithoutEvidence.length}`);
  console.log(`Grup konflik: ${groupsWithConflict.length}`);
  console.log(`NIK anak bentrok: ${nikConflicts.length}`);
  console.log('');

  if (groupsWithConflict.length > 0) {
    console.log('Detail konflik grup:');
    for (const item of groupsWithConflict) {
      const parent = item.group.parent;
      console.log(
        `- baris ${item.group.rows[0]?.rowNumber ?? '-'} | ${item.type} | `
        + `${maskName(parent.name)} ${maskNik(parent.nik)} ${maskEmail(parent.email)}`,
      );
      console.log(`  direct: nik=${item.byNik} email=${item.byEmail}`);
      for (const user of item.directUsers) {
        console.log(`    -> ${user.name} ${user.email} ${user.nik}`);
      }
      for (const evidence of item.evidenceParents) {
        console.log(
          `    anak: ${evidence.childName} ${evidence.childBirth} -> `
          + `parent ${evidence.id_users.slice(0, 8)} (${evidence.source})`,
        );
      }
    }
    console.log('');
  }

  if (suspiciousEmailMatches.length > 0) {
    console.log('Email cocok tanpa bukti anak (maks 20):');
    for (const item of suspiciousEmailMatches.slice(0, 20)) {
      console.log(
        `- baris ${item.group.rows[0]?.rowNumber ?? '-'} | `
        + `CSV ${maskName(item.group.parent.name)} -> production ${maskName(item.directUser.name)} `
        + `${maskEmail(item.directUser.email)} ${maskNik(item.directUser.nik)}`,
      );
    }
    console.log('');
  }

  if (nikConflicts.length > 0) {
    console.log('NIK anak bentrok (maks 40):');
    for (const item of nikConflicts.slice(0, 40)) {
      console.log(
        `- baris ${item.child.rowNumber ?? '-'} | ${maskName(item.child.name)} ${item.child.birth} `
        + `NIK ${maskNik(item.child.nik)} | pemegang: ${maskName(item.nikHolder.name)} `
        + `${item.nikHolder.birth} ${maskNik(item.nikHolder.nik)} | `
        + `identitas cocok: ${item.identityMatches.length}`,
      );
    }
    console.log('');
  }

  if (identityOnly.length > 0) {
    console.log('Identity-only (anak cocok nama+tanggal lahir, NIK beda):');
    for (const item of identityOnly) {
      for (const match of item.identityMatches) {
        console.log(
          `- baris ${item.child.rowNumber ?? '-'} | CSV ${maskName(item.child.name)} ${item.child.birth} `
          + `NIK ${maskNik(item.child.nik)} -> production ${maskNik(match.nik)} `
          + `parent ${match.users_id.slice(0, 8)}`,
        );
      }
    }
    console.log('');
  }

  if (fuzzyCandidates.length > 0) {
    console.log(`Kandidat mirip untuk anak tanpa match pasti: ${fuzzyCandidates.length}`);
    for (const item of fuzzyCandidates.slice(0, 40)) {
      console.log(
        `- baris ${item.child.rowNumber ?? '-'} | ${item.childType} | `
        + `CSV ${maskName(item.child.name)} ${item.child.birth} ${maskNik(item.child.nik)}`,
      );
      for (const candidate of item.candidates) {
        console.log(
          `    ~ ${maskName(candidate.row.name)} ${candidate.row.birth} `
          + `${maskNik(candidate.row.nik)} | skor ${candidate.score.toFixed(2)} `
          + `| selisih ${candidate.birthDelta.toFixed(0)} hari `
          + `| parent ${candidate.row.users_id.slice(0, 8)}`,
        );
      }
    }
    console.log('');
  }

  if (groupsWithoutEvidence.length > 0) {
    console.log('Grup benar-benar baru (maks 20):');
    for (const group of groupsWithoutEvidence.slice(0, 20)) {
      console.log(
        `- baris ${group.rows[0]?.rowNumber ?? '-'} | ${maskName(group.parent.name)} `
        + `${maskNik(group.parent.nik)} ${maskEmail(group.parent.email)} | anak=${group.rows.length}`,
      );
    }
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
