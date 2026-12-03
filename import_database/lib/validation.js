'use strict';

const WITA_TIME_ZONE = 'Asia/Makassar';

const ANTHROPOMETRY_RANGES = Object.freeze({
  weightKg: { min: 0.5, max: 50, label: 'Berat badan' },
  heightCm: { min: 20, max: 150, label: 'Tinggi badan' },
  headCm: { min: 20, max: 60, label: 'Lingkar kepala' },
  armCm: { min: 5, max: 30, label: 'Lingkar lengan' },
});

const ISO_DATE_PATTERN = /^(\d{4})-(\d{1,2})-(\d{1,2})$/;
const LOCAL_DATE_PATTERN = /^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$/;
const TIMEZONE_PATTERN = /(?:z|[+-]\d{2}:?\d{2})$/i;

function clean(value) {
  if (value === undefined || value === null) {
    return '';
  }

  return String(value).replace(/\u00a0/g, ' ').trim();
}

function firstPresent(...values) {
  for (const value of values) {
    const cleaned = clean(value);
    if (cleaned) {
      return cleaned;
    }
  }

  return '';
}

function parseBoolean(value, fallback = false) {
  const cleaned = clean(value).toLowerCase();
  if (!cleaned) {
    return fallback;
  }

  if (['1', 'true', 'yes', 'y', 'on'].includes(cleaned)) {
    return true;
  }

  if (['0', 'false', 'no', 'n', 'off'].includes(cleaned)) {
    return false;
  }

  return fallback;
}

function parsePositiveInteger(value, fallback) {
  const parsed = Number.parseInt(clean(value), 10);
  if (!Number.isFinite(parsed) || parsed < 1) {
    return fallback;
  }

  return parsed;
}

function digitsOnly(value) {
  return clean(value).replace(/\D/g, '');
}

function normalizeNik(value) {
  const digits = digitsOnly(value);
  if (!digits) {
    return {
      value: null,
      valid: true,
      empty: true,
      reason: null,
    };
  }

  if (digits.length !== 16) {
    return {
      value: null,
      valid: false,
      empty: false,
      reason: `NIK harus 16 digit, ditemukan ${digits.length}`,
    };
  }

  return {
    value: digits,
    valid: true,
    empty: false,
    reason: null,
  };
}

function normalizeGender(value) {
  const cleaned = clean(value).toLowerCase();
  if (!cleaned) {
    return {
      value: null,
      valid: false,
      reason: 'Jenis kelamin kosong',
    };
  }

  if (['l', 'lk', 'laki-laki', 'laki laki', 'male', 'm'].includes(cleaned)) {
    return { value: 'L', valid: true, reason: null };
  }

  if (['p', 'pr', 'perempuan', 'female', 'f'].includes(cleaned)) {
    return { value: 'P', valid: true, reason: null };
  }

  return {
    value: null,
    valid: false,
    reason: `Jenis kelamin tidak dikenal: ${cleaned}`,
  };
}

