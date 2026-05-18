const serverEnvDefaults = {
  BETTER_AUTH_SECRET: "replace-with-at-least-32-random-characters",
  BETTER_AUTH_URL: "http://localhost:3000",
  SPRING_IDP_ISSUER: "http://localhost:8080",
  SPRING_IDP_CLIENT_ID: "better-auth-frontend",
  SPRING_IDP_CLIENT_SECRET: "change-me",
  RESOURCE_API_BASE_URL: "http://localhost:8080/mock-resource-api",
  RESOURCE_API_AUDIENCE: "first-party-resource",
} as const;

type ServerEnv = keyof typeof serverEnvDefaults;

export function serverEnv(name: ServerEnv): string {
  return process.env[name] ?? serverEnvDefaults[name];
}

export function trimTrailingSlash(value: string): string {
  return value.replace(/\/+$/, "");
}
