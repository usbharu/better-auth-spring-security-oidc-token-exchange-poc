"use client";

import { FormEvent, useState } from "react";

import { fetchLoginOptions, loginToIdp, WorkspaceOption } from "@/lib/idp-client";

type Step = "email" | "password";

export function IdpLoginForm({ continueUrl }: { continueUrl: string }) {
  const [step, setStep] = useState<Step>("email");
  const [email, setEmail] = useState("alice@example.com");
  const [password, setPassword] = useState("password");
  const [workspaces, setWorkspaces] = useState<WorkspaceOption[]>([]);
  const [tenantSlug, setTenantSlug] = useState("example");
  const [error, setError] = useState<string | null>(null);
  const [isPending, setIsPending] = useState(false);

  async function submitEmail(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setIsPending(true);

    try {
      const options = await fetchLoginOptions(email);
      if (options.workspaces.length === 0) {
        setError("No workspace was found for that email domain.");
        return;
      }

      setWorkspaces(options.workspaces);
      setTenantSlug(options.workspaces[0].slug);
      setStep("password");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Failed to load workspace options.");
    } finally {
      setIsPending(false);
    }
  }

  async function submitPassword(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setIsPending(true);

    try {
      await loginToIdp({ email, password, tenantSlug });
      window.location.assign(continueUrl);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Sign in failed.");
      setIsPending(false);
    }
  }

  if (step === "password") {
    return (
      <form className="stack" onSubmit={submitPassword}>
        <label className="field">
          <span>Email</span>
          <input value={email} readOnly />
        </label>
        <label className="field">
          <span>Workspace</span>
          <select value={tenantSlug} onChange={(event) => setTenantSlug(event.target.value)}>
            {workspaces.map((workspace) => (
              <option key={workspace.slug} value={workspace.slug}>
                {workspace.name}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          <span>Password</span>
          <input
            autoComplete="current-password"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
        </label>
        <div className="row">
          <button className="button secondary" type="button" onClick={() => setStep("email")}>
            Back
          </button>
          <button className="button" type="submit" disabled={isPending}>
            {isPending ? "Signing in..." : "Sign in"}
          </button>
        </div>
        {error ? <p className="text error">{error}</p> : null}
      </form>
    );
  }

  return (
    <form className="stack" onSubmit={submitEmail}>
      <label className="field">
        <span>Email</span>
        <input
          autoComplete="email"
          inputMode="email"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
        />
      </label>
      <button className="button" type="submit" disabled={isPending}>
        {isPending ? "Checking..." : "Continue"}
      </button>
      {error ? <p className="text error">{error}</p> : null}
    </form>
  );
}
