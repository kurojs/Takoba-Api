package com.takoba.api.service;

import com.takoba.api.TestAppProperties;
import com.takoba.api.config.AppProperties;
import com.takoba.api.config.CacheConfig;
import com.takoba.api.dto.request.TranslateRequest;
import com.takoba.api.service.client.GoogleTranslateClient;
import com.takoba.api.service.client.PodAudioClient;
import com.takoba.api.service.exception.ExternalServiceException;
import com.takoba.api.service.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Checks the {@code @Cacheable} behaviour of the real services with the real {@link CacheConfig},
 * using mocks for the external clients (no database, no network).
 */
@SpringJUnitConfig(ServiceCachingTest.Config.class)
class ServiceCachingTest {

    @Configuration
    @Import({CacheConfig.class, TranslateService.class, AudioService.class})
    static class Config {
        @Bean
        AppProperties appProperties() {
            return TestAppProperties.defaults();
        }

        @Bean
        GoogleTranslateClient googleTranslateClient() {
            return mock(GoogleTranslateClient.class);
        }

        @Bean
        PodAudioClient podAudioClient() {
            return mock(PodAudioClient.class);
        }
    }

    @Autowired
    private TranslateService translateService;
    @Autowired
    private AudioService audioService;
    @Autowired
    private GoogleTranslateClient googleTranslateClient;
    @Autowired
    private PodAudioClient podAudioClient;
    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void resetState() {
        reset(googleTranslateClient, podAudioClient);
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
    }

    @Test
    void translate_sameRequestTwice_callsGoogleOnce() {
        when(googleTranslateClient.translate("hello", "auto", "es")).thenReturn("hola");
        TranslateRequest request = new TranslateRequest("hello", "auto", "es");

        assertThat(translateService.translate(request)).isEqualTo("hola");
        assertThat(translateService.translate(new TranslateRequest("hello", "auto", "es"))).isEqualTo("hola");

        verify(googleTranslateClient, times(1)).translate("hello", "auto", "es");
    }

    @Test
    void translate_differentTarget_callsGoogleAgain() {
        when(googleTranslateClient.translate("hello", "auto", "es")).thenReturn("hola");
        when(googleTranslateClient.translate("hello", "auto", "fr")).thenReturn("bonjour");

        assertThat(translateService.translate(new TranslateRequest("hello", "auto", "es"))).isEqualTo("hola");
        assertThat(translateService.translate(new TranslateRequest("hello", "auto", "fr"))).isEqualTo("bonjour");

        verify(googleTranslateClient, times(2)).translate(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void translate_keyDoesNotCollideWhenTheTextContainsASeparator() {
        when(googleTranslateClient.translate("a|b", "c", "d")).thenReturn("first");
        when(googleTranslateClient.translate("a", "b|c", "d")).thenReturn("second");

        assertThat(translateService.translate(new TranslateRequest("a|b", "c", "d"))).isEqualTo("first");
        assertThat(translateService.translate(new TranslateRequest("a", "b|c", "d"))).isEqualTo("second");
    }

    @Test
    void translate_doesNotCacheFailures() {
        when(googleTranslateClient.translate("hello", "auto", "es"))
                .thenThrow(new ExternalServiceException("Google Translate is unavailable"))
                .thenReturn("hola");
        TranslateRequest request = new TranslateRequest("hello", "auto", "es");

        assertThatThrownBy(() -> translateService.translate(request)).isInstanceOf(ExternalServiceException.class);
        assertThat(translateService.translate(request)).isEqualTo("hola");

        verify(googleTranslateClient, times(2)).translate("hello", "auto", "es");
    }

    @Test
    void audio_sameWordTwice_callsTheProviderOnce() {
        byte[] audio = {1, 2, 3};
        when(podAudioClient.fetch("食べる", "たべる")).thenReturn(Optional.of(audio));

        assertThat(audioService.audioFor("食べる", "たべる")).isEqualTo(audio);
        assertThat(audioService.audioFor("食べる", "たべる")).isEqualTo(audio);

        verify(podAudioClient, times(1)).fetch("食べる", "たべる");
    }

    @Test
    void audio_aMissingClipIsNotCached() {
        byte[] audio = {1, 2, 3};
        when(podAudioClient.fetch("謎", "なぞ")).thenReturn(Optional.empty()).thenReturn(Optional.of(audio));

        assertThatThrownBy(() -> audioService.audioFor("謎", "なぞ")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(audioService.audioFor("謎", "なぞ")).isEqualTo(audio);

        verify(podAudioClient, times(2)).fetch("謎", "なぞ");
    }
}
