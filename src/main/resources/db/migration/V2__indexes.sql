CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE INDEX idx_entry_kanji_text_prefix ON entry_kanji (text text_pattern_ops);
CREATE INDEX idx_entry_kanji_text_trgm ON entry_kanji USING GIN (text gin_trgm_ops);
CREATE INDEX idx_entry_kanji_entry_id ON entry_kanji (entry_id);

CREATE INDEX idx_entry_kana_text_prefix ON entry_kana (text text_pattern_ops);
CREATE INDEX idx_entry_kana_text_trgm ON entry_kana USING GIN (text gin_trgm_ops);
CREATE INDEX idx_entry_kana_entry_id ON entry_kana (entry_id);

CREATE INDEX idx_sense_entry_id ON sense (entry_id);

CREATE INDEX idx_gloss_lang ON gloss (lang);
CREATE INDEX idx_gloss_sense_id ON gloss (sense_id);
CREATE INDEX idx_gloss_text_trgm ON gloss USING GIN (text gin_trgm_ops);

CREATE INDEX idx_pitch_accent_word_reading ON pitch_accent (word, reading);

CREATE INDEX idx_kanji_meaning_kanji_literal ON kanji_meaning (kanji_literal);
CREATE INDEX idx_kanji_meaning_text_trgm ON kanji_meaning USING GIN (text gin_trgm_ops);

CREATE INDEX idx_kanji_reading_kanji_literal ON kanji_reading (kanji_literal);

CREATE INDEX idx_sentence_lang ON sentence (lang);
CREATE INDEX idx_sentence_text_jpn_trgm ON sentence USING GIN (text gin_trgm_ops) WHERE lang = 'jpn';

CREATE INDEX idx_sentence_link_sentence_id ON sentence_link (sentence_id);
CREATE INDEX idx_sentence_link_translation_id ON sentence_link (translation_id);
