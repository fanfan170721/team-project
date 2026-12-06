package com.wordtrail.entity;

/** The preceding submission and its feedback, used for one revision comparison. */
public final class EssayRevisionContext {
    public static final int MAX_DRAFT_CHARACTERS = 12000;
    private static final int MAX_FEEDBACK_CHARACTERS = 6000;
    public final String draft;
    public final String feedback;

    public EssayRevisionContext(String draft, String feedback) {
        if (draft == null || draft.isBlank() || draft.length() > MAX_DRAFT_CHARACTERS
                || feedback == null || feedback.isBlank()) {
            throw new IllegalArgumentException("A revision needs the previous submission and its feedback.");
        }
        this.draft = draft;
        String text = feedback.strip();
        int end = Math.min(text.length(), MAX_FEEDBACK_CHARACTERS);
        if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        this.feedback = text.substring(0, end);
    }
}