function normalizeName(value) {
  return clean(value)
    .normalize('NFKD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/\s+/g, ' ')
    .toLowerCase();
}

function isValidDateParts(year, month, day) {
  if (month < 1 || month > 12 || day < 1 || day > 31) {
    return false;
  }

  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year
    && date.getUTCMonth() === month - 1
    && date.getUTCDate() === day;
}

function formatIsoDate(year, month, day) {
  return [
    String(year).padStart(4, '0'),
    String(month).padStart(2, '0'),
    String(day).padStart(2, '0'),
  ].join('-');
}

function parseDateOnly(value) {
  const cleaned = clean(value);
  if (!cleaned) {
    return null;
  }

  let match = ISO_DATE_PATTERN.exec(cleaned);
  if (match) {
    const year = Number.parseInt(match[1], 10);
    const month = Number.parseInt(match[2], 10);
    const day = Number.parseInt(match[3], 10);
    return isValidDateParts(year, month, day) ? formatIsoDate(year, month, day) : null;
  }

  match = LOCAL_DATE_PATTERN.exec(cleaned);
  if (match) {
    const day = Number.parseInt(match[1], 10);
    const month = Number.parseInt(match[2], 10);
    const year = Number.parseInt(match[3], 10);
    return isValidDateParts(year, month, day) ? formatIsoDate(year, month, day) : null;
  }

  return null;
}

function formatDateInWita(date) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: WITA_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).formatToParts(date);

  const values = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${values.year}-${values.month}-${values.day}`;
}

function excelSerialToDate(serial) {
  const value = Number.parseInt(serial, 10);
  if (!Number.isFinite(value) || value < 20000 || value > 80000) {
    return null;
  }

  const epoch = Date.UTC(1899, 11, 30);
  return new Date(epoch + (value * 24 * 60 * 60 * 1000));
}

function toWitaDate(value) {
  const cleaned = clean(value);
  if (!cleaned) {
    return null;
  }

  const dateOnly = parseDateOnly(cleaned);
  if (dateOnly) {
    return dateOnly;
  }

  const excelDate = excelSerialToDate(cleaned);
  if (excelDate) {
    return formatDateInWita(excelDate);
  }

  let normalized = cleaned.replace(' ', 'T');
  if (!TIMEZONE_PATTERN.test(normalized)) {
    normalized = `${normalized}+08:00`;
  }

  const parsed = new Date(normalized);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }

  return formatDateInWita(parsed);
}

function parseTimestamp(value) {
  const cleaned = clean(value);
  if (!cleaned) {
    return null;
  }

  const dateOnly = parseDateOnly(cleaned);
  if (dateOnly) {
    return new Date(`${dateOnly}T00:00:00+08:00`).toISOString();
  }

  const excelDate = excelSerialToDate(cleaned);
  if (excelDate) {
    return new Date(`${formatDateInWita(excelDate)}T00:00:00+08:00`).toISOString();
  }

  let normalized = cleaned.replace(' ', 'T');
  if (!TIMEZONE_PATTERN.test(normalized)) {
    normalized = `${normalized}+08:00`;
  }

  const parsed = new Date(normalized);
  if (Number.isNaN(parsed.getTime())) {
    return null;
  }

  return parsed.toISOString();
}

function formatWitaTimestamp(date) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone: WITA_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).formatToParts(date);

  const values = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  return `${values.year}${values.month}${values.day}-${values.hour}${values.minute}${values.second}`;
}

function parseNumber(value) {
  const cleaned = clean(value);
  if (!cleaned) {
    return null;
  }

  let normalized = cleaned.replace(/[^\d,.-]/g, '');
  if (!normalized) {
    return null;
  }

  if (normalized.includes(',') && normalized.includes('.')) {
    normalized = normalized.replace(/\./g, '').replace(',', '.');
  } else if (normalized.includes(',')) {
    normalized = normalized.replace(',', '.');
  }

  const parsed = Number(normalized);
  return Number.isFinite(parsed) ? parsed : null;
}

function validateAnthro(rawValues, options = {}) {
  const required = new Set(options.required ?? []);
  const values = {};
  const issues = [];

  for (const [field, range] of Object.entries(ANTHROPOMETRY_RANGES)) {
    const parsed = parseNumber(rawValues[field]);
    if (parsed === null) {
      values[field] = null;
      if (required.has(field)) {
        issues.push({
          field,
          code: 'required',
          message: `${range.label} wajib diisi`,
        });
      }
      continue;
    }

    if (parsed < range.min || parsed > range.max) {
      values[field] = null;
      issues.push({
        field,
        code: 'range',
        message: `${range.label} ${parsed} di luar rentang wajar ${range.min}-${range.max}`,
      });
      continue;
    }

    values[field] = parsed;
  }

  return { values, issues };
}

function maskName(value) {
  const cleaned = clean(value);
  if (!cleaned) {
    return '-';
  }

  const first = cleaned.charAt(0);
  return `${first}***`;
}

function maskNik(value) {
  const digits = digitsOnly(value);
  if (!digits) {
    return '-';
  }

  return `****${digits.slice(-4)}`;
}

function maskEmail(value) {
  const cleaned = clean(value);
  const at = cleaned.indexOf('@');
  if (at < 0) {
    return cleaned ? `${cleaned.slice(0, 2)}***` : '-';
  }

  const local = cleaned.slice(0, at);
  const domain = cleaned.slice(at + 1);
  return `${local.slice(0, 2)}***@${domain}`;
}

function maskPhone(value) {
  const digits = digitsOnly(value);
  if (!digits) {
    return '-';
  }

  return `****${digits.slice(-4)}`;
}

function slugifyEmailLocal(value) {
  const slug = clean(value)
    .normalize('NFKD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '.')
    .replace(/^\.+|\.+$/g, '')
    .slice(0, 64);

  return slug || 'parent';
}

function isValidEmail(value) {
  const cleaned = clean(value);
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleaned);
}

module.exports = {
  ANTHROPOMETRY_RANGES,
  WITA_TIME_ZONE,
  clean,
  digitsOnly,
  firstPresent,
  formatDateInWita,
  formatWitaTimestamp,
  isValidEmail,
  maskEmail,
  maskName,
  maskNik,
  maskPhone,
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
};
