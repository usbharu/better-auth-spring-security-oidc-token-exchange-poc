"use client";

import { useState } from "react";

import { authClient } from "@/lib/auth-client";

export function SignInButton() {
  const [error, setError] = useState<string | null>(null);
  const [isPending, setIsPending] = useState(false);

  async function signIn() {
    setError(null);
    setIsPending(true);

    const result = await authClient.signIn.oauth2({
      providerId: "spring-idp",
      callbackURL: "/dashboard",
      errorCallbackURL: "/sign-in",
    });

    if (result.error) {
      setError(result.error.message ?? "OAuth sign-in failed.");
      setIsPending(false);
    }
  }

  return (
    <div className="stack">
      <button className="button" type="button" onClick={signIn} disabled={isPending}>
        {isPending ? "Redirecting..." : "Continue with Spring IDP"}
      </button>
      {error ? <p className="text error">{error}</p> : null}
    </div>
  );
}
