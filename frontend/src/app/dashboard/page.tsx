import { auth } from "@/lib/auth";
import { headers } from "next/headers";
import { redirect } from "next/navigation";

import { SignOutButton } from "@/components/sign-out-button";

export default async function DashboardPage() {
  const session = await auth.api.getSession({
    headers: await headers(),
  });

  if (!session) {
    redirect("/sign-in");
  }

  const tenantUser = session.user as typeof session.user & {
    tenantId?: string | null;
    tenantSlug?: string | null;
    tenantRoles?: string | null;
  };
  const tenantRoles = tenantUser.tenantRoles
    ?.split(",")
    .map((role) => role.trim())
    .filter(Boolean);
  const hasTenantProjection =
    Boolean(tenantUser.tenantId) &&
    Boolean(tenantUser.tenantSlug) &&
    Boolean(tenantRoles?.length);

  return (
    <main className="page stack">
      <div className="row">
        <div className="stack">
          <h1 className="title">Dashboard</h1>
          <p className="text">
            Spring IDP claims projected into the Better Auth session.
          </p>
        </div>
        <SignOutButton />
      </div>
      <section className="tenant-panel stack">
        <h2 className="section-title">Active tenant</h2>
        {hasTenantProjection ? (
          <dl className="claim-grid">
            <div>
              <dt>Tenant ID</dt>
              <dd>{tenantUser.tenantId}</dd>
            </div>
            <div>
              <dt>Tenant slug</dt>
              <dd>{tenantUser.tenantSlug}</dd>
            </div>
            <div>
              <dt>Tenant roles</dt>
              <dd>{tenantRoles?.join(", ")}</dd>
            </div>
          </dl>
        ) : (
          <p className="error">
            Active tenant claims are missing. Sign out and sign in again to
            refresh the Spring IDP projection.
          </p>
        )}
      </section>
      <pre className="session">{JSON.stringify(session, null, 2)}</pre>
    </main>
  );
}
