package com.wordtrail.usecase;

/** Playback events for one request. */
public interface PronunciationOutputBoundary {
    void invalidWord();
    void loading();
    void playing(RecordingAttribution recording);
    void finished(RecordingAttribution recording);
    void unavailable();
    void playbackFailed();
}
