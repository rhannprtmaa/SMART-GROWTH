'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { readCsv } = require('./csv');
const {
  addError,
  addNote,
  addReview,
  createReport,
  finalized,
  printSummary,
  writeReport,
} = require('./report');
const { MemoryStore, SupabaseStore, isUniqueViolation } = require('./store');
const {
  clean,
  digitsOnly,
  formatDateInWita,
  isValidEmail,
  maskEmail,
  maskName,
  maskNik,
  normalizeGender,
  normalizeName,
  normalizeNik,
  parseBoolean,
  parseDateOnly,
  parseNumber,
  parsePositiveInteger,
  parseTimestamp,
  slugifyEmailLocal,
  toWitaDate,
  validateAnthro,
} = require('./validation');

const CHILD_STATUSES = new Set(['Aktif', 'Pindah', 'Meninggal', 'Tidak Aktif']);
const CHILD_STATUS_BY_LOWER = new Map(
  [...CHILD_STATUSES].map((status) => [status.toLowerCase(), status]),
);

class ConfigError extends Error {
  constructor(message) {
    super(message);
    this.name = 'ConfigError';
    this.exitCode = 2;
  }
}

function resolveConfig(options = {}) {
  const env = options.env ?? process.env;
  const cwd = options.cwd ?? process.cwd();
  const logger = options.logger ?? console;
  const dryRun = options.dryRun ?? parseBoolean(env.DRY_RUN, false);
  const target = String(options.target ?? env.IMPORT_TARGET ?? 'staging').toLowerCase();

  if (!['staging', 'production'].includes(target)) {
    throw new ConfigError('IMPORT_TARGET harus "staging" atau "production"');
  }

  if (target === 'production' && !dryRun && env.CONFIRM_PRODUCTION_IMPORT !== 'YES') {
    throw new ConfigError('Import production diblokir. Set CONFIRM_PRODUCTION_IMPORT=YES setelah backup dan uji staging.');
  }

  const familyFile = path.resolve(
    cwd,
    options.csvPath ?? env.IMPORT_CSV ?? 'data/import-data-byname.csv',
  );

  let measurementsFile = options.measurementsCsvPath ?? env.IMPORT_MEASUREMENTS_CSV ?? null;
  if (measurementsFile) {
    measurementsFile = path.resolve(cwd, measurementsFile);
  } else {
    const candidate = path.resolve(cwd, 'data/measurements.csv');
    measurementsFile = fs.existsSync(candidate) ? candidate : null;
  }

  const reportDir = path.resolve(cwd, options.reportDir ?? env.REPORT_DIR ?? 'reports');
  const batchSize = Math.min(
    500,
    parsePositiveInteger(options.batchSize ?? env.IMPORT_BATCH_SIZE, 25),
  );
  const authMode = String(options.authMode ?? env.IMPORT_AUTH_MODE ?? 'random').toLowerCase();

  if (!['random', 'invite'].includes(authMode)) {
    throw new ConfigError('IMPORT_AUTH_MODE harus "random" atau "invite"');
  }

  const supabaseUrl = options.supabaseUrl ?? env.SUPABASE_URL;
  const serviceRoleKey = options.serviceRoleKey
    ?? env.SUPABASE_SERVICE_ROLE_KEY
    ?? env.SUPABASE_SERVICE_ROLE;

  if (!dryRun && !options.store && !options.supabase) {
    if (!supabaseUrl) {
      throw new ConfigError('SUPABASE_URL wajib diisi untuk import live');
    }

    if (!serviceRoleKey) {
      throw new ConfigError('SUPABASE_SERVICE_ROLE_KEY wajib diisi untuk import live');
    }
  }

  return {
    authMode,
    batchSize,
    cwd,
    dryRun,
    familyFile,
    logger,
    measurementsFile,
    reportDir,
    serviceRoleKey,
    supabaseUrl,
    target,
    verbose: options.verbose ?? parseBoolean(env.IMPORT_VERBOSE, false),
    writeReport: options.writeReport ?? true,
  };
}

function lowerRow(raw) {
  const row = {};
  for (const [key, value] of Object.entries(raw)) {
    row[key.trim().toLowerCase()] = value;
  }

  return row;
}

function pick(row, ...aliases) {
  for (const alias of aliases) {
    const key = alias.toLowerCase();
    if (Object.prototype.hasOwnProperty.call(row, key)) {
      const value = clean(row[key]);
      if (value) {
        return value;
      }
    }
  }

  return '';
}

