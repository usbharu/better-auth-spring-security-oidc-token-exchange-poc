"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";

import { authClient } from "@/lib/auth-client";

export function SignOutButton() {
  const router = useRouter();
  const [isPending, setIsPending] = useState(false);

  async function signOut() {
    setIsPending(true);

    await authClient.signOut({
      fetchOptions: {
        onSuccess: () => {
          router.push("/sign-in");
          router.refresh();
        },
      },
    });

    setIsPending(false);
  }

  return (
    <button className="button secondary" type="button" onClick={signOut} disabled={isPending}>
      {isPending ? "Signing out..." : "Sign out"}
    </button>
  );
}
