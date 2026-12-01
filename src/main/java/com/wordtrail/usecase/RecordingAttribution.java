package com.wordtrail.usecase;

/** Identifies the recording that was actually selected, including an accent fallback. */
public final class RecordingAttribution {
    public final String accent;
    public final String source;
    public final String license;

    public RecordingAttribution(String accent, String source, String license) {
        this.accent = accent;
        this.source = source;
        this.license = license;
    }
}