function parseIntOrNull(value) {
  const parsed = parseNumber(value);
  if (parsed === null || !Number.isInteger(parsed)) {
    return null;
  }

  return parsed;
}

function parentKeyFor(parent) {
  if (parent.nik) {
    return `nik:${parent.nik}`;
  }

  if (parent.explicitEmail) {
    return `email:${parent.explicitEmail}`;
  }

  if (parent.name) {
    return `name:${normalizeName(parent.name)}`;
  }

  return null;
}

function addRowReview(report, section, rowNumber, message, ref = null) {
  addReview(report, section, {
    row: rowNumber,
    ref,
    message,
  });
}

function normalizeFamilyRows(rawRows, report, today) {
  const groups = new Map();
  const usedEmails = new Map();
  const seenChildren = new Map();
  const nikOccurrences = new Map();

  for (let index = 0; index < rawRows.length; index += 1) {
    const rowNumber = index + 2;
    const row = lowerRow(rawRows[index]);

    const parentName = pick(row, 'mom_name', 'parent_name', 'nama_ibu', 'nama_orang_tua', 'ibu');
    const fatherName = pick(row, 'father_name', 'nama_ayah', 'ayah');
    const parentNikRaw = pick(row, 'parent_nik', 'nik_ibu', 'nik_orang_tua', 'nik_parent');
    const parentNik = normalizeNik(parentNikRaw);
    const parentKk = digitsOnly(pick(row, 'no_kk', 'kk', 'nomor_kk')) || null;
    const phone = digitsOnly(pick(row, 'phone', 'no_hp', 'telepon', 'hp')) || null;
    const address = pick(row, 'address', 'alamat') || null;
    const explicitEmailRaw = pick(row, 'parent_email', 'email', 'email_orang_tua').toLowerCase();
    const explicitEmail = explicitEmailRaw && isValidEmail(explicitEmailRaw)
      ? explicitEmailRaw
      : null;
    const parentCreatedAt = parseTimestamp(pick(
      row,
      'parent_created_at',
      'users_created_at',
      'created_at_parent',
      'created_at_user',
    ));

    if (parentNikRaw && !parentNik.valid) {
      addRowReview(report, 'duplicateNiks', rowNumber, parentNik.reason, maskName(parentName));
    }

    if (explicitEmailRaw && !explicitEmail) {
      addRowReview(report, 'validationWarnings', rowNumber, 'Email orang tua tidak valid; memakai email turunan dari nama', maskName(parentName));
    }

    const parent = {
      address,
      createdAt: parentCreatedAt,
      explicitEmail,
      fatherName: fatherName || null,
      kk: parentKk,
      name: parentName || null,
      nik: parentNik.value,
      phone,
    };

    const key = parentKeyFor(parent);
    if (!key) {
      addRowReview(report, 'invalidRows', rowNumber, 'Nama orang tua dan email kosong; baris dilewati');
      addRowReview(report, 'childrenWithoutParent', rowNumber, 'Anak tidak memiliki data orang tua');
      continue;
    }

    parent.key = key;

    let group = groups.get(key);
    if (!group) {
      group = {
        parent,
        rows: [],
      };
      groups.set(key, group);
    } else {
      if (explicitEmail && !group.parent.explicitEmail) {
        group.parent.explicitEmail = explicitEmail;
      } else if (explicitEmail && group.parent.explicitEmail !== explicitEmail) {
        addRowReview(
          report,
          'invalidRows',
          rowNumber,
          `Email berbeda untuk orang tua yang sama (${maskEmail(group.parent.explicitEmail)} vs ${maskEmail(explicitEmail)})`,
          maskName(parentName),
        );
      }

      for (const field of ['name', 'nik', 'fatherName', 'kk', 'phone', 'address', 'createdAt']) {
        if (!group.parent[field] && parent[field]) {
          group.parent[field] = parent[field];
        }
      }

      if (parent.name
          && group.parent.name
          && normalizeName(parent.name) !== normalizeName(group.parent.name)) {
        addRowReview(
          report,
          'validationWarnings',
          rowNumber,
          'Nama orang tua berbeda pada NIK/email yang sama; memakai nama dari baris pertama',
          maskName(group.parent.name),
        );
      }
    }

    const childName = pick(row, 'child_name', 'nama_anak', 'nama');
    const birthRaw = pick(row, 'child_birth', 'birth', 'tanggal_lahir', 'tgl_lahir');
    const birth = parseDateOnly(birthRaw);
    const childNikRaw = pick(row, 'child_nik', 'nik_anak');
    const childNik = normalizeNik(childNikRaw);
    const gender = normalizeGender(pick(row, 'child_gender', 'gender', 'jenis_kelamin'));
    const childNoValue = parseIntOrNull(pick(row, 'child_no', 'anak_ke', 'nomor_anak'));
    const childStatusRaw = pick(row, 'child_status', 'status_anak', 'status');
    const childStatus = CHILD_STATUS_BY_LOWER.get(childStatusRaw.toLowerCase()) ?? 'Aktif';
    const childCreatedAt = parseTimestamp(pick(
      row,
      'child_created_at',
      'tanggal_daftar',
      'created_at_anak',
      'created_at',
    ));
    const anthro = validateAnthro({
      weightKg: pick(row, 'weightKg', 'weight', 'berat', 'berat_badan', 'bb'),
      heightCm: pick(row, 'heightCm', 'height', 'tinggi', 'tinggi_badan', 'tb'),
      headCm: pick(row, 'headCm', 'head', 'lingkar_kepala', 'lk'),
      armCm: pick(row, 'armCm', 'arm', 'lingkar_lengan', 'lila'),
    });

    for (const issue of anthro.issues) {
      addRowReview(
        report,
        'outOfRangeValues',
        rowNumber,
        issue.message,
        `${maskName(childName)} ${maskNik(childNik.value ?? childNikRaw)}`,
      );
    }

    if (childNikRaw && !childNik.valid) {
      addRowReview(report, 'duplicateNiks', rowNumber, childNik.reason, maskName(childName));
    }

    const childIssues = [];
    if (!childName) {
      childIssues.push('Nama anak kosong');
    }

    if (!birth) {
      const message = birthRaw
        ? `Tanggal lahir tidak valid: ${birthRaw}`
        : 'Tanggal lahir kosong';
      childIssues.push(message);
      addRowReview(report, 'invalidBirthDates', rowNumber, message, maskName(childName));
    } else if (birth > today) {
      const message = `Tanggal lahir di masa depan: ${birth}`;
      childIssues.push(message);
      addRowReview(report, 'invalidBirthDates', rowNumber, message, maskName(childName));
    }

    if (!gender.valid) {
      childIssues.push(gender.reason);
    }

    if (childStatusRaw && !CHILD_STATUS_BY_LOWER.has(childStatusRaw.toLowerCase())) {
      addRowReview(report, 'invalidRows', rowNumber, `Status anak tidak dikenal: ${childStatusRaw}; memakai Aktif`, maskName(childName));
    }

    const child = {
      birth,
      childNo: childNoValue,
      createdAt: childCreatedAt,
      gender: gender.value,
      name: childName || null,
      nik: childNik.value,
      status: childStatus,
      ...anthro.values,
    };

    let action = 'import';
    if (childIssues.length > 0) {
      action = 'review';
      addRowReview(report, 'invalidRows', rowNumber, childIssues.join('; '), maskName(childName));
    } else {
      const childKey = `${normalizeName(child.name)}|${child.birth}`;
      const seen = seenChildren.get(key) ?? new Map();
      if (seen.has(childKey)) {
        action = 'skip-duplicate';
        addRowReview(
          report,
          'skippedDuplicates',
          rowNumber,
          `Anak ${maskName(child.name)} tanggal lahir ${child.birth} sudah ada pada baris ${seen.get(childKey)}`,
        );
      } else {
        seen.set(childKey, rowNumber);
        seenChildren.set(key, seen);
      }
    }

    if (child.nik && action === 'import') {
      const previous = nikOccurrences.get(child.nik);
      if (previous) {
        addRowReview(
          report,
          'duplicateNiks',
          rowNumber,
          `NIK anak juga dipakai baris ${previous.rowNumber} (${maskName(previous.name)})`,
          maskNik(child.nik),
        );
      } else {
        nikOccurrences.set(child.nik, {
          name: child.name,
          rowNumber,
        });
      }
    }

    group.rows.push({
      action,
      child,
      rowNumber,
    });
  }

  for (const group of groups.values()) {
    if (group.parent.explicitEmail) {
      const existing = usedEmails.get(group.parent.explicitEmail);
      if (existing && existing !== group.parent.key) {
        addRowReview(
          report,
          'invalidRows',
          group.rows[0]?.rowNumber,
          `Email ${maskEmail(group.parent.explicitEmail)} dipakai lebih dari satu identitas; profil akan ditautkan lewat email`,
        );
      }
      usedEmails.set(group.parent.explicitEmail, group.parent.key ?? group.parent.explicitEmail);
    }
  }

  for (const group of groups.values()) {
    const parent = group.parent;
    if (parent.explicitEmail) {
      parent.email = parent.explicitEmail;
      parent.emailDerived = false;
      continue;
    }

    const localPart = slugifyEmailLocal(parent.name);
    let candidate = `${localPart}@bontoulu.com`;
    let attempt = 0;
    while (usedEmails.has(candidate)) {
      attempt += 1;
      const suffix = attempt === 1 && parent.nik
        ? parent.nik.slice(-4)
        : String(attempt + 1);
      candidate = `${localPart}.${suffix}@bontoulu.com`;
    }

    usedEmails.set(candidate, parent.key ?? candidate);
    parent.email = candidate;
    parent.emailDerived = true;
  }

  return [...groups.values()];
}

