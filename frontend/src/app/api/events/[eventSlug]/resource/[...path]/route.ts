import { getEventAccessToken } from "@/lib/event-token-vault";
import { serverEnv, trimTrailingSlash } from "@/lib/env";
import { NextRequest, NextResponse } from "next/server";

export const runtime = "nodejs";

type RouteParams = {
  eventSlug: string;
  path?: string[];
};

const HOP_BY_HOP_HEADERS = new Set([
  "connection",
  "keep-alive",
  "proxy-authenticate",
  "proxy-authorization",
  "te",
  "trailer",
  "transfer-encoding",
  "upgrade",
]);

export async function GET(request: NextRequest, context: { params: Promise<RouteParams> }) {
  return proxyEventResource(request, await context.params);
}

export async function POST(request: NextRequest, context: { params: Promise<RouteParams> }) {
  return proxyEventResource(request, await context.params);
}

export async function PUT(request: NextRequest, context: { params: Promise<RouteParams> }) {
  return proxyEventResource(request, await context.params);
}

export async function PATCH(request: NextRequest, context: { params: Promise<RouteParams> }) {
  return proxyEventResource(request, await context.params);
}

export async function DELETE(request: NextRequest, context: { params: Promise<RouteParams> }) {
  return proxyEventResource(request, await context.params);
}

async function proxyEventResource(request: NextRequest, params: RouteParams) {
  if (!isSafePathSegment(params.eventSlug) || !params.path?.every(isSafePathSegment)) {
    return NextResponse.json({ error: "invalid_path" }, { status: 400 });
  }

  const tokenResult = await getEventAccessToken(request.headers, params.eventSlug);
  if ("error" in tokenResult) {
    return NextResponse.json({ error: tokenResult.error }, { status: 401 });
  }

  const targetUrl = buildResourceUrl(params, request.nextUrl.search);
  const upstreamResponse = await fetch(targetUrl, {
    method: request.method,
    headers: buildProxyHeaders(request.headers, tokenResult.token),
    body: shouldForwardBody(request.method) ? request.body : undefined,
    cache: "no-store",
    duplex: shouldForwardBody(request.method) ? "half" : undefined,
  } as RequestInit & { duplex?: "half" });

  return new NextResponse(upstreamResponse.body, {
    status: upstreamResponse.status,
    headers: buildResponseHeaders(upstreamResponse.headers),
  });
}

function buildResourceUrl(params: RouteParams, search: string) {
  const path = [
    "events",
    encodeURIComponent(params.eventSlug),
    ...(params.path ?? []).map(encodeURIComponent),
  ].join("/");

  return `${trimTrailingSlash(serverEnv("RESOURCE_API_BASE_URL"))}/${path}${search}`;
}

function buildProxyHeaders(sourceHeaders: Headers, token: string) {
  const headers = new Headers(sourceHeaders);
  headers.set("authorization", `Bearer ${token}`);
  headers.delete("cookie");
  headers.delete("host");
  headers.delete("content-length");

  for (const header of HOP_BY_HOP_HEADERS) {
    headers.delete(header);
  }

  return headers;
}

function buildResponseHeaders(sourceHeaders: Headers) {
  const headers = new Headers(sourceHeaders);
  headers.delete("set-cookie");

  for (const header of HOP_BY_HOP_HEADERS) {
    headers.delete(header);
  }

  return headers;
}

function isSafePathSegment(value: string) {
  return (
    value.length > 0 &&
    value !== "." &&
    value !== ".." &&
    !value.includes("/") &&
    !value.includes("\\")
  );
}

function shouldForwardBody(method: string) {
  return method !== "GET" && method !== "HEAD";
}
