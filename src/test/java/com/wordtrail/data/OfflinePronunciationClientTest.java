package com.wordtrail.data;

import com.wordtrail.entity.PronunciationClip;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class OfflinePronunciationClientTest {
    @TempDir Path directory;

    @Test void aNewSpellingProducesSpeechWithoutAnyNetworkModelOrAudioDevice() throws Exception {
        OfflinePronunciationClient client = new OfflinePronunciationClient(directory);
        PronunciationClip outside = client.fetch("glimmerphonic", "en-GB");
        assertEquals("en-US", outside.accent());
        assertTrue(outside.source().contains("FreeTTS"));
        byte[] first = pcm(outside);
        byte[] second = pcm(client.fetch("photosynthesizer", "en-US"));
        assertFalse(java.util.Arrays.equals(first, second));
        assertSame(outside, client.fetch("glimmerphonic", "en-GB"));
    }

    private static byte[] pcm(PronunciationClip clip) throws Exception {
        try (AudioInputStream input = AudioSystem.getAudioInputStream(new ByteArrayInputStream(clip.audio()))) {
            byte[] bytes = input.readAllBytes();
            assertTrue(bytes.length > 1500);
            for (byte sample : bytes) { if (sample != 0) { return bytes; } }
            fail("A synthesized word must contain a signal.");
            return bytes;
        }
    }
}