function normalizeMeasurementRows(rawRows, report, today) {
  const rows = [];

  for (let index = 0; index < rawRows.length; index += 1) {
    const rowNumber = index + 2;
    const raw = lowerRow(rawRows[index]);

    const parentEmailRaw = pick(raw, 'parent_email', 'email', 'email_orang_tua').toLowerCase();
    const parentEmail = parentEmailRaw && isValidEmail(parentEmailRaw) ? parentEmailRaw : null;
    const parentNikRaw = pick(raw, 'parent_nik', 'nik_ibu', 'nik_orang_tua');
    const parentNik = normalizeNik(parentNikRaw);
    const childNikRaw = pick(raw, 'child_nik', 'nik_anak');
    const childNik = normalizeNik(childNikRaw);
    const childId = parseIntOrNull(pick(raw, 'child_id', 'children_id', 'id_anak'));
    const childName = pick(raw, 'child_name', 'nama_anak', 'nama');
    const childBirth = parseDateOnly(pick(raw, 'child_birth', 'birth', 'tanggal_lahir'));
    const measureDateRaw = pick(
      raw,
      'measure_date',
      'tanggal_ukur',
      'measured_at',
      'tanggal_pengukuran',
      'measureDate',
    );
    const createdAt = parseTimestamp(pick(raw, 'created_at', 'dibuat_pada'));
    const measureDate = measureDateRaw
      ? toWitaDate(measureDateRaw)
      : (createdAt ? formatDateInWita(new Date(createdAt)) : null);
    const sortTimestamp = parseTimestamp(measureDateRaw) ?? createdAt;
    const anthro = validateAnthro({
      weightKg: pick(raw, 'weightKg', 'weight', 'berat', 'berat_badan', 'bb'),
      heightCm: pick(raw, 'heightCm', 'height', 'tinggi', 'tinggi_badan', 'tb'),
      headCm: pick(raw, 'headCm', 'head', 'lingkar_kepala', 'lk'),
      armCm: pick(raw, 'armCm', 'arm', 'lingkar_lengan', 'lila'),
    }, { required: ['weightKg', 'heightCm'] });

    const issues = [];
    const warnings = [];

    if (parentEmailRaw && !parentEmail) {
      warnings.push('Email orang tua tidak valid');
    }

    if (parentNikRaw && !parentNik.valid) {
      warnings.push(parentNik.reason);
    }

    if (childNikRaw && !childNik.valid) {
      warnings.push(childNik.reason);
    }

    if (!measureDate) {
      issues.push('Tanggal pengukuran kosong/tidak valid');
    } else if (measureDate > today) {
      issues.push(`Tanggal pengukuran di masa depan: ${measureDate}`);
    }

    for (const issue of anthro.issues) {
      if (issue.field === 'weightKg' || issue.field === 'heightCm') {
        issues.push(issue.message);
      } else {
        addRowReview(
          report,
          'outOfRangeValues',
          rowNumber,
          issue.message,
          `${maskName(childName)} ${maskNik(childNik.value ?? childNikRaw)}`,
        );
      }
    }

    if (!childId && !childNik.value && !(childName && childBirth)) {
      issues.push('Referensi anak tidak lengkap');
    }

    const ref = `${maskName(childName)} ${maskNik(childNik.value ?? childNikRaw)}`;
    if (warnings.length > 0) {
      addRowReview(report, 'validationWarnings', rowNumber, warnings.join('; '), ref);
    }

    if (issues.length > 0) {
      addRowReview(
        report,
        'invalidRows',
        rowNumber,
        issues.join('; '),
        ref,
      );
      rows.push({ rowNumber, skip: true });
      continue;
    }

    rows.push({
      childBirth,
      childId,
      childName: childName || null,
      childNik: childNik.value,
      createdAt,
      measureDate,
      parentEmail,
      parentNik: parentNik.value,
      rowNumber,
      skip: false,
      sortTimestamp,
      ...anthro.values,
    });
  }

  return rows;
}

