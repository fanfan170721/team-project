package com.wordtrail.entity;

import java.util.List;

/** A practice score out of 100, with a fifth dimension when the learner writes to a topic. */
public final class EssayReview {
    public final int spelling;
    public final int grammar;
    public final int clarity;
    public final int organization;
    public final TopicFeedback topicFeedback;
    public final List<Correction> corrections;
    public final List<String> suggestions;

    public EssayReview(int spelling, int grammar, int clarity, int organization,
                      List<Correction> corrections, List<String> suggestions) {
        this(spelling, grammar, clarity, organization, corrections, suggestions, null);
    }

    public EssayReview(int spelling, int grammar, int clarity, int organization,
                      List<Correction> corrections, List<String> suggestions, TopicFeedback topicFeedback) {
        this.topicFeedback = topicFeedback;
        int maximum = pointsPerDimension();
        this.spelling = points(spelling, maximum);
        this.grammar = points(grammar, maximum);
        this.clarity = points(clarity, maximum);
        this.organization = points(organization, maximum);
        this.corrections = List.copyOf(corrections);
        this.suggestions = List.copyOf(suggestions);
        if (this.suggestions.isEmpty() || this.suggestions.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("A review needs a specific revision suggestion.");
        }
    }

    public int pointsPerDimension() { return topicFeedback == null ? 25 : 20; }

    private static int points(int score, int maximum) {
        if (score < 0 || score > maximum) {
            throw new IllegalArgumentException("The score is outside the range for this rubric.");
        }
        return score;
    }

    public int total() {
        return spelling + grammar + clarity + organization + (topicFeedback == null ? 0 : topicFeedback.score);
    }

    public static final class TopicFeedback {
        public final String topic;
        public final int score;
        public final String assessment;
        public final String advice;

        public TopicFeedback(String topic, int score, String assessment, String advice) {
            if (topic.isBlank() || assessment.isBlank() || advice.isBlank()) {
                throw new IllegalArgumentException("Topic feedback needs the prompt, an explanation and revision advice.");
            }
            this.topic = topic;
            this.score = points(score, 20);
            this.assessment = assessment;
            this.advice = advice;
        }
    }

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
