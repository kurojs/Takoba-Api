package com.takoba.api.service;

import com.takoba.api.dto.request.AiExplainRequest;
import com.takoba.api.service.client.GeminiClient;
import com.takoba.api.service.client.GeminiClient.Turn;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.ByteArrayResource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiServiceTest {

    private GeminiClient geminiClient;
    private AiService service;

    @BeforeEach
    void setUp() {
        geminiClient = mock(GeminiClient.class);
        service = new AiService(geminiClient,
                new ByteArrayResource("SYSTEM PROMPT\n".getBytes(StandardCharsets.UTF_8)));
    }

    @SuppressWarnings("unchecked")
    private List<Turn> sentTurns(String model, String key) {
        ArgumentCaptor<List<Turn>> captor = ArgumentCaptor.forClass(List.class);
        verify(geminiClient).generate(eq(model), eq(key), captor.capture());
        return captor.getValue();
    }

    @Test
    void explain_withoutCustomPrompt_sendsSystemPromptThenTheQuery() {
        when(geminiClient.generate(any(), any(), any())).thenReturn("answer");

        String result = service.explain(
                new AiExplainRequest("食べる", "gemini-2.5-flash", "Spanish", null), "user-key");

        assertThat(result).isEqualTo("answer");
        List<Turn> turns = sentTurns("gemini-2.5-flash", "user-key");
        assertThat(turns).containsExactly(
                new Turn("user", "SYSTEM PROMPT\n\nRespond in Spanish."),
                new Turn("model", AiService.SYSTEM_PROMPT_ACK),
                new Turn("user", "食べる"));
    }

    @Test
    void explain_withCustomPrompt_putsTheTrimmedCustomPromptFirst() {
        service.explain(new AiExplainRequest("猫", "gemini-2.5-flash", "English", "  be brief  "), "k");

        List<Turn> turns = sentTurns("gemini-2.5-flash", "k");
        assertThat(turns).hasSize(5);
        assertThat(turns.get(0)).isEqualTo(new Turn("user", "be brief"));
        assertThat(turns.get(1)).isEqualTo(new Turn("model", AiService.CUSTOM_PROMPT_ACK));
        assertThat(turns.get(2).text()).isEqualTo("SYSTEM PROMPT\n\nRespond in English.");
        assertThat(turns.get(4)).isEqualTo(new Turn("user", "猫"));
    }

    @Test
    void explain_ignoresABlankCustomPrompt() {
        service.explain(new AiExplainRequest("猫", "gemini-2.5-flash", "English", "   "), "k");

        assertThat(sentTurns("gemini-2.5-flash", "k")).hasSize(3);
    }
}