function chunks(items, size) {
  const result = [];
  for (let index = 0; index < items.length; index += size) {
    result.push(items.slice(index, index + size));
  }

  return result;
}

function registerChild(state, parent, child, record) {
  state.byChildId.set(String(record.id), record);
  if (record.nik) {
    state.byNik.set(record.nik, record);
  }

  const name = record.name ?? child.name;
  const birth = record.birth ?? child.birth;
  if (!name || !birth) {
    return;
  }

  const emails = new Set(
    [parent.email, parent.importEmail]
      .filter(Boolean)
      .map((email) => email.toLowerCase()),
  );

  for (const email of emails) {
    state.byParentEmail.set(
      `${email}|${normalizeName(name)}|${birth}`,
      record,
    );
  }

  if (parent.nik) {
    state.byParentNik.set(
      `${parent.nik}|${normalizeName(name)}|${birth}`,
      record,
    );
  }
}

function rememberExistingChild(state, child, parentEmail, parentNik) {
  state.byChildId.set(String(child.id), child);
  if (child.nik) {
    state.byNik.set(child.nik, child);
  }

  if (child.name && child.birth) {
    if (parentEmail) {
      state.byParentEmail.set(
        `${parentEmail.toLowerCase()}|${normalizeName(child.name)}|${child.birth}`,
        child,
      );
    }

    if (parentNik) {
      state.byParentNik.set(
        `${parentNik}|${normalizeName(child.name)}|${child.birth}`,
        child,
      );
    }
  }
}

