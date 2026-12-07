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
        display.accept("Select or type a word to hear it.");
    }

    @Override
    public void loading() {
        display.accept("Generating speech on this device...");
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
        display.accept("The voice could not generate audio. Try Listen again.");
    }

    @Override
    public void playbackFailed() {
        display.accept("Audio was generated. Check the selected sound output and try Listen again.");
    }

    private String attribution(RecordingAttribution recording) {
        return "Voice: " + recording.accent + " | " + recording.source + " | " + recording.license;
    }
}
