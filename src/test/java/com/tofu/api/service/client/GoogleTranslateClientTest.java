package com.tofu.api.service.client;

import com.tofu.api.TestAppProperties;
import com.tofu.api.service.exception.ExternalServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleTranslateClientTest {

    private static final MediaType JSON_PROTOBUF = MediaType.parseMediaType("application/json+protobuf");

    private MockRestServiceServer server;
    private GoogleTranslateClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GoogleTranslateClient(builder.build(), new ObjectMapper(), TestAppProperties.defaults());
    }

    @Test
    void translate_usesTranslatePaWithKeyHeaderAndDecodesEntities() {
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-Goog-API-Key", "test-key"))
                .andExpect(header("Content-Type", "application/json+protobuf"))
                .andExpect(content().string("[[[\"hello\"],\"auto\",\"es\"],\"te_lib\"]"))
                .andRespond(withSuccess("[[\"hola &amp; adi&#243;s\"]]", JSON_PROTOBUF));

        assertThat(client.translate("hello", "auto", "es")).isEqualTo("hola & adiós");
        server.verify();
    }

    @Test
    void translate_escapesHtmlInTheRequestAndKeepsBlankLines() {
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT))
                .andExpect(content().string("[[[\"1 &lt; 2 &amp; 3\",\"b\"],\"auto\",\"es\"],\"te_lib\"]"))
                .andRespond(withSuccess("[[\"1 &lt; 2 &amp; 3 (es)\",\"B\"]]", JSON_PROTOBUF));

        String result = client.translate("1 < 2 & 3\n\nb", "auto", "es");

        assertThat(result).isEqualTo("1 < 2 & 3 (es)\n\nB");
        server.verify();
    }

    @Test
    void translate_returnsTheTextUntouchedWhenItIsBlankWithoutCallingGoogle() {
        assertThat(client.translate("  \n ", "auto", "es")).isEqualTo("  \n ");
        server.verify();
    }

    @Test
    void translate_fallsBackToLegacyEndpointWhenTranslatePaFails() {
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT))
                .andRespond(withServerError());
        server.expect(requestTo(startsWith("https://translate.googleapis.com/translate_a/single")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("client", "gtx"))
                .andExpect(queryParam("sl", "auto"))
                .andExpect(queryParam("tl", "es"))
                .andExpect(queryParam("dt", "t"))
                // queryParam compares the raw (still percent-encoded) value: "&" must reach Google as %26
                .andExpect(queryParam("q", "hello%20%26%20goodbye"))
                .andRespond(withSuccess(
                        "[[[\"hola y \",\"hello & \",null,null,10],[\"adiós\",\"goodbye\",null,null,10]],null,\"en\"]",
                        MediaType.APPLICATION_JSON));

        assertThat(client.translate("hello & goodbye", "auto", "es")).isEqualTo("hola y adiós");
        server.verify();
    }

    @Test
    void translate_fallsBackWhenTranslatePaReturnsAnUnexpectedShape() {
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT))
                .andRespond(withSuccess("{\"error\":\"nope\"}", JSON_PROTOBUF));
        server.expect(requestTo(startsWith("https://translate.googleapis.com/")))
                .andRespond(withSuccess("[[[\"hola\",\"hello\"]]]", MediaType.APPLICATION_JSON));

        assertThat(client.translate("hello", "auto", "es")).isEqualTo("hola");
        server.verify();
    }

    @Test
    void translate_withoutAnApiKeySkipsTranslatePaAndUsesOnlyTheLegacyEndpoint() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer keylessServer = MockRestServiceServer.bindTo(builder).build();
        GoogleTranslateClient keylessClient =
                new GoogleTranslateClient(builder.build(), new ObjectMapper(), TestAppProperties.withGoogleKey(""));

        // only one expectation: a call to translate-pa would fail this test (no matching expectation)
        keylessServer.expect(requestTo(startsWith("https://translate.googleapis.com/translate_a/single")))
                .andExpect(queryParam("q", "hello"))
                .andRespond(withSuccess("[[[\"hola\",\"hello\"]]]", MediaType.APPLICATION_JSON));

        assertThat(keylessClient.translate("hello", "auto", "es")).isEqualTo("hola");
        keylessServer.verify();
    }

    @Test
    void translate_throwsExternalServiceExceptionWhenBothEndpointsFail() {
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT)).andRespond(withServerError());
        server.expect(requestTo(startsWith("https://translate.googleapis.com/"))).andRespond(withServerError());

        assertThatThrownBy(() -> client.translate("hello", "auto", "es"))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessage("Google Translate is unavailable");
        server.verify();
    }

    @Test
    void translate_sendsNonLatinTextAsUtf8Bytes() {
        // Regression: a String body was written with the converter's default charset, so
        // "食べる" reached Google as "???" and came back as a literal "???". The body must
        // be the UTF-8 bytes of the Japanese text, never a lossy ASCII placeholder.
        server.expect(requestTo(GoogleTranslateClient.PA_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                // assert the exact wire bytes: UTF-8 of the Japanese text, no lossy '?'.
                .andExpect(content().bytes(
                        "[[[\"食べる\"],\"ja\",\"es\"],\"te_lib\"]".getBytes(StandardCharsets.UTF_8)))
                .andRespond(withSuccess("[[\"comer\"]]", JSON_PROTOBUF));

        assertThat(client.translate("食べる", "ja", "es")).isEqualTo("comer");
        server.verify();
    }
}