async function ensureParentProfile(group, store, report, config) {
  const parent = group.parent;

  try {
    let profile = null;
    if (parent.nik) {
      profile = await store.findUserByNik(parent.nik);
    }

    if (!profile) {
      profile = await store.findUserByEmail(parent.email);
    }

    if (profile) {
      report.counts.parents.skipped += 1;
      if (profile.email && profile.email.toLowerCase() !== parent.email.toLowerCase()) {
        addNote(
          report,
          `Profil ${maskName(parent.name)} sudah ada dengan email ${maskEmail(profile.email)}; email CSV ${maskEmail(parent.email)} tidak dipakai.`,
        );
        parent.importEmail = parent.email;
      }

      parent.email = profile.email || parent.email;
      return profile;
    }

    let authUser = await store.findAuthUserByEmail(parent.email);
    const authUserExisted = Boolean(authUser);
    if (!authUser) {
      authUser = await store.createAuthUser(parent.email, { mode: config.authMode });
    }

    const payload = {
      id_users: authUser.id,
      name: parent.name,
      nik: parent.nik,
      father_name: parent.fatherName,
      kk: parent.kk,
      email: parent.email,
      phone: parent.phone,
      address: parent.address,
      role: 'Parent',
      is_example_email: parent.emailDerived,
      is_whitout_nik: !parent.nik,
      status_user: 'Aktif',
    };

    if (parent.createdAt) {
      payload.created_at = parent.createdAt;
    }

    let profileExisted = false;
    try {
      profile = await store.insertUser(payload);
    } catch (error) {
      if (!isUniqueViolation(error)) {
        throw error;
      }

      profile = await store.findUserByEmail(parent.email);
      if (!profile) {
        throw error;
      }

      profileExisted = true;
    }

    if (authUserExisted || profileExisted) {
      report.counts.parents.linked += 1;
    } else {
      report.counts.parents.created += 1;
    }

    return profile;
  } catch (error) {
    report.counts.parents.failed += 1;
    addError(
      report,
      'parent',
      group.rows[0]?.rowNumber ?? null,
      error.message,
      maskName(parent.name),
    );
    return null;
  }
}

