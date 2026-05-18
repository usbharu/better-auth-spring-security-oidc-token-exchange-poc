import { betterAuth } from "better-auth";
import { genericOAuth } from "better-auth/plugins";
import type { DatabaseSync as DatabaseSyncType } from "node:sqlite";

import { serverEnv, trimTrailingSlash } from "@/lib/env";

const { DatabaseSync } = process.getBuiltinModule(
  "node:sqlite",
) as typeof import("node:sqlite");
const issuer = trimTrailingSlash(serverEnv("SPRING_IDP_ISSUER"));
export const authDatabase = new DatabaseSync("auth.sqlite");

initializeAuthDatabase(authDatabase);

export const auth = betterAuth({
  secret: serverEnv("BETTER_AUTH_SECRET"),
  baseURL: trimTrailingSlash(serverEnv("BETTER_AUTH_URL")),
  database: authDatabase,
  user: {
    additionalFields: {
      tenantId: {
        type: "string",
        required: false,
        input: false,
      },
      tenantSlug: {
        type: "string",
        required: false,
        input: false,
      },
      tenantRoles: {
        type: "string",
        required: false,
        input: false,
      },
    },
  },
  session: {
    cookieCache: {
      enabled: false,
    },
  },
  advanced: {
    cookies: {
      session_data: {
        name: "better-auth.session_data_v2",
      },
    },
  },
  plugins: [
    genericOAuth({
      config: [
        {
          providerId: "spring-idp",
          clientId: serverEnv("SPRING_IDP_CLIENT_ID"),
          clientSecret: serverEnv("SPRING_IDP_CLIENT_SECRET"),
          discoveryUrl: `${issuer}/.well-known/openid-configuration`,
          issuer,
          scopes: ["openid", "profile", "email"],
          overrideUserInfo: true,
          mapProfileToUser: (profile) => ({
            id: String(profile.sub ?? profile.id),
            name: String(profile.name),
            email: String(profile.email),
            emailVerified: profile.email_verified === true,
            tenantId: stringOrUndefined(profile.tenant_id),
            tenantSlug: stringOrUndefined(profile.tenant_slug),
            tenantRoles: normalizeTenantRoles(profile.tenant_roles),
          }),
        },
      ],
    }),
  ],
});

export type Session = typeof auth.$Infer.Session;

function initializeAuthDatabase(db: DatabaseSyncType) {
  db.exec(`
    create table if not exists user (
      id text primary key not null,
      name text not null,
      email text not null unique,
      emailVerified integer not null,
      image text,
      tenantId text,
      tenantSlug text,
      tenantRoles text,
      createdAt date not null,
      updatedAt date not null
    );

    create table if not exists session (
      id text primary key not null,
      expiresAt date not null,
      token text not null unique,
      createdAt date not null,
      updatedAt date not null,
      ipAddress text,
      userAgent text,
      userId text not null references user(id) on delete cascade
    );

    create index if not exists session_userId_idx on session(userId);

    create table if not exists account (
      id text primary key not null,
      accountId text not null,
      providerId text not null,
      userId text not null references user(id) on delete cascade,
      accessToken text,
      refreshToken text,
      idToken text,
      accessTokenExpiresAt date,
      refreshTokenExpiresAt date,
      scope text,
      password text,
      createdAt date not null,
      updatedAt date not null
    );

    create index if not exists account_userId_idx on account(userId);

    create table if not exists verification (
      id text primary key not null,
      identifier text not null,
      value text not null,
      expiresAt date not null,
      createdAt date not null,
      updatedAt date not null
    );

    create index if not exists verification_identifier_idx on verification(identifier);

    create table if not exists event_token_cache (
      userId text not null,
      tenantSlug text not null,
      eventSlug text not null,
      audience text not null,
      accessToken text not null,
      expiresAt date not null,
      primary key (userId, tenantSlug, eventSlug, audience)
    );
  `);

  addColumnIfMissing(db, "user", "tenantId", "text");
  addColumnIfMissing(db, "user", "tenantSlug", "text");
  addColumnIfMissing(db, "user", "tenantRoles", "text");
}

function addColumnIfMissing(
  db: DatabaseSyncType,
  tableName: string,
  columnName: string,
  columnType: string,
) {
  const columns = db
    .prepare(`pragma table_info(${tableName})`)
    .all() as Array<{ name: string }>;

  if (!columns.some((column) => column.name === columnName)) {
    db.exec(`alter table ${tableName} add column ${columnName} ${columnType}`);
  }
}

function stringOrUndefined(value: unknown) {
  if (typeof value !== "string") {
    return undefined;
  }

  const trimmed = value.trim();
  return trimmed.length > 0 ? trimmed : undefined;
}

function normalizeTenantRoles(value: unknown) {
  if (Array.isArray(value)) {
    return value
      .filter((role): role is string => typeof role === "string")
      .map((role) => role.trim())
      .filter(Boolean)
      .join(",");
  }

  return stringOrUndefined(value);
}
