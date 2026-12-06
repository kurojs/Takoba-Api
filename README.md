# Tofu API

[![CI](https://github.com/kurojs/tofu-api/actions/workflows/ci.yml/badge.svg)](https://github.com/kurojs/tofu-api/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Java 25](https://img.shields.io/badge/Java-25-orange)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4-6db33f)

> Live API: <https://api-tofu.kuuro.me>

A self-hosted **Japanese dictionary REST API**: words with pitch accent, kanji with stroke-order diagrams, example
sentences, furigana, plus translation, AI explanations and word audio. It is the backend of the Tofu extension and
replaces its dependency on `jotoba.de`, returning the same JSON shape so the extension only has to change its base
URL.

- **Own data, no third-party outage.** Dictionary data is loaded into PostgreSQL from open datasets (JMdict,
  KANJIDIC2, Tatoeba, KanjiVG, Kanjium), not fetched live.
- **Fast partial search.** PostgreSQL `pg_trgm` indexes, no search engine to run. Inflected text such as 食べました
  finds 食べる through Kuromoji.
- **Nine languages** for glosses and sentences, with English as the fallback.
- **One command to deploy:** Docker Compose with automatic HTTPS (see [Deployment](docs/DEPLOYMENT.md)).

## Quick start

Requirements: Java 25 and Docker.

```bash
# 1. Start PostgreSQL (Flyway creates the schema when the app starts)
docker compose up -d

# 2. Download the data files and load them (run once; about 1.6 GB of database)
./scripts/download-data.sh && ./mvnw spring-boot:run -Dspring-boot.run.profiles=import

# 3. Start the API on http://localhost:8080
./mvnw spring-boot:run
```

The `docker-compose.yaml` database is for development only (user `postgres`, password `password`). To run the
production stack with HTTPS, see [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

| URL | What |
|---|---|
| `/swagger-ui.html` | Interactive API documentation (disabled in the `prod` profile) |
| `/v3/api-docs` | OpenAPI description; a snapshot is committed as [`docs/openapi.json`](docs/openapi.json) |
| `/actuator/health` | Health check |
| `/about` | Credits of the data sources |

## Examples

Search a word (`no_english` is optional):

```bash
curl -X POST http://localhost:8080/api/v1/search/words \
  -H 'Content-Type: application/json' \
  -d '{"query":"食べる","language":"English"}'
```

```json
{
  "words": [
    {
      "reading": { "kana": "たべる", "kanji": "食べる" },
      "common": true,
      "pitch": [
        { "part": "た", "high": false },
        { "part": "べ", "high": true },
        { "part": "る", "high": false }
      ],
      "senses": [
        { "language": "English", "pos": "Ichidan verb; transitive verb", "glosses": ["to eat"] }
      ]
    }
  ]
}
```

The `pitch` segments mean: low, high, low, so たべる is pronounced たべ↓る. Kanji lookup:

```bash
curl -X POST http://localhost:8080/api/v1/search/kanji \
  -H 'Content-Type: application/json' -d '{"query":"水","language":"English"}'
```

```json
{
  "kanji": [
    {
      "literal": "水", "meanings": ["water"], "onyomi": ["スイ"], "kunyomi": ["みず", "みず-"],
      "jlpt": 5, "grade": 1, "stroke_count": 4, "frequency": 223, "radical": "水"
    }
  ]
}
```

Example sentences return the requested language in `translation` and always the English one in `eng` when it exists:

```json
{ "sentences": [ { "content": "食べる。", "translation": "Yo como.", "eng": "I will eat." } ] }
```

Furigana: `POST /api/v1/furigana` with `{"text":"お願いします"}` returns `{"furigana":"お願(ねが)いします"}`.
Stroke order: `GET /api/v1/kanji/水/strokes` returns the SVG.

Validation errors are `ProblemDetail` with an `errors` map per field:

```json
{ "detail": "Validation failed", "status": 400, "title": "Bad Request", "errors": { "query": "Query cannot be blank" } }
```

## Endpoints

All routes start with `/api/v1`.

| Method | Route | Body / params | Returns |
|---|---|---|---|
| POST | `/search/words` | `{query, language, no_english?}` | `{words: [...]}` |
| POST | `/search/kanji` | `{query, language}` | `{kanji: [...]}` |
| POST | `/search/sentences` | `{query, language, no_english?}` | `{sentences: [...]}` |
| GET | `/kanji/{literal}/strokes` | - | `image/svg+xml` (KanjiVG) |
| POST | `/furigana` | `{text}` | `{furigana: string \| null}` |
| POST | `/translate` | `{text, source, target}` | `{translation}` |
| POST | `/ai/explain` | `{query, model, language, customPrompt?}` + header `X-Gemini-Key` | `{markdown}` |
| GET | `/audio/word` | `?kanji=&kana=` | `audio/mpeg` or 404 |

`language` is the English name: `English`, `Spanish`, `German`, `French`, `Russian`, `Dutch`, `Swedish`,
`Hungarian` or `Slovenian`. Errors use `ProblemDetail`: `400` validation, `404` no SVG or audio, `429` rate limit
(with `Retry-After`), `502` an external service failed.

## Behaviour worth knowing

- **Rate limit:** 60 requests per minute per IP. `/actuator/health` is exempt. Behind a reverse proxy the real
  client IP comes from `X-Forwarded-For`, which Tomcat only honours from a private-network proxy.
- **Cache:** translations 24 h, audio 7 days, in memory (Caffeine). Failures are never cached.
- **Gemini key:** you send your own key in `X-Gemini-Key`. It is forwarded in the `x-goog-api-key` header, never
  stored and never logged. Errors carry only the upstream status code.
- **Timeouts:** every external call uses `tofu.http.timeout` (5 s) for connect and read.
- **No login:** the API is public and stateless (`SecurityConfig`); abuse is handled by the rate limit.
- **Unofficial services:** translation and audio use unofficial Google and JapanesePod101 endpoints that can change
  without notice. See [docs/DATA_SOURCES.md](docs/DATA_SOURCES.md).

## Configuration

Defaults are in `application.properties`. Any property can be set as an environment variable (`tofu.rate-limit.per-minute`
becomes `TOFU_RATELIMIT_PERMINUTE`). Values are validated at startup: an invalid one stops the app with a clear message.

| Property | Default | Meaning |
|---|---|---|
| `tofu.data-dir` | `./data` | Folder the importer reads and the stroke SVGs are served from |
| `tofu.rate-limit.per-minute` | `60` | Requests per minute per IP |
| `tofu.http.timeout` | `5s` | Connect and read timeout of external calls |
| `tofu.cache.translation-ttl` | `24h` | How long a translation stays cached |
| `tofu.cache.translation-max` | `10000` | Maximum cached translations |
| `tofu.cache.audio-max` | `5000` | Maximum cached audio clips |
| `tofu.limits.words` / `kanji` / `sentences` | `20` / `10` / `5` | Maximum results per search |
| `tofu.google-translate-key` | empty | Optional key for Google's `translate-pa`; empty uses the keyless fallback. In `prod` it comes from `GOOGLE_TRANSLATE_KEY` |

The `prod` profile also reads `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`.

## Tests

```bash
./mvnw verify
```

Unit tests need nothing else. The `*IT` tests start a real PostgreSQL with Testcontainers, so Docker must be running.
External clients are tested against `MockRestServiceServer`; no test calls Google, Gemini or JapanesePod101.

## Load test

[k6](https://k6.io/) script that sends 50 different word searches and fails if p95 is 200 ms or more. The default
rate limit would reject that traffic, so start the API with a higher limit first:

```bash
TOFU_RATELIMIT_PERMINUTE=100000 ./mvnw spring-boot:run
k6 run scripts/k6-search-words.js                              # another host: -e BASE_URL=https://your-domain
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md): components, packages, search flow, data model, import pipeline
- [Deployment](docs/DEPLOYMENT.md): production stack with Docker Compose and automatic HTTPS
- [Data sources and licences](docs/DATA_SOURCES.md)
- [Contributing](CONTRIBUTING.md) and [Security policy](SECURITY.md)

## Licence

Source code: [MIT](LICENSE). The dictionary data keeps the licences of its projects (JMdict and KANJIDIC2 from the
EDRDG, Tatoeba, KanjiVG, Kanjium, Tanos JLPT lists); see [NOTICE](NOTICE), the `/about` page and
[docs/DATA_SOURCES.md](docs/DATA_SOURCES.md).