async function ensureChild(parent, childRow, profile, store, report, state, verifiedAt) {
  if (childRow.action === 'skip-duplicate') {
    report.counts.children.skipped += 1;
    return null;
  }

  if (childRow.action === 'review') {
    report.counts.children.review += 1;
    return null;
  }

  const child = childRow.child;

  try {
    let existing = null;
    if (child.nik) {
      existing = await store.findChildByNik(child.nik);
      if (existing && existing.users_id !== profile.id_users) {
        addRowReview(
          report,
          'duplicateNiks',
          childRow.rowNumber,
          'NIK anak sudah dipakai anak lain; baris dilewati',
          maskNik(child.nik),
        );
        report.counts.children.review += 1;
        return null;
      }
    }

    if (!existing) {
      existing = await store.findChildByParentIdentity(
        profile.id_users,
        child.name,
        child.birth,
      );
    }

    if (existing
        && child.nik
        && existing.nik === child.nik
        && (normalizeName(existing.name) !== normalizeName(child.name) || existing.birth !== child.birth)) {
      addRowReview(
        report,
        'duplicateNiks',
        childRow.rowNumber,
        'NIK sama tetapi nama/tanggal lahir berbeda dengan anak yang sudah ada; baris dilewati',
        maskNik(child.nik),
      );
      report.counts.children.review += 1;
      return null;
    }

    if (existing) {
      const patch = {};
      if (existing.validation_status !== 'verified') {
        patch.validation_status = 'verified';
        patch.verified_at = verifiedAt;
        patch.verification_note = 'import';
      }

      if (!existing.nik && child.nik) {
        patch.nik = child.nik;
      }

      for (const field of ['heightCm', 'weightKg', 'headCm', 'armCm', 'child_no']) {
        if (existing[field] == null && child[field] != null) {
          patch[field] = child[field];
        }
      }

      if (existing.validation_status === 'verified'
          && existing.nik
          && child.nik
          && existing.nik !== child.nik) {
        addRowReview(
          report,
          'duplicateNiks',
          childRow.rowNumber,
          'NIK berbeda dengan data anak yang sudah ada; NIK lama dipertahankan',
          maskNik(existing.nik),
        );
      }

      if (Object.keys(patch).length > 0) {
        existing = await store.updateChild(existing.id, patch);
        report.counts.children.updated += 1;
      } else {
        report.counts.children.skipped += 1;
      }

      registerChild(state, parent, child, existing);
      return existing;
    }

    const payload = {
      users_id: profile.id_users,
      name: child.name,
      nik: child.nik,
      gender: child.gender,
      birth: child.birth,
      heightCm: child.heightCm,
      weightKg: child.weightKg,
      headCm: child.headCm,
      armCm: child.armCm,
      child_no: child.childNo,
      status: child.status,
      validation_status: 'verified',
      verified_at: verifiedAt,
      verification_note: 'import',
    };

    if (child.createdAt) {
      payload.created_at = child.createdAt;
    }

    const created = await store.insertChild(payload);
    report.counts.children.created += 1;
    registerChild(state, parent, child, created);
    return created;
  } catch (error) {
    report.counts.children.failed += 1;
    addError(
      report,
      'child',
      childRow.rowNumber,
      error.message,
      `${maskName(child.name)} ${maskNik(child.nik)}`,
    );
    return null;
  }
}

async function resolveMeasurementChild(row, store, state) {
  if (row.childId) {
    const cached = state.byChildId.get(String(row.childId));
    if (cached) {
      return cached;
    }

    const found = await store.findChildById(row.childId);
    if (found) {
      rememberExistingChild(state, found, row.parentEmail, row.parentNik);
      return found;
    }
  }

  if (row.childNik) {
    const cached = state.byNik.get(row.childNik);
    if (cached) {
      return cached;
    }

    const found = await store.findChildByNik(row.childNik);
    if (found) {
      rememberExistingChild(state, found, row.parentEmail, row.parentNik);
      return found;
    }
  }

  if (row.childName && row.childBirth) {
    if (row.parentEmail) {
      const key = `${row.parentEmail.toLowerCase()}|${normalizeName(row.childName)}|${row.childBirth}`;
      const cached = state.byParentEmail.get(key);
      if (cached) {
        return cached;
      }

      const parent = await store.findUserByEmail(row.parentEmail);
      if (parent) {
        const found = await store.findChildByParentIdentity(
          parent.id_users,
          row.childName,
          row.childBirth,
        );
        if (found) {
          rememberExistingChild(state, found, row.parentEmail, row.parentNik);
          return found;
        }
      }
    }

    if (row.parentNik) {
      const key = `${row.parentNik}|${normalizeName(row.childName)}|${row.childBirth}`;
      const cached = state.byParentNik.get(key);
      if (cached) {
        return cached;
      }

      const parent = await store.findUserByNik(row.parentNik);
      if (parent) {
        const found = await store.findChildByParentIdentity(
          parent.id_users,
          row.childName,
          row.childBirth,
        );
        if (found) {
          rememberExistingChild(state, found, row.parentEmail, row.parentNik);
          return found;
        }
      }
    }
  }

  return null;
}

