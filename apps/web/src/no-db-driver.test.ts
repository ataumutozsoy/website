import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';

// Forbidden dependency 1 (docs/architecture.md): the web app never talks to the database.
const DB_DRIVERS = [
  'pg',
  'postgres',
  '@neondatabase/serverless',
  '@vercel/postgres',
  'mysql',
  'mysql2',
  'sqlite3',
  'better-sqlite3',
  'mongodb',
  'knex',
  'kysely',
  'drizzle-orm',
  'typeorm',
  'sequelize',
  '@prisma/client',
];

describe('apps/web dependencies (AC-8, forbidden dependency 1)', () => {
  it('include no database driver or ORM', () => {
    const pkg = JSON.parse(readFileSync(new URL('../package.json', import.meta.url), 'utf8'));
    const deps = Object.keys({ ...pkg.dependencies, ...pkg.devDependencies });
    expect(deps.filter((d) => DB_DRIVERS.includes(d))).toEqual([]);
  });
});
