# Security policy

## Supported versions

Only the latest commit on `main` receives security fixes.

## Reporting a vulnerability

Please do **not** open a public issue for a security problem. Use GitHub's private reporting instead: on the
repository page, open the **Security** tab and choose **Report a vulnerability**. If that option is not available,
open an issue that only asks for a private contact channel, without any details of the problem.

Include what you found, how to reproduce it, and which commit or version you tested.

## What the project already does

- **Gemini keys** are sent by the caller in the `X-Gemini-Key` header, forwarded in `x-goog-api-key`, and are never
  stored, logged or echoed in error messages (only the upstream status code is returned).
- **Request validation** limits every input's length and format. The Gemini `model` is restricted to
  `[A-Za-z0-9._-]` because it becomes part of an upstream URL.
- **Rate limit** per client IP (60 requests per minute by default).
- **Production image** runs as a non-root user, PostgreSQL is not published outside the Docker network, and Swagger is
  disabled in the `prod` profile.
- **No secrets in the repository.** `.env` and `data/` are in `.gitignore`; `.env.example` holds placeholders only.

## Things to know when you self-host

- The API is public and has no login by design. If you expose it on the internet, keep the rate limit on, and put
  it behind HTTPS (the provided Caddy setup does this).
- Translation and audio call unofficial third-party endpoints; see [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md).
- Set a strong `DB_PASSWORD` in `.env`.
