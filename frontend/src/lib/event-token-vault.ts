import { auth, authDatabase } from "@/lib/auth";
import { serverEnv, trimTrailingSlash } from "@/lib/env";

const ACCESS_TOKEN_TYPE = "urn:ietf:params:oauth:token-type:access_token";
const TOKEN_EXCHANGE_GRANT = "urn:ietf:params:oauth:grant-type:token-exchange";
const CACHE_SKEW_MS = 30_000;

type SessionUser = {
  id: string;
  tenantSlug?: string | null;
};

type AccountTokenRow = {
  accessToken: string | null;
};

type EventTokenCacheRow = {
  accessToken: string;
  expiresAt: string;
};

export async function getEventAccessToken(headers: Headers, eventSlug: string) {
  const session = await auth.api.getSession({ headers });
  if (!session) {
    return { error: "unauthorized" as const };
  }

  const user = session.user as SessionUser;
  if (!user.tenantSlug) {
    return { error: "tenant_missing" as const };
  }

  const audience = serverEnv("RESOURCE_API_AUDIENCE");
  const cachedToken = getCachedEventToken(user.id, user.tenantSlug, eventSlug, audience);
  if (cachedToken) {
    return { token: cachedToken };
  }

  const springAccessToken = getSpringAccessToken(user.id);
  if (!springAccessToken) {
    return { error: "spring_token_missing" as const };
  }

  const exchangedToken = await exchangeEventToken(springAccessToken, eventSlug, audience);
  if (!exchangedToken) {
    deleteCachedEventToken(user.id, user.tenantSlug, eventSlug, audience);
    return { error: "token_exchange_failed" as const };
  }

  cacheEventToken(user.id, user.tenantSlug, eventSlug, audience, exchangedToken.accessToken, exchangedToken.expiresAt);
  return { token: exchangedToken.accessToken };
}

function getSpringAccessToken(userId: string) {
  const row = authDatabase
    .prepare(
      `
      select accessToken
      from account
      where userId = ? and providerId = 'spring-idp'
      order by updatedAt desc
      limit 1
      `,
    )
    .get(userId) as AccountTokenRow | undefined;

  return row?.accessToken ?? null;
}

function getCachedEventToken(userId: string, tenantSlug: string, eventSlug: string, audience: string) {
  const row = authDatabase
    .prepare(
      `
      select accessToken, expiresAt
      from event_token_cache
      where userId = ? and tenantSlug = ? and eventSlug = ? and audience = ?
      `,
    )
    .get(userId, tenantSlug, eventSlug, audience) as EventTokenCacheRow | undefined;

  if (!row) {
    return null;
  }

  if (new Date(row.expiresAt).getTime() <= Date.now() + CACHE_SKEW_MS) {
    deleteCachedEventToken(userId, tenantSlug, eventSlug, audience);
    return null;
  }

  return row.accessToken;
}

function cacheEventToken(
  userId: string,
  tenantSlug: string,
  eventSlug: string,
  audience: string,
  accessToken: string,
  expiresAt: Date,
) {
  authDatabase
    .prepare(
      `
      insert into event_token_cache (userId, tenantSlug, eventSlug, audience, accessToken, expiresAt)
      values (?, ?, ?, ?, ?, ?)
      on conflict(userId, tenantSlug, eventSlug, audience)
      do update set accessToken = excluded.accessToken, expiresAt = excluded.expiresAt
      `,
    )
    .run(userId, tenantSlug, eventSlug, audience, accessToken, expiresAt.toISOString());
}

function deleteCachedEventToken(userId: string, tenantSlug: string, eventSlug: string, audience: string) {
  authDatabase
    .prepare(
      `
      delete from event_token_cache
      where userId = ? and tenantSlug = ? and eventSlug = ? and audience = ?
      `,
    )
    .run(userId, tenantSlug, eventSlug, audience);
}

async function exchangeEventToken(subjectToken: string, eventSlug: string, audience: string) {
  const body = new URLSearchParams({
    grant_type: TOKEN_EXCHANGE_GRANT,
    client_id: serverEnv("SPRING_IDP_CLIENT_ID"),
    client_secret: serverEnv("SPRING_IDP_CLIENT_SECRET"),
    subject_token: subjectToken,
    subject_token_type: ACCESS_TOKEN_TYPE,
    requested_token_type: ACCESS_TOKEN_TYPE,
    audience,
    event_slug: eventSlug,
  });

  const response = await fetch(`${trimTrailingSlash(serverEnv("SPRING_IDP_ISSUER"))}/oauth2/token`, {
    method: "POST",
    headers: {
      "content-type": "application/x-www-form-urlencoded",
    },
    body,
    cache: "no-store",
  });

  if (!response.ok) {
    return null;
  }

  const payload = (await response.json()) as {
    access_token?: string;
    expires_in?: number;
  };

  if (!payload.access_token) {
    return null;
  }

  const expiresInSeconds = payload.expires_in ?? 300;
  return {
    accessToken: payload.access_token,
    expiresAt: new Date(Date.now() + expiresInSeconds * 1000),
  };
}
