package com.takoba.api.service.client;

import com.takoba.api.service.client.GeminiClient.Turn;
import com.takoba.api.service.exception.ExternalServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiClientTest {

    private static final String URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent";

    private MockRestServiceServer server;
    private GeminiClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiClient(builder.build(), new ObjectMapper());
    }

    @Test
    void generate_sendsTurnsAndKeyInTheHeaderAndReturnsTheText() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "secret-key"))
                .andExpect(jsonPath("$.contents.length()").value(2))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("hi"))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[1].parts[0].text").value("hello"))
                .andRespond(withSuccess(
                        "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"¡Hola!\"}]}}]}",
                        MediaType.APPLICATION_JSON));

        String result = client.generate("gemini-2.5-flash", "secret-key",
                List.of(new Turn("user", "hi"), new Turn("model", "hello")));

        assertThat(result).isEqualTo("¡Hola!");
        server.verify();
    }

    @Test
    void generate_neverPutsTheKeyInTheUrl() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"candidates\":[]}", MediaType.APPLICATION_JSON));

        client.generate("gemini-2.5-flash", "secret-key", List.of(new Turn("user", "hi")));

        server.verify(); // requestTo(URL) is an exact match: any ?key=... would have failed it
    }

    @Test
    void generate_returnsTheFallbackTextWhenThereAreNoCandidates() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(client.generate("gemini-2.5-flash", "k", List.of(new Turn("user", "hi"))))
                .isEqualTo(GeminiClient.NO_RESPONSE);
    }

    @Test
    void generate_throwsExternalServiceExceptionWithOnlyTheStatusOnHttpErrors() {
        server.expect(requestTo(URL))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"API key not valid: secret-key\"}}"));

        assertThatThrownBy(() -> client.generate("gemini-2.5-flash", "secret-key", List.of(new Turn("user", "hi"))))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessage("Gemini API error (403)")
                .hasMessageNotContaining("secret-key");
    }

    @Test
    void generate_throwsExternalServiceExceptionWhenTheResponseIsNotJson() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("this is not json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("gemini-2.5-flash", "k", List.of(new Turn("user", "hi"))))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessage("Gemini API returned an invalid response");
    }
}
