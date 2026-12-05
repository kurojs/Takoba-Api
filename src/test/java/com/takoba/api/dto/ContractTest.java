package com.takoba.api.dto;

import com.takoba.api.dto.request.SentenceSearchRequest;
import com.takoba.api.dto.request.WordSearchRequest;
import com.takoba.api.dto.response.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ContractTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void wordDto_serializesExpectedFieldsAndOmitsNulls() throws Exception {
        WordDto word = new WordDto(
                new ReadingDto("はい", null),
                true,
                null,
                List.of(new SenseDto("English", null, List.of("yes")))
        );

        JsonNode json = mapper.readTree(mapper.writeValueAsString(word));
        assertThat(json.get("reading").get("kana").asText()).isEqualTo("はい");
        assertThat(json.get("reading").has("kanji")).isFalse();
        assertThat(json.get("common").asBoolean()).isTrue();
        assertThat(json.has("pitch")).isFalse();
        assertThat(json.get("senses").get(0).get("language").asText()).isEqualTo("English");
        assertThat(json.get("senses").get(0).has("pos")).isFalse();
        assertThat(json.get("senses").get(0).get("glosses").get(0).asText()).isEqualTo("yes");

        WordDto withPitch = new WordDto(
                new ReadingDto("たべる", "食べる"),
                true,
                List.of(new PitchItemDto("た", false), new PitchItemDto("べ", true)),
                List.of(new SenseDto("Spanish", "verb", List.of("comer")))
        );
        JsonNode jsonWithPitch = mapper.readTree(mapper.writeValueAsString(withPitch));
        assertThat(jsonWithPitch.get("reading").get("kanji").asText()).isEqualTo("食べる");
        assertThat(jsonWithPitch.get("pitch").get(0).get("part").asText()).isEqualTo("た");
        assertThat(jsonWithPitch.get("pitch").get(0).get("high").asBoolean()).isFalse();
    }

    @Test
    void kanjiDto_serializesSnakeCaseStrokeCountAndOmitsNullFrequency() throws Exception {
        KanjiDto kanji = new KanjiDto("水", List.of("water"), List.of("スイ"), List.of("みず"), 5, 1, 4, null, "水");
        JsonNode json = mapper.readTree(mapper.writeValueAsString(kanji));

        assertThat(json.get("literal").asText()).isEqualTo("水");
        assertThat(json.get("stroke_count").asInt()).isEqualTo(4);
        assertThat(json.has("strokeCount")).isFalse();
        assertThat(json.has("frequency")).isFalse();
        assertThat(json.get("radical").asText()).isEqualTo("水");
    }

    @Test
    void sentenceDto_and_furiganaResponse_matchContract() throws Exception {
        SentenceDto sentence = new SentenceDto("水を飲む。", "Bebo agua.", null);
        JsonNode sentenceJson = mapper.readTree(mapper.writeValueAsString(sentence));
        assertThat(sentenceJson.get("content").asText()).isEqualTo("水を飲む。");
        assertThat(sentenceJson.get("translation").asText()).isEqualTo("Bebo agua.");
        assertThat(sentenceJson.has("eng")).isFalse();

        String furiganaJson = mapper.writeValueAsString(new FuriganaResponse(null));
        assertThat(furiganaJson).isEqualTo("{\"furigana\":null}");

        WordSearchRequest req = mapper.readValue("{\"query\":\"水\",\"language\":\"Spanish\",\"no_english\":true}", WordSearchRequest.class);
        assertThat(req.noEnglish()).isTrue();
    }

    @Test
    void searchRequests_acceptAMissingNoEnglishField() throws Exception {
        // no_english is optional (as in the original Jotoba API): curl and Swagger users will not send it
        WordSearchRequest words = mapper.readValue("{\"query\":\"水\",\"language\":\"English\"}", WordSearchRequest.class);
        assertThat(words.query()).isEqualTo("水");
        assertThat(words.noEnglish()).isNull();

        SentenceSearchRequest sentences = mapper.readValue("{\"query\":\"水\",\"language\":\"English\"}", SentenceSearchRequest.class);
        assertThat(sentences.query()).isEqualTo("水");
        assertThat(sentences.noEnglish()).isNull();
    }
}
