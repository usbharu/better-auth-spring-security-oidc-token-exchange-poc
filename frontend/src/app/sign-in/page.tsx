import { SignInButton } from "@/components/sign-in-button";

export default function SignInPage() {
  return (
    <main className="page">
      <section className="auth-panel stack">
        <div className="stack">
          <h1 className="title">Sign in</h1>
          <p className="text">Spring Boot IDP を使って Better Auth にサインインします。</p>
        </div>
        <SignInButton />
      </section>
    </main>
  );
}
