package com.wordtrail.adapter;

import com.wordtrail.usecase.PronunciationOutputBoundary;
import com.wordtrail.usecase.RecordingAttribution;
import java.util.function.Consumer;

final class PronunciationPresenter implements PronunciationOutputBoundary {
    private final Consumer<String> display;

    PronunciationPresenter(Consumer<String> display) {
        this.display = display;
    }

    @Override
    public void invalidWord() {
        display.accept("Select a word of at most 100 characters.");
    }

    @Override
    public void loading() {
        display.accept("Loading recorded pronunciation...");
    }

    @Override
    public void playing(RecordingAttribution recording) {
        display.accept(attribution(recording));
    }

    @Override
    public void finished(RecordingAttribution recording) {
        display.accept("Finished. " + attribution(recording));
    }

    @Override
    public void unavailable() {
        display.accept("No recording could be loaded. Check your connection and try Listen again.");
    }

    @Override
    public void playbackFailed() {
        display.accept("Recording downloaded, but playback failed. Check the selected sound output and try Listen again.");
    }

    private String attribution(RecordingAttribution recording) {
        return "Recorded voice: " + recording.accent + " | " + recording.source + " | " + recording.license;
    }
}
