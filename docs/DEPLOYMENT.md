# Deployment

This guide runs the whole stack on one Linux server with Docker Compose: PostgreSQL, the API and Caddy, which gets
and renews the HTTPS certificate by itself. Everything below was run against the files in this repository.

## What you need

- A Linux server with **Docker** and the **Compose plugin** (`docker compose version` must work).
- A **domain** whose DNS A/AAAA record points to the server, with ports **80 and 443** open
  (Caddy needs both to get its certificate).
- Disk space: the downloads take about **290 MB** and the loaded PostgreSQL database about **1.6 GB**
  (measured with all datasets imported).
- On the machine that downloads the data: `curl`, `unzip`, `bzip2`, `gzip` and `tar`
  (`jq` is optional). Nothing else: the script checks them and says what is missing.

## 1. Get the code and configure it

```bash
git clone https://github.com/kurojs/tofu-api.git
cd tofu-api
cp .env.example .env
```

Edit `.env`:

| Variable | Required | Meaning |
|---|---|---|
| `DB_PASSWORD` | yes | Password of the PostgreSQL user `tofu`. Generate one with `openssl rand -base64 24` |
| `DOMAIN` | for HTTPS | Public domain served by Caddy. Leave `localhost` to test on your own machine (self-signed certificate) |
| `GOOGLE_TRANSLATE_KEY` | no | Key for Google's unofficial `translate-pa` endpoint. Empty is fine: translation then uses the keyless fallback |

`.env` is in `.gitignore`: never commit it.

## 2. Download the data

```bash
./scripts/download-data.sh
```

It fills `data/` with JMdict, KANJIDIC2, Kanjium, the Tatoeba files, the JLPT list and the KanjiVG stroke SVGs, and
checks each download before keeping it. Licences are in [DATA_SOURCES.md](DATA_SOURCES.md).

## 3. Start the stack

```bash
docker compose -f docker-compose.prod.yaml up -d --build
```

The first build downloads the Maven dependencies, so it takes a couple of minutes. When it finishes:

```bash
docker compose -f docker-compose.prod.yaml ps
```

`postgres` and `api` should be `healthy`. Only Caddy publishes ports (80 and 443); PostgreSQL is reachable only from
the other containers.

## 4. Load the dictionary (once)

```bash
docker compose -f docker-compose.prod.yaml --profile import run --rm importer
```

The importer loads JMdict, KANJIDIC2, the JLPT levels, Kanjium and Tatoeba, then exits with code 0. Tatoeba has about
6 million sentences, so this step is the slow one. Running it again truncates the tables and loads them again; the
result is the same.

## 5. Check it

```bash
curl https://your-domain/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}

curl -X POST https://your-domain/api/v1/search/words \
  -H 'Content-Type: application/json' \
  -d '{"query":"食べる","language":"English"}'
```

`https://your-domain/about` shows the data credits.

## Upgrading an existing Takoba deployment

This repository, its Compose project, image, database and role were renamed from `Takoba-Api` /
`takoba*` to `tofu-api` / `tofu*`. The new names are a **different Compose project**, so running
`up` on an existing folder creates an empty `tofu-prod_pgdata` volume next to the old one.

The database holds no user data: it is rebuilt from the files in `data/` by the importer, so the
simplest and safest upgrade is to re-import into the new stack:

```bash
git pull
docker compose -f docker-compose.prod.yaml up -d --build
docker compose -f docker-compose.prod.yaml --profile import run --rm importer
```

If you would rather keep the already-imported database, copy the old volume into the new project
name before starting it (the database inside is still named `takoba`, so also point the `api`
service at it, or rename the database and role to `tofu`):

```bash
docker volume create tofu-prod_pgdata
docker run --rm -v takoba-prod_pgdata:/from:ro -v tofu-prod_pgdata:/to alpine \
  sh -c 'cp -a /from/. /to/'
```

## Day-to-day

```bash
# Logs
docker compose -f docker-compose.prod.yaml logs -f api

# Update to a new version (no data reload needed unless the schema or importers changed)
git pull
docker compose -f docker-compose.prod.yaml up -d --build

# Stop everything (the database volume is kept)
docker compose -f docker-compose.prod.yaml down
```

Flyway applies new schema migrations automatically when the API starts.

### Backups

The API stores no user data: everything in the database comes from the downloaded datasets, so the importer can
rebuild it. If you still want a dump to skip the import time:

```bash
docker compose -f docker-compose.prod.yaml exec -T postgres pg_dump -U tofu tofu | gzip > tofu-backup.sql.gz
# restore into an empty database:
gunzip -c tofu-backup.sql.gz | docker compose -f docker-compose.prod.yaml exec -T postgres psql -U tofu tofu
```

### Changing a setting

Any property can be set as an environment variable of the `api` service in `docker-compose.prod.yaml`
(see the table in the [README](../README.md#configuration)). For example, to raise the rate limit to 120 requests
per minute per IP:

```yaml
  api:
    environment:
      TOFU_RATELIMIT_PERMINUTE: 120
```

## How it is put together

- The compose file has its own project name (`tofu-prod`), so its containers and volumes never mix with the
  development database of `docker-compose.yaml`, even if both are used from the same folder.
- The `api` image runs as a non-root user, and its heap is sized from the container's memory limit.
- Tomcat honours `X-Forwarded-For` only when it comes from a proxy on a private network, which is Caddy on the Docker
  network (`server.forward-headers-strategy=native`). That is how the rate limit counts each real client IP
  separately instead of putting everyone in Caddy's bucket.
- The `prod` profile turns Swagger off. The API description is committed as [`openapi.json`](openapi.json).

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| `DB_PASSWORD` error when running compose | `.env` is missing or `DB_PASSWORD` is empty |
| `api` stays `unhealthy` | Read `docker compose -f docker-compose.prod.yaml logs api`; the usual cause is a wrong database password after changing `DB_PASSWORD` on an existing volume (the volume keeps the first password) |
| Caddy cannot get a certificate | The domain's DNS does not point to this server, or port 80/443 is blocked |
| `Required data file not found` in the importer | `data/` is empty: run `./scripts/download-data.sh` first |
| Stroke diagrams return 404 | `data/kanjivg/` is missing or empty (the `api` container mounts `./data` read-only) |
| `429 Too Many Requests` | The per-IP rate limit; the response carries a `Retry-After` header |
