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
        display.accept("Recording unavailable. You can keep studying and try again later.");
    }

    private String attribution(RecordingAttribution recording) {
        return "Recorded voice: " + recording.accent + " | " + recording.source + " | " + recording.license;
    }
}