function isNewerMeasurement(candidate, previous) {
  if (candidate.sortTimestamp && previous.row.sortTimestamp) {
    const candidateTime = Date.parse(candidate.sortTimestamp);
    const previousTime = Date.parse(previous.row.sortTimestamp);
    if (candidateTime !== previousTime) {
      return candidateTime > previousTime;
    }
  } else if (candidate.sortTimestamp) {
    return true;
  } else if (previous.row.sortTimestamp) {
    return false;
  }

  return candidate.rowNumber >= previous.row.rowNumber;
}

async function prepareMeasurements(measurementRows, store, report, state) {
  const candidates = new Map();

  for (let index = 0; index < measurementRows.length; index += 1) {
    const row = measurementRows[index];
    if (row.skip) {
      report.counts.measurements.review += 1;
      continue;
    }

    let child = null;
    try {
      child = await resolveMeasurementChild(row, store, state);
    } catch (error) {
      report.counts.measurements.failed += 1;
      addError(report, 'measurement-resolve', row.rowNumber, error.message, maskName(row.childName));
      continue;
    }

    if (!child) {
      report.counts.measurements.review += 1;
      addReview(report, 'orphanMeasurements', {
        row: row.rowNumber,
        ref: `${maskName(row.childName)} ${maskNik(row.childNik)}`,
        message: `Anak tidak ditemukan untuk pengukuran tanggal ${row.measureDate}`,
      });
      continue;
    }

    const key = `${child.id}|${row.measureDate}`;
    const previous = candidates.get(key);
    if (!previous) {
      candidates.set(key, { child, row });
      continue;
    }

    if (isNewerMeasurement(row, previous)) {
      addReview(report, 'skippedDuplicates', {
        row: previous.row.rowNumber,
        message: `Pengukuran tanggal ${row.measureDate} digantikan baris ${row.rowNumber} karena data lebih baru`,
      });
      candidates.set(key, { child, row });
    } else {
      addReview(report, 'skippedDuplicates', {
        row: row.rowNumber,
        message: `Pengukuran tanggal ${row.measureDate} duplikat; memakai baris ${previous.row.rowNumber}`,
      });
    }

    report.counts.measurements.skippedDuplicate += 1;
  }

  return [...candidates.values()];
}

async function insertMeasurements(candidates, store, report, batchSize) {
  for (const batch of chunks(candidates, batchSize)) {
    for (const { child, row } of batch) {
      try {
        const existing = await store.findMeasurement(child.id, row.measureDate);
        if (existing) {
          report.counts.measurements.skippedExisting += 1;
          continue;
        }

        const payload = {
          children_id: child.id,
          measured_at: row.measureDate,
          measure_date: row.measureDate,
          heightCm: row.heightCm,
          weightKg: row.weightKg,
          headCm: row.headCm,
          armCm: row.armCm,
          source: 'migration',
          device_id: null,
          measured_by: null,
        };

        if (row.createdAt) {
          payload.created_at = row.createdAt;
        }

        await store.insertMeasurement(payload);
        report.counts.measurements.created += 1;
      } catch (error) {
        if (isUniqueViolation(error)) {
          report.counts.measurements.skippedExisting += 1;
          continue;
        }

        report.counts.measurements.failed += 1;
        addError(
          report,
          'measurement',
          row.rowNumber,
          error.message,
          `${maskName(row.childName)} ${maskNik(row.childNik)}`,
        );
      }
    }
  }
}

async function readTotals(store) {
  return {
    users: await store.countRows('users'),
    children: await store.countRows('children'),
    measurements: await store.countRows('measurements'),
  };
}

function createStore(config, options) {
  if (config.dryRun) {
    return new MemoryStore();
  }

  if (options.store) {
    return options.store;
  }

  if (options.supabase) {
    return new SupabaseStore(options.supabase);
  }

  const { createClient } = require('@supabase/supabase-js');
  const client = createClient(config.supabaseUrl, config.serviceRoleKey, {
    auth: {
      autoRefreshToken: false,
      persistSession: false,
    },
  });

  return new SupabaseStore(client);
}

