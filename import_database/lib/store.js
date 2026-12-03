'use strict';

const crypto = require('node:crypto');
const { normalizeName } = require('./validation');

function unwrap(response, context) {
  if (response.error) {
    const error = new Error(`${context}: ${response.error.message}`);
    error.code = response.error.code;
    error.details = response.error.details;
    error.hint = response.error.hint;
    throw error;
  }

  return response.data;
}

function isAlreadyRegistered(error) {
  const message = String(error?.message ?? '').toLowerCase();
  return message.includes('already been registered')
    || message.includes('already registered')
    || message.includes('user already exists')
    || error?.code === 'email_exists';
}

function isUniqueViolation(error) {
  return error?.code === '23505'
    || /duplicate key|unique constraint/i.test(String(error?.message ?? ''));
}

class SupabaseStore {
  constructor(client) {
    this.client = client;
    this.authUsersByEmail = null;
    this.childrenByParent = new Map();
    this.childrenByNik = new Map();
  }

  async countRows(table) {
    const response = await this.client
      .from(table)
      .select('*', { count: 'exact', head: true });

    if (response.error) {
      throw new Error(`Gagal menghitung ${table}: ${response.error.message}`);
    }

    return response.count ?? 0;
  }

  async findUserByEmail(email) {
    const response = await this.client
      .from('users')
      .select('id_users,email,name,role,nik')
      .eq('email', email)
      .limit(1);

    const rows = unwrap(response, 'Gagal membaca users berdasarkan email');
    return rows[0] ?? null;
  }

  async findUserByNik(nik) {
    const response = await this.client
      .from('users')
      .select('id_users,email,name,role,nik')
      .eq('nik', nik)
      .limit(1);

    const rows = unwrap(response, 'Gagal membaca users berdasarkan NIK');
    return rows[0] ?? null;
  }

  async listAuthUsers() {
    if (this.authUsersByEmail) {
      return this.authUsersByEmail;
    }

    const users = [];
    const perPage = 1000;
    let page = 1;

    while (true) {
      const response = await this.client.auth.admin.listUsers({ page, perPage });
      const data = unwrap(response, 'Gagal membaca daftar auth users');
      const batch = Array.isArray(data) ? data : (data?.users ?? []);
      users.push(...batch);

      if (batch.length < perPage) {
        break;
      }

      page += 1;
    }

    this.authUsersByEmail = new Map(
      users
        .filter((user) => user.email)
        .map((user) => [user.email.toLowerCase(), user]),
    );

    return this.authUsersByEmail;
  }

  async findAuthUserByEmail(email) {
    const users = await this.listAuthUsers();
    return users.get(email.toLowerCase()) ?? null;
  }

  async createAuthUser(email, options = {}) {
    const mode = options.mode ?? 'random';

    try {
      if (mode === 'invite') {
        const inviteOptions = {};
        if (process.env.IMPORT_INVITE_REDIRECT_TO) {
          inviteOptions.redirectTo = process.env.IMPORT_INVITE_REDIRECT_TO;
        }

        const response = await this.client.auth.admin.inviteUserByEmail(email, inviteOptions);
        const data = unwrap(response, 'Gagal mengundang auth user');
        const user = data?.user ?? data;
        this.cacheAuthUser(user);
        return user;
      }

      const password = crypto.randomBytes(32).toString('base64url');
      const response = await this.client.auth.admin.createUser({
        email,
        password,
        email_confirm: true,
        user_metadata: {
          imported: true,
          must_reset_password: true,
        },
      });

      const data = unwrap(response, 'Gagal membuat auth user');
      const user = data?.user ?? data;
      this.cacheAuthUser(user);
      return user;
    } catch (error) {
      if (isAlreadyRegistered(error)) {
        this.authUsersByEmail = null;
        const existing = await this.findAuthUserByEmail(email);
        if (existing) {
          return existing;
        }
      }

      throw error;
    }
  }

  cacheAuthUser(user) {
    if (!user?.email || !this.authUsersByEmail) {
      return;
    }

    this.authUsersByEmail.set(user.email.toLowerCase(), user);
  }

  async insertUser(payload) {
    const response = await this.client
      .from('users')
      .insert(payload)
      .select('id_users,email,name,role')
      .single();

    return unwrap(response, 'Gagal membuat profil orang tua');
  }

  async getChildrenForParent(parentId) {
    if (this.childrenByParent.has(parentId)) {
      return this.childrenByParent.get(parentId);
    }

    const response = await this.client
      .from('children')
      .select('*')
      .eq('users_id', parentId);

    const rows = unwrap(response, 'Gagal membaca children');
    this.childrenByParent.set(parentId, rows);
    for (const row of rows) {
      if (row.nik) {
        this.childrenByNik.set(row.nik, row);
      }
    }

    return rows;
  }

  async findChildById(id) {
    const response = await this.client
      .from('children')
      .select('*')
      .eq('id', id)
      .limit(1);

    const rows = unwrap(response, `Gagal membaca child id ${id}`);
    const row = rows[0] ?? null;
    if (row?.nik) {
      this.childrenByNik.set(row.nik, row);
    }

    return row;
  }

