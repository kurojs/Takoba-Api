package com.takoba.api.controller;

import com.takoba.api.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The API has no login: these routes must answer without credentials and without a CSRF token.
 */
@AutoConfigureMockMvc
class PublicAccessIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    void noDefaultUserIsCreated_soNoPasswordIsGeneratedAndLoggedAtStartup() {
        assertThat(userDetailsService).isInstanceOf(InMemoryUserDetailsManager.class);
        assertThat(((InMemoryUserDetailsManager) userDetailsService).userExists("user")).isFalse();
    }

    @Test
    void health_isPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void about_forwardsToTheCreditsPage() throws Exception {
        mockMvc.perform(get("/about"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/about.html"));
    }

    @Test
    void aboutPage_creditsEveryDataSource() throws Exception {
        mockMvc.perform(get("/about.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("EDRDG")))
                .andExpect(content().string(containsString("Tatoeba")))
                .andExpect(content().string(containsString("KanjiVG")))
                .andExpect(content().string(containsString("Kanjium")))
                .andExpect(content().string(containsString("Tanos")));
    }

    @Test
    void post_withoutCsrfTokenOrCredentialsIsNotRejectedBySecurity() throws Exception {
        // 400 (validation) proves the request reached the controller; 401/403 would mean Security blocked it
        mockMvc.perform(post("/api/v1/furigana")
                        .contentType("application/json")
                        .content("{\"text\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void openApiDocs_listTheNewEndpointsAndTheGeminiKeyHeader() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/translate']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ai/explain']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audio/word']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ai/explain'].post.parameters[?(@.name=='X-Gemini-Key')]").exists());
    }
}
