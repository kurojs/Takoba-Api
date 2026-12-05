package com.takoba.api.config;

import com.takoba.api.TestAppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private MockHttpServletResponse call(RateLimitFilter filter, String ip, String uri) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void allowsRequestsUpToTheLimitThenAnswers429() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(TestAppProperties.withRateLimit(3));

        for (int i = 0; i < 3; i++) {
            assertThat(call(filter, "10.0.0.1", "/api/v1/search/words").getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse rejected = call(filter, "10.0.0.1", "/api/v1/search/words");

        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(rejected.getContentType()).startsWith("application/problem+json");
        assertThat(rejected.getContentAsString())
                .contains("\"status\":429")
                .contains("at most 3 requests per minute");
    }

    @Test
    void retryAfterIsBetweenOneAndSixtySeconds() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(TestAppProperties.withRateLimit(1));
        call(filter, "10.0.0.1", "/api/v1/search/words");

        MockHttpServletResponse rejected = call(filter, "10.0.0.1", "/api/v1/search/words");

        assertThat(rejected.getStatus()).isEqualTo(429);
        assertThat(Long.parseLong(rejected.getHeader("Retry-After"))).isBetween(1L, 60L);
    }

    @Test
    void countsEachIpSeparately() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(TestAppProperties.withRateLimit(1));

        assertThat(call(filter, "10.0.0.1", "/api/v1/search/words").getStatus()).isEqualTo(200);
        assertThat(call(filter, "10.0.0.1", "/api/v1/search/words").getStatus()).isEqualTo(429);
        assertThat(call(filter, "10.0.0.2", "/api/v1/search/words").getStatus()).isEqualTo(200);
    }

    @Test
    void neverLimitsTheHealthEndpoint() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(TestAppProperties.withRateLimit(1));

        for (int i = 0; i < 5; i++) {
            assertThat(call(filter, "10.0.0.1", "/actuator/health").getStatus()).isEqualTo(200);
        }
        // the health calls did not use up the IP's quota
        assertThat(call(filter, "10.0.0.1", "/api/v1/search/words").getStatus()).isEqualTo(200);
    }
}
