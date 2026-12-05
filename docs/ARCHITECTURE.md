# Architecture

Takoba API is a single Spring Boot application backed by PostgreSQL. There is no search engine, message queue or
second service: the dictionary fits in one database and PostgreSQL's `pg_trgm` extension handles partial text search.

```mermaid
flowchart LR
    ext["Takoba extension<br/>(or any HTTP client)"] -->|HTTPS + JSON| caddy["Caddy<br/>automatic HTTPS"]
    caddy --> api

    subgraph api["Spring Boot API (Java 25)"]
        direction TB
        rl["RateLimitFilter"] --> ctrl["controller/"]
        ctrl --> svc["service/"]
        svc --> repo["repository/"]
        svc --> client["service/client/"]
        svc --> svg["data/kanjivg/*.svg"]
    end

    repo --> pg[("PostgreSQL 16<br/>+ pg_trgm")]
    client --> g["Google Translate"]
    client --> gem["Gemini API"]
    client --> pod["JapanesePod101"]
    imp["importer<br/>(profile 'import')"] --> pg
    files["data/<br/>JMdict, KANJIDIC2, Kanjium,<br/>Tatoeba, JLPT, KanjiVG"] --> imp
```

## Packages

Base package `com.takoba.api`.

| Package | Contains |
|---|---|
| `config` | `AppProperties` (validated settings), `CacheConfig`, `HttpClientConfig`, `RateLimitFilter`, `SecurityConfig`, `WebConfig`, `ApiExceptionHandler` |
| `controller` | One controller per feature; each only calls its service |
| `dto.request`, `dto.response` | Java records. Their JSON shape is the public contract |
| `model` | JPA entities, one per table, and the `Language` enum |
| `repository` | Spring Data interfaces; searches are native queries with `LIMIT` |
| `service` | Search logic, pitch accent, furigana, translation, AI and audio proxies |
| `service.client` | HTTP clients for Google Translate, Gemini and JapanesePod101 |
| `service.text` | `QueryNormalizer`, `MoraSplitter`, `RadicalMapper` |
| `service.importer` | One importer per dataset; only active with the `import` profile |
| `service.exception` | `ResourceNotFoundException` (404), `ExternalServiceException` (502) |

## Searching for a word

`POST /api/v1/search/words` with `{"query": "...", "language": "..."}`:

```mermaid
sequenceDiagram
    participant C as Client
    participant S as WordService
    participant R as EntryRepository
    participant P as PitchService

    C->>S: query, language
    S->>S: normalise (NFKC, trim)
    alt query has kana or kanji
        S->>R: exact, then prefix, then contains
    else only latin letters
        S->>R: gloss text in the requested language (English as fallback)
    end
    opt Japanese query with no results
        S->>S: Kuromoji tokens, drop particles, search each base form
        S->>R: same three lookups per base form
    end
    R-->>S: entry ids (ordered, at most 20)
    S->>P: pitch for (kanji, kana)
    P-->>S: segments {part, high}
    S-->>C: words[]
```

Within each match type, common words (`is_common`) come first, then the lowest `position`. For gloss searches an
exact gloss match comes before both. All limits come from `takoba.limits.*`.

## Data model

```mermaid
erDiagram
    entry ||--o{ entry_kanji : "written forms"
    entry ||--o{ entry_kana : "readings"
    entry ||--o{ sense : "meanings"
    sense ||--o{ gloss : "translations"
    kanji ||--o{ kanji_meaning : "meanings"
    kanji ||--o{ kanji_reading : "on/kun"
    sentence ||--o{ sentence_link : "sentence_id"
    sentence ||--o{ sentence_link : "translation_id"

    entry { bigint id PK "JMdict ent_seq" }
    entry_kanji { bigint id PK
        bigint entry_id FK
        text text
        smallint position }
    entry_kana { bigint id PK
        bigint entry_id FK
        text text
        smallint position }
    sense { bigint id PK
        bigint entry_id FK
        text pos }
    gloss { bigint id PK
        bigint sense_id FK
        char3 lang
        text text }
    pitch_accent { bigint id PK
        text word
        text reading
        smallint downstep }
    kanji { varchar literal PK
        smallint stroke_count
        smallint jlpt
        int frequency }
    kanji_meaning { bigint id PK
        varchar kanji_literal FK
        char2 lang
        text text }
    kanji_reading { bigint id PK
        varchar kanji_literal FK
        varchar type
        text value }
    sentence { bigint id PK "Tatoeba id"
        char3 lang
        text text }
    sentence_link { bigint id PK
        bigint sentence_id FK
        bigint translation_id FK }
```

Columns shown are the main ones; the full definition is in
[`V1__schema.sql`](../src/main/resources/db/migration/V1__schema.sql) and the indexes in
[`V2__indexes.sql`](../src/main/resources/db/migration/V2__indexes.sql). `pitch_accent` has no foreign key: it is
matched to a word by `(word, reading)` at query time, because Kanjium lists words by their written form.

## Loading the data

```mermaid
flowchart LR
    s["scripts/download-data.sh"] --> d["data/"]
    d --> j["JmdictImporter"] --> t1["entry, entry_kanji, entry_kana, sense, gloss"]
    d --> k["KanjidicImporter"] --> t2["kanji, kanji_meaning, kanji_reading"]
    d --> l["JlptImporter"] --> t3["kanji.jlpt"]
    d --> n["KanjiumImporter"] --> t4["pitch_accent"]
    d --> a["TatoebaImporter"] --> t5["sentence, sentence_link"]
    d --> v["kanjivg/*.svg"] -.->|read on request| st["StrokeService"]
```

Importers use JDBC batches of 1000 rows. Each importer that owns tables starts by truncating them, so running the
import twice gives the same result; the JLPT importer only updates `kanji.jlpt` and never inserts or truncates. The
stroke SVGs are not imported: they are served straight from `data/kanjivg/`.

## Decisions worth knowing

- **Same JSON as Jotoba.** The Takoba extension only has to change its base URL. Fields it never reads (`url`,
  `reading.furigana`) are not returned.
- **PostgreSQL over a search engine.** `pg_trgm` GIN indexes cover "contains" searches, and a btree with
  `text_pattern_ops` covers exact and prefix searches. This keeps the deployment to one database.
- **Kuromoji only as a fallback.** Direct matches are tried first; tokenising runs only when a Japanese query finds
  nothing, which is how inflected text such as a conjugated verb finds its dictionary form.
- **Failures are not cached.** Translation and audio use in-memory Caffeine caches, but exceptions are never stored,
  so a temporary outage of Google or JapanesePod101 does not stick.
- **The caller's Gemini key is never stored.** It is forwarded in a header and kept out of logs and error messages.
- **Public, stateless API.** No login: abuse is limited by a per-IP rate limit (`RateLimitFilter`).
