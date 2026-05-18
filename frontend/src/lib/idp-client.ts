"use client";

const idpApiUrl = process.env.NEXT_PUBLIC_IDP_API_URL ?? "http://localhost:8080";

export type WorkspaceOption = {
  slug: string;
  name: string;
  domain: string;
};

export type LoginOptionsResponse = {
  email: string;
  workspaces: WorkspaceOption[];
};

export async function fetchLoginOptions(email: string): Promise<LoginOptionsResponse> {
  const response = await fetch(`${idpApiUrl}/api/login/options?email=${encodeURIComponent(email)}`, {
    credentials: "include",
  });

  if (!response.ok) {
    throw new Error("Failed to load workspace options.");
  }

  return response.json();
}

export async function loginToIdp(input: {
  email: string;
  password: string;
  tenantSlug: string;
}): Promise<void> {
  const response = await fetch(`${idpApiUrl}/api/login`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    credentials: "include",
    body: JSON.stringify(input),
  });

  if (!response.ok) {
    throw new Error("Invalid email, password, or workspace.");
  }
}
