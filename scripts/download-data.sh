#!/usr/bin/env bash
# Downloads all datasets required by Takoba API into <project root>/data/
# Works regardless of the directory it is run from.
# Usage: scripts/download-data.sh            (skips files already downloaded and intact)
#        FORCE=1 scripts/download-data.sh    (re-downloads everything)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
DATA_DIR="$PROJECT_ROOT/data"
TATOEBA_DIR="$DATA_DIR/tatoeba"
KANJIVG_DIR="$DATA_DIR/kanjivg"
FORCE="${FORCE:-0}"

LANGS=(jpn eng spa deu fra rus nld swe hun slv)

CURL_OPTS=(-fL --retry 3 --retry-delay 2 --connect-timeout 30 -A "takoba-api-data-downloader")

log()  { printf '\033[1;34m[data]\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33m[warn]\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[1;31m[error]\033[0m %s\n' "$*" >&2; exit 1; }

command -v curl  >/dev/null || die "curl is required"
command -v unzip >/dev/null || die "unzip is required"
command -v bzip2 >/dev/null || die "bzip2 is required"
command -v gzip  >/dev/null || die "gzip is required"
command -v tar   >/dev/null || die "tar is required"

mkdir -p "$DATA_DIR" "$TATOEBA_DIR" "$KANJIVG_DIR"

# --- integrity validation (rejects HTML error/redirect pages) -----------------
looks_like_html() {
  head -c 512 "$1" | tr -d '\0' | grep -qiE '<!doctype html|<html|<head|<body'
}

validate_file() { # <ruta>
  local f="$1"
  [[ -s "$f" ]] || return 1
  case "$f" in
    *.gz)  gzip -t "$f" 2>/dev/null ;;
    *.bz2) bzip2 -tq "$f" 2>/dev/null ;;
    *.json)
      if command -v jq >/dev/null; then jq -e . "$f" >/dev/null 2>&1
      else python3 -c 'import json,sys; json.load(open(sys.argv[1], encoding="utf-8"))' "$f" 2>/dev/null; fi ;;
    *) ! looks_like_html "$f" ;;
  esac
}

# --- download with fallback URLs ----------------------------------------------
download() { # <destino> <url1> [url2 ...]
  local dest="$1"; shift
  if [[ "$FORCE" != "1" ]] && validate_file "$dest"; then
    log "OK (already exists and is intact): ${dest#"$PROJECT_ROOT"/}"
    return 0
  fi
  mkdir -p "$(dirname "$dest")"
  local url tmp="$dest.part"
  for url in "$@"; do
    log "Downloading $url"
    rm -f "$tmp"
    if curl "${CURL_OPTS[@]}" -o "$tmp" "$url" && validate_file "$tmp"; then
      mv -f "$tmp" "$dest"
      log "  -> ${dest#"$PROJECT_ROOT"/} ($(du -h "$dest" | cut -f1))"
      return 0
    fi
    warn "Failed or invalid content from: $url"
  done
  rm -f "$tmp"
  die "Could not download a valid file for ${dest#"$PROJECT_ROOT"/}"
}

# --- 1-2. JMdict and KANJIDIC2 (EDRDG FTP, with HTTPS fallback) --------------
download "$DATA_DIR/JMdict.gz" \
  "ftp://ftp.edrdg.org/pub/Nihongo/JMdict.gz" \
  "https://www.edrdg.org/pub/Nihongo/JMdict.gz"

download "$DATA_DIR/kanjidic2.xml.gz" \
  "ftp://ftp.edrdg.org/pub/Nihongo/kanjidic2.xml.gz" \
  "https://www.edrdg.org/pub/Nihongo/kanjidic2.xml.gz"

# --- 3. Kanjium (pitch accent) ------------------------------------------------
download "$DATA_DIR/accents.txt" \
  "https://github.com/mifunetoshiro/kanjium/raw/master/data/source_files/raw/accents.txt"

# --- 4. JLPT Kanji ------------------------------------------------------------
download "$DATA_DIR/JLPT_kanji_ALL.json" \
  "https://github.com/Bluskyo/JLPT_Vocabulary/raw/main/data/kanji/results/JLPT_kanji_ALL.json"

# --- 5. Tatoeba sentences per language ----------------------------------------
for lang in "${LANGS[@]}"; do
  download "$TATOEBA_DIR/${lang}_sentences.tsv.bz2" \
    "https://downloads.tatoeba.org/exports/per_language/${lang}/${lang}_sentences.tsv.bz2"
done

# --- 6. Tatoeba links ---------------------------------------------------------
download "$TATOEBA_DIR/links.tar.bz2" \
  "https://downloads.tatoeba.org/exports/links.tar.bz2"

# --- 7. KanjiVG (stroke-order SVGs) -------------------------------------------
svg_count() { find "$KANJIVG_DIR" -maxdepth 1 -type f -name '*.svg' | wc -l; }

if [[ "$FORCE" != "1" ]] && (( $(svg_count) > 5000 )); then
  log "OK (already exists): data/kanjivg ($(svg_count) SVGs)"
else
  log "Looking up latest KanjiVG release..."
  TMP_DIR="$(mktemp -d)"
  trap 'rm -rf "$TMP_DIR"' EXIT

  API_JSON="$TMP_DIR/release.json"
  curl "${CURL_OPTS[@]}" -H "Accept: application/vnd.github+json" \
    -o "$API_JSON" "https://api.github.com/repos/KanjiVG/kanjivg/releases/latest" \
    || die "Could not query the GitHub releases API (rate limit?)"

  if command -v jq >/dev/null; then
    ZIP_URL="$(jq -r '[.assets[].browser_download_url | select(test("kanjivg-[0-9]{8}-main\\.zip$"))][0] // empty' "$API_JSON")"
  else
    ZIP_URL="$(grep -oE 'https://[^"]*kanjivg-[0-9]{8}-main\.zip' "$API_JSON" | head -n1 || true)"
  fi
  [[ -n "${ZIP_URL:-}" ]] || die "kanjivg-YYYYMMDD-main.zip not found in the latest release"

  ZIP_FILE="$TMP_DIR/kanjivg.zip"
  log "Downloading $ZIP_URL"
  curl "${CURL_OPTS[@]}" -o "$ZIP_FILE" "$ZIP_URL"
  unzip -tq "$ZIP_FILE" >/dev/null || die "KanjiVG zip is corrupt or not a zip file"

  EXTRACT_DIR="$TMP_DIR/extract"
  mkdir -p "$EXTRACT_DIR"
  unzip -q "$ZIP_FILE" 'kanji/*.svg' -d "$EXTRACT_DIR" || die "Could not extract kanji/*.svg"

  rm -rf "$KANJIVG_DIR"
  mkdir -p "$KANJIVG_DIR"
  find "$EXTRACT_DIR" -type f -name '*.svg' -path '*/kanji/*' -exec mv -f -t "$KANJIVG_DIR" {} +

  rm -rf "$TMP_DIR"; trap - EXIT
  log "  -> data/kanjivg ($(svg_count) SVGs)"
fi

log "Done. Data in: $DATA_DIR"
