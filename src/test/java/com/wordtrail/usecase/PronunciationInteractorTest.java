package com.wordtrail.usecase;

import com.wordtrail.entity.PronunciationClip;
import com.wordtrail.usecase.port.PronunciationPlayer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class PronunciationInteractorTest {
    private final byte[] bytes = {1, 2, 3};
    private final PronunciationClip clip = new PronunciationClip(bytes, "en-GB", "Reader / source", "CC BY 3.0");
    private final Events events = new Events();
    private final Player player = new Player();

    @Test void reportsTheActualRecordingAndCompletesOnlyAfterPlayback() {
        bytes[0] = 9;
        clip.audio()[0] = 8;
        PronunciationInteractor input = new PronunciationInteractor((word, accent) -> {
            assertEquals("world", word);
            assertEquals("en-US", accent);
            return clip;
        }, player);
        input.speak("world", "en-US", () -> false, events);
        assertArrayEquals(new byte[]{1, 2, 3}, player.played);
        assertEquals(List.of("loading", "playing", "finished"), events.stages);
        assertEquals("en-GB", events.recording.accent);
        assertEquals("Reader / source", events.recording.source);
        assertEquals("CC BY 3.0", events.recording.license);
        input.stop();
        assertTrue(player.stopped);
        player.close();
    }

    @Test void invalidOrAlreadyCancelledRequestsNeverFetchAudio() {
        PronunciationInteractor input = new PronunciationInteractor((word, accent) -> fail("Unexpected fetch"), player);
        for (String word : new String[]{null, " ", "x".repeat(101)}) {
            input.speak(word, "en-US", () -> false, events);
        }
        input.speak("world", "en-US", () -> true, events);
        assertEquals(List.of("invalid", "invalid", "invalid"), events.stages);
        assertNull(player.played);
    }

    @Test void cancellationDuringLookupPreventsPlayback() {
        AtomicBoolean cancelled = new AtomicBoolean();
        PronunciationInteractor input = new PronunciationInteractor((word, accent) -> {
            cancelled.set(true);
            return clip;
        }, player);
        input.speak("world", "en-US", cancelled::get, events);
        assertNull(player.played);
        assertEquals(List.of("loading"), events.stages);
    }

    @Test void cancellationDuringPlaybackSuppressesCompletion() {
        AtomicBoolean cancelled = new AtomicBoolean();
        player.onPlay = () -> cancelled.set(true);
        new PronunciationInteractor((word, accent) -> clip, player).speak("world", "en-US", cancelled::get, events);
        assertEquals(List.of("loading", "playing"), events.stages);
    }

    @Test void lookupAndPlaybackFailuresReachTheOutputOnlyWhileCurrent() {
        PronunciationInteractor offline = new PronunciationInteractor((word, accent) -> {
            throw new IOException("Offline");
        }, player);
        offline.speak("world", "en-US", () -> false, events);
        assertEquals(List.of("loading", "unavailable"), events.stages);
        events.stages.clear();
        player.failure = new IOException("No sound device");
        PronunciationInteractor input = new PronunciationInteractor((word, accent) -> clip, player);
        input.speak("world", "en-US", () -> false, events);
        assertEquals(List.of("loading", "playing", "playback failed"), events.stages);
        events.stages.clear();
        AtomicBoolean cancelled = new AtomicBoolean();
        player.onPlay = () -> cancelled.set(true);
        input.speak("world", "en-US", cancelled::get, events);
        assertEquals(List.of("loading", "playing"), events.stages);
    }

    @Test void interruptDuringLookupOrPlaybackPreservesTheThreadInterrupt() {
        PronunciationInteractor interrupted = new PronunciationInteractor((word, accent) -> {
            throw new InterruptedException();
        }, player);
        interrupted.speak("world", "en-US", () -> false, events);
        assertTrue(Thread.interrupted());
        assertEquals(List.of("loading"), events.stages);
        events.stages.clear();
        player.failure = new InterruptedException();
        new PronunciationInteractor((word, accent) -> clip, player).speak("world", "en-US", () -> false, events);
        assertTrue(Thread.interrupted());
        assertEquals(List.of("loading", "playing"), events.stages);
    }

    private static final class Player implements PronunciationPlayer {
        private byte[] played;
        private boolean stopped;
        private Runnable onPlay = () -> { };
        private Exception failure;

        @Override public void play(byte[] audio, BooleanSupplier cancelled) throws Exception {
            played = audio;
            onPlay.run();
            if (failure != null) {
                throw failure;
            }
        }
        @Override public void stop() {
            stopped = true;
        }
    }

    private static final class Events implements PronunciationOutputBoundary {
        private final List<String> stages = new ArrayList<>();
        private RecordingAttribution recording;

        @Override public void invalidWord() {
            stages.add("invalid");
        }
        @Override public void loading() {
            stages.add("loading");
        }
        @Override public void playbackFailed() { stages.add("playback failed"); }
        @Override public void unavailable() {
            stages.add("unavailable");
        }
        @Override public void playing(RecordingAttribution value) {
            recording = value;
            stages.add("playing");
        }
        @Override public void finished(RecordingAttribution value) {
            assertSame(recording, value);
            stages.add("finished");
        }
    }
}
