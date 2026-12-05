# Contributing

Thanks for taking an interest. Bug reports, fixes and improvements are welcome.

## Setup

You need Java 25 and Docker. See the [Quick start](README.md#quick-start) to load the data, then:

```bash
./mvnw verify
```

The `*IT` tests start a real PostgreSQL with Testcontainers, so Docker must be running. They use the small excerpts
in `src/test/resources/sample-data`, not the full datasets.

## Before opening a pull request

- Keep it focused: one change per pull request, and say **what** changed and **why**.
- Add or update tests. Behaviour that is visible in the JSON (field names, validation messages, status codes) is
  covered by `ContractTest`, `RequestValidationTest` and the `*IT` classes.
- `./mvnw verify` must pass; the same command runs in CI.
- If you change the request or response format, update `docs/openapi.json` (run the app, then
  `curl localhost:8080/v3/api-docs | python3 -m json.tool --indent 2 > docs/openapi.json`) and the README examples.
- If you change the schema, add a new Flyway migration (`V3__...sql`); never edit `V1` or `V2` once released.
- Never commit `.env`, API keys or the `data/` folder.

## Commit messages

The history follows [Conventional Commits](https://www.conventionalcommits.org/): `type(scope): summary`, for
example `fix(search): keep exact matches first` or `docs(deployment): explain backups`.

## Code layout

Controllers only call their service; services call repositories or clients. The package overview is in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Data

The dictionary data has its own licences ([docs/DATA_SOURCES.md](docs/DATA_SOURCES.md)). Do not add full datasets to
the repository; test fixtures must stay as small excerpts.
