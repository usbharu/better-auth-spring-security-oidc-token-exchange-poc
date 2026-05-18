import { IdpLoginForm } from "@/components/idp-login-form";

type IdpLoginPageProps = {
  searchParams: Promise<{
    continue?: string;
  }>;
};

export default async function IdpLoginPage({ searchParams }: IdpLoginPageProps) {
  const params = await searchParams;

  return (
    <main className="page">
      <section className="auth-panel stack">
        <div className="stack">
          <h1 className="title">Workspace sign in</h1>
          <p className="text">メールアドレスから workspace を確認して IDP にログインします。</p>
        </div>
        <IdpLoginForm continueUrl={params.continue ?? "http://localhost:8080/oauth2/authorize"} />
      </section>
    </main>
  );
}
