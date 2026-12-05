# Data sources and licences

The Takoba API is only as good as the open data behind it. **This repository does not contain those datasets**:
`scripts/download-data.sh` downloads them into `data/` (which is in `.gitignore`), and the importer loads them
into PostgreSQL. The only data files in the repository are tiny excerpts (a few hundred bytes each) under
`src/test/resources/sample-data`, used by the importer tests.

The MIT licence of this repository covers the **source code only**. Each dataset keeps its own licence, listed below.
If you run a public instance, keep the attribution (the API serves it at `/about`).

## Datasets

| Data | Used for | Where it comes from | Licence |
|---|---|---|---|
| **JMdict** | Words, readings, senses and translations in 8 languages | `ftp://ftp.edrdg.org/pub/Nihongo/JMdict.gz` ([project](https://www.edrdg.org/wiki/index.php/JMdict-EDICT_Dictionary_Project)) | EDRDG licence, a Creative Commons Attribution-ShareAlike licence: <https://www.edrdg.org/edrdg/licence.html> |
| **KANJIDIC2** | Kanji: strokes, grade, frequency, readings, meanings, radical | `ftp://ftp.edrdg.org/pub/Nihongo/kanjidic2.xml.gz` ([project](https://www.edrdg.org/wiki/index.php/KANJIDIC_Project)) | EDRDG licence (same as JMdict) |
| **Tatoeba** | Example sentences and their translations | `https://downloads.tatoeba.org/exports/` ([downloads page](https://tatoeba.org/en/downloads)) | CC BY 2.0 FR; part of the sentences are also CC0. Details on the downloads page |
| **KanjiVG** | Stroke-order SVGs | [latest release](https://github.com/KanjiVG/kanjivg/releases) (`kanjivg-YYYYMMDD-main.zip`) | CC BY-SA 3.0 |
| **Kanjium** | Pitch accent | [`accents.txt`](https://github.com/mifunetoshiro/kanjium) | See the Kanjium repository; this project has not verified its licence |
| **JLPT kanji levels** | `jlpt` field of each kanji | [Bluskyo/JLPT_Vocabulary](https://github.com/Bluskyo/JLPT_Vocabulary), derived from [Jonathan Waller's JLPT Resources](https://www.tanos.co.uk/jlpt/) | CC BY (Jonathan Waller) |

### ShareAlike

JMdict, KANJIDIC2 and KanjiVG are ShareAlike. The database you build from them is a derivative of that data:
if you publish a dump of it, publish it under the same terms and credit the projects above. Read each licence
for your own case; this page is not legal advice.

### Language coverage

Takoba offers 9 languages. Coverage depends on the source:

| Takoba language | JMdict | KANJIDIC2 | Tatoeba |
|---|---|---|---|
| English | yes | yes | yes |
| Spanish | yes | yes | yes |
| French | yes | yes | yes |
| German, Russian, Dutch, Hungarian, Slovenian | yes | no | yes |
| Swedish | not listed on JMdict's official page | no | yes |

When there is nothing in the requested language, the API answers in English and the Takoba extension translates
the rest itself.

## Third-party services

These are called live while the API runs. None of their content is stored beyond a short in-memory cache
(translations 24 h, audio 7 days).

| Service | Used by | Notes |
|---|---|---|
| Google Translate | `POST /api/v1/translate` | Unofficial endpoints, with no SLA, that can change or stop at any time. Check Google's terms before running a public instance |
| JapanesePod101 | `GET /api/v1/audio/word` | Unofficial endpoint, same caveat. The API only accepts audio clips between 64 B and 16 KB |
| Gemini API | `POST /api/v1/ai/explain` | Uses the caller's own key (`X-Gemini-Key`), which is never stored or logged |

If you only need the dictionary, you can leave `/translate` and `/audio/word` unused: they are independent of the
dictionary data.