  async findChildByNik(nik) {
    if (!nik) {
      return null;
    }

    if (this.childrenByNik.has(nik)) {
      return this.childrenByNik.get(nik);
    }

    const response = await this.client
      .from('children')
      .select('*')
      .eq('nik', nik)
      .limit(1);

    const rows = unwrap(response, 'Gagal membaca child berdasarkan NIK');
    const row = rows[0] ?? null;
    if (row) {
      this.childrenByNik.set(nik, row);
    }

    return row;
  }

  async findChildByParentIdentity(parentId, name, birth) {
    const rows = await this.getChildrenForParent(parentId);
    const normalized = normalizeName(name);
    return rows.find(
      (row) => row.birth === birth && normalizeName(row.name) === normalized,
    ) ?? null;
  }

  async insertChild(payload) {
    const response = await this.client
      .from('children')
      .insert(payload)
      .select('*')
      .single();

    const row = unwrap(response, 'Gagal membuat child');
    this.childrenByParent.delete(payload.users_id);
    if (row.nik) {
      this.childrenByNik.set(row.nik, row);
    }

    return row;
  }

  async updateChild(id, payload) {
    const response = await this.client
      .from('children')
      .update(payload)
      .eq('id', id)
      .select('*')
      .single();

    const row = unwrap(response, `Gagal memperbarui child ${id}`);
    this.childrenByParent.clear();
    if (row.nik) {
      this.childrenByNik.set(row.nik, row);
    }
    return row;
  }

  async findMeasurement(childId, measureDate) {
    const response = await this.client
      .from('measurements')
      .select('*')
      .eq('children_id', childId)
      .eq('measure_date', measureDate)
      .limit(1);

    const rows = unwrap(response, 'Gagal membaca measurements');
    return rows[0] ?? null;
  }

  async insertMeasurement(payload) {
    const response = await this.client
      .from('measurements')
      .insert(payload)
      .select('*')
      .single();

    return unwrap(response, `Gagal membuat measurement ${payload.measure_date}`);
  }
}

class MemoryStore {
  constructor() {
    this.users = [];
    this.authUsers = [];
    this.children = [];
    this.measurements = [];
    this.nextChildId = 1;
    this.nextMeasurementId = 1;
  }

  async countRows(table) {
    return this[table].length;
  }

  async findUserByEmail(email) {
    return this.users.find((user) => user.email === email) ?? null;
  }

  async findUserByNik(nik) {
    return this.users.find((user) => user.nik === nik) ?? null;
  }

  async findAuthUserByEmail(email) {
    return this.authUsers.find((user) => user.email === email) ?? null;
  }

  async createAuthUser(email) {
    const existing = await this.findAuthUserByEmail(email);
    if (existing) {
      return existing;
    }

    const user = { id: crypto.randomUUID(), email };
    this.authUsers.push(user);
    return user;
  }

  async insertUser(payload) {
    if (this.users.some((user) => user.id_users === payload.id_users)) {
      const error = new Error('duplicate key users_pkey');
      error.code = '23505';
      throw error;
    }

    const row = {
      ...payload,
      created_at: payload.created_at ?? new Date().toISOString(),
    };
    this.users.push(row);
    return row;
  }

  async findChildById(id) {
    return this.children.find((child) => child.id === id) ?? null;
  }

  async findChildByNik(nik) {
    if (!nik) {
      return null;
    }

    return this.children.find((child) => child.nik === nik) ?? null;
  }

  async findChildByParentIdentity(parentId, name, birth) {
    const normalized = normalizeName(name);
    return this.children.find(
      (child) => child.users_id === parentId
        && child.birth === birth
        && normalizeName(child.name) === normalized,
    ) ?? null;
  }

  async insertChild(payload) {
    const row = {
      ...payload,
      id: this.nextChildId,
      created_at: payload.created_at ?? new Date().toISOString(),
    };
    this.nextChildId += 1;
    this.children.push(row);
    return row;
  }

  async updateChild(id, payload) {
    const index = this.children.findIndex((child) => child.id === id);
    if (index < 0) {
      throw new Error(`Child ${id} tidak ditemukan`);
    }

    this.children[index] = { ...this.children[index], ...payload };
    return this.children[index];
  }

  async findMeasurement(childId, measureDate) {
    return this.measurements.find(
      (measurement) => measurement.children_id === childId
        && measurement.measure_date === measureDate,
    ) ?? null;
  }

  async insertMeasurement(payload) {
    if (await this.findMeasurement(payload.children_id, payload.measure_date)) {
      const error = new Error('duplicate key measurements_children_measure_date_unique');
      error.code = '23505';
      throw error;
    }

    const row = {
      ...payload,
      id: this.nextMeasurementId,
      created_at: payload.created_at ?? new Date().toISOString(),
    };
    this.nextMeasurementId += 1;
    this.measurements.push(row);
    return row;
  }
}

module.exports = {
  MemoryStore,
  SupabaseStore,
  isUniqueViolation,
};
