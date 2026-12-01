package com.wordtrail.entity;

import java.util.List;

/** Four equally weighted dimensions for English writing practice. */
public final class EssayReview {
    public final int spelling;
    public final int grammar;
    public final int clarity;
    public final int organization;
    public final List<Correction> corrections;
    public final List<String> suggestions;

    public EssayReview(int spelling, int grammar, int clarity, int organization,
                      List<Correction> corrections, List<String> suggestions) {
        this.spelling = points(spelling);
        this.grammar = points(grammar);
        this.clarity = points(clarity);
        this.organization = points(organization);
        this.corrections = List.copyOf(corrections);
        this.suggestions = List.copyOf(suggestions);
        if (this.suggestions.isEmpty() || this.suggestions.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("A review needs a specific revision suggestion.");
        }
    }

    private static int points(int score) {
        if (score < 0 || score > 25) { throw new IllegalArgumentException("Each dimension is scored from 0 to 25."); }
        return score;
    }

    public int total() { return spelling + grammar + clarity + organization; }

    public static final class Correction {
        public final String kind;
        public final String original;
        public final String revision;
        public final String reason;

        public Correction(String kind, String original, String revision, String reason) {
            if (!List.of("Spelling", "Grammar").contains(kind) || original.isBlank() || reason.isBlank()) {
                throw new IllegalArgumentException("Invalid correction.");
            }
            this.kind = kind;
            this.original = original;
            this.revision = revision;
            this.reason = reason;
        }
    }
}
