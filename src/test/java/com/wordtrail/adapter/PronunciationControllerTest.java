package com.wordtrail.adapter;

import com.wordtrail.usecase.PronunciationOutputBoundary;
import com.wordtrail.usecase.PronunciationUseCase;
import com.wordtrail.usecase.RecordingAttribution;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(10)
class PronunciationControllerTest {
    @Test void stopDiscardsAlreadyQueuedCallbacksAndInterruptsOldWork() throws Exception {
        List<Runnable> callbacks = new CopyOnWriteArrayList<>();
        List<String> displayed = new ArrayList<>();
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch interrupted = new CountDownLatch(1);
        PronunciationUseCase input = new PronunciationUseCase() {
            public void speak(String word, String accent, BooleanSupplier cancelled,
                              PronunciationOutputBoundary output) {
                output.loading();
                started.countDown();
                try {
                    new CountDownLatch(1).await();
                } catch (InterruptedException expected) {
                    interrupted.countDown();
                    Thread.currentThread().interrupt();
                }
            }
            public void stop() { }
        };
        try (PronunciationController controller = new PronunciationController(input, callbacks::add)) {
            controller.speak("world", "en-US", displayed::add);
            assertTrue(started.await(3, TimeUnit.SECONDS));
            controller.stop();
            assertTrue(interrupted.await(3, TimeUnit.SECONDS));
            callbacks.forEach(Runnable::run);
            assertTrue(displayed.isEmpty());
        }
    }

    @Test void newerWordAndCloseInvalidatePreviouslyQueuedResults() throws Exception {
        List<Runnable> callbacks = new CopyOnWriteArrayList<>();
        List<String> displayed = new ArrayList<>();
        CountDownLatch oldQueued = new CountDownLatch(1);
        CountDownLatch newQueued = new CountDownLatch(1);
        PronunciationUseCase input = new PronunciationUseCase() {
            public void speak(String word, String accent, BooleanSupplier cancelled,
                              PronunciationOutputBoundary output) {
                output.finished(new RecordingAttribution(accent, word, "CC0"));
                if ("old".equals(word)) {
                    oldQueued.countDown();
                } else {
                    newQueued.countDown();
                }
            }
            public void stop() { }
        };
        try (PronunciationController controller = new PronunciationController(input, callbacks::add)) {
            controller.speak("old", "en-US", displayed::add);
            assertTrue(oldQueued.await(3, TimeUnit.SECONDS));
            controller.speak("new", "en-GB", displayed::add);
            assertTrue(newQueued.await(3, TimeUnit.SECONDS));
            callbacks.forEach(Runnable::run);
            assertEquals(List.of("Finished. Recorded voice: en-GB | new | CC0"), displayed);
        }
        displayed.clear();
        callbacks.forEach(Runnable::run);
        assertTrue(displayed.isEmpty());
    }

    @Test void presenterFormatsAttributionAndRecoverableStatusMessages() {
        List<String> displayed = new ArrayList<>();
        PronunciationPresenter presenter = new PronunciationPresenter(displayed::add);
        RecordingAttribution recording = new RecordingAttribution("en-GB", "Reader", "CC BY 3.0");
        presenter.invalidWord();
        presenter.loading();
        presenter.playing(recording);
        presenter.finished(recording);
        presenter.unavailable();
        presenter.playbackFailed();
        assertEquals(List.of("Select a word of at most 100 characters.", "Loading recorded pronunciation...",
                "Recorded voice: en-GB | Reader | CC BY 3.0", "Finished. Recorded voice: en-GB | Reader | CC BY 3.0",
                "No recording could be loaded. Check your connection and try Listen again.",
                "Recording downloaded, but playback failed. Check the selected sound output and try Listen again."), displayed);
    }
}
