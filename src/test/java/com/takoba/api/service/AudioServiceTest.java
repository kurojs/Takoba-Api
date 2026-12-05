package com.takoba.api.service;

import com.takoba.api.service.client.PodAudioClient;
import com.takoba.api.service.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AudioServiceTest {

    private PodAudioClient podAudioClient;
    private AudioService service;

    @BeforeEach
    void setUp() {
        podAudioClient = mock(PodAudioClient.class);
        service = new AudioService(podAudioClient);
    }

    @Test
    void audioFor_returnsTheBytesFromTheClient() {
        byte[] audio = {1, 2, 3};
        when(podAudioClient.fetch("食べる", "たべる")).thenReturn(Optional.of(audio));

        assertThat(service.audioFor("食べる", "たべる")).isEqualTo(audio);
    }

    @Test
    void audioFor_throwsResourceNotFoundExceptionWhenThereIsNoAudio() {
        when(podAudioClient.fetch("謎", "なぞ")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.audioFor("謎", "なぞ"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