async function runImport(options = {}) {
  const logger = options.logger ?? console;
  let config;

  try {
    config = resolveConfig(options);
  } catch (error) {
    logger.error(`Konfigurasi import gagal: ${error.message}`);
    return {
      config: null,
      exitCode: error.exitCode ?? 2,
      report: null,
      reportPaths: null,
    };
  }

  const startedAt = new Date();
  const report = createReport({
    mode: config.dryRun ? 'dry-run' : 'live',
    target: config.target,
    startedAt,
    familyFile: config.familyFile,
    measurementsFile: config.measurementsFile,
  });
  const verifiedAt = new Date().toISOString();
  const state = {
    byChildId: new Map(),
    byNik: new Map(),
    byParentEmail: new Map(),
    byParentNik: new Map(),
  };

  logger.log(`Import data ${config.dryRun ? 'DRY RUN' : 'LIVE'} -> ${config.target}`);
  logger.log(`CSV utama: ${config.familyFile}`);
  if (config.measurementsFile) {
    logger.log(`CSV pengukuran: ${config.measurementsFile}`);
  }

  try {
    const familyRows = await readCsv(config.familyFile);
    report.counts.rows.family = familyRows.length;

    if (familyRows.length === 0) {
      throw new Error('CSV utama tidak memiliki baris data');
    }

    let measurementRows = [];
    if (config.measurementsFile) {
      measurementRows = await readCsv(config.measurementsFile);
      report.counts.rows.measurements = measurementRows.length;
    }

    if (config.dryRun) {
      addNote(report, 'Dry run tidak menulis data dan tidak mendeteksi baris yang sudah ada di database.');
    }

    if (config.authMode === 'random' && !config.dryRun) {
      addNote(report, 'Akun baru memakai password acak. Password tidak dicatat; reset password sebelum akun digunakan.');
    }

    if (!config.measurementsFile) {
      addNote(report, 'CSV pengukuran tidak ditemukan. Riwayat pengukuran tidak diimpor; data antropometri di children tidak disalin otomatis.');
    }

    const today = formatDateInWita(new Date());
    const groups = normalizeFamilyRows(familyRows, report, today);
    const normalizedMeasurements = normalizeMeasurementRows(measurementRows, report, today);
    const store = createStore(config, options);

    if (!config.dryRun) {
      report.totals.before = await readTotals(store);
    }

    let processedGroups = 0;
    for (const batch of chunks(groups, config.batchSize)) {
      for (const group of batch) {
        const profile = await ensureParentProfile(group, store, report, config);
        if (profile) {
          for (const childRow of group.rows) {
            await ensureChild(group.parent, childRow, profile, store, report, state, verifiedAt);
          }
        } else {
          for (const childRow of group.rows) {
            if (childRow.action === 'review') {
              report.counts.children.review += 1;
            } else if (childRow.action === 'skip-duplicate') {
              report.counts.children.skipped += 1;
            } else {
              report.counts.children.failed += 1;
            }
          }
        }

        processedGroups += 1;
        if (config.verbose) {
          logger.log(`[utama] ${processedGroups}/${groups.length} orang tua ${maskName(group.parent.name)}`);
        }
      }

      logger.log(`[utama] ${processedGroups}/${groups.length} baris orang tua diproses`);
    }

    const candidates = await prepareMeasurements(
      normalizedMeasurements,
      store,
      report,
      state,
    );
    await insertMeasurements(candidates, store, report, config.batchSize);

    if (!config.dryRun) {
      report.totals.after = await readTotals(store);
    }
  } catch (error) {
    report.fatal = {
      message: error.message,
      code: error.code ?? null,
    };
  }

  finalized(report, new Date());
  let reportPaths = null;

  if (config.writeReport) {
    try {
      reportPaths = await writeReport(report, config.reportDir);
    } catch (error) {
      logger.error(`Gagal menulis laporan: ${error.message}`);
      report.errors.push({
        row: null,
        stage: 'report',
        message: `Gagal menulis laporan: ${error.message}`,
        ref: null,
      });
      report.status = 'GAGAL';
    }
  }

  printSummary(report, logger);
  if (reportPaths) {
    logger.log(`Laporan JSON  : ${reportPaths.jsonPath}`);
    logger.log(`Laporan MD    : ${reportPaths.markdownPath}`);
  }

  return {
    config,
    exitCode: report.fatal || report.errors.length > 0 ? 1 : 0,
    report,
    reportPaths,
  };
}

module.exports = {
  ConfigError,
  normalizeFamilyRows,
  normalizeMeasurementRows,
  resolveConfig,
  runImport,
};
