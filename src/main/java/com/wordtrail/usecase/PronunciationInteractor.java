package com.wordtrail.usecase;

import com.wordtrail.entity.PronunciationClip;
import com.wordtrail.usecase.port.PronunciationClient;
import com.wordtrail.usecase.port.PronunciationPlayer;
import java.io.IOException;
import java.util.function.BooleanSupplier;

public final class PronunciationInteractor implements PronunciationUseCase {
    private final PronunciationClient client;
    private final PronunciationPlayer player;

    public PronunciationInteractor(PronunciationClient client, PronunciationPlayer player) {
        this.client = client;
        this.player = player;
    }

    @Override
    public void speak(String word, String accent, BooleanSupplier cancelled, PronunciationOutputBoundary output) {
        if (cancelled.getAsBoolean()) {
            return;
        }
        if (word == null || word.isBlank() || word.length() > 100) {
            output.invalidWord();
            return;
        }
        output.loading();
        PronunciationClip clip;
        try {
            clip = client.fetch(word, accent);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        } catch (IOException | RuntimeException failure) {
            reportFailure(cancelled, output);
            return;
        }
        if (cancelled.getAsBoolean()) {
            return;
        }
        RecordingAttribution recording = new RecordingAttribution(clip.accent(), clip.source(), clip.license());
        output.playing(recording);
        try {
            player.play(clip.audio(), cancelled);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return;
        } catch (Exception failure) {
            reportFailure(cancelled, output);
            return;
        }
        if (!cancelled.getAsBoolean()) {
            output.finished(recording);
        }
    }

    private static void reportFailure(BooleanSupplier cancelled, PronunciationOutputBoundary output) {
        if (!cancelled.getAsBoolean()) {
            output.unavailable();
        }
    }

    @Override
    public void stop() {
        player.stop();
    }
}
