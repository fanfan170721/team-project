package com.wordtrail.entity;

import java.util.List;
import java.util.stream.Collectors;

/** A practice score out of 100, with a fifth dimension when the learner writes to a topic. */
public final class EssayReview {
    public final int spelling;
    public final int grammar;
    public final int clarity;
    public final int organization;
    public final TopicFeedback topicFeedback;
    public final Comparison comparison;
    public final List<Correction> corrections;
    public final List<String> suggestions;
    public final List<Suggestion> annotations;

    public EssayReview(int spelling, int grammar, int clarity, int organization,
                      List<Correction> corrections, List<String> suggestions) {
        this(spelling, grammar, clarity, organization, corrections, suggestions, null);
    }

    public EssayReview(int spelling, int grammar, int clarity, int organization,
                      List<Correction> corrections, List<String> suggestions, TopicFeedback topicFeedback) {
        this(spelling, grammar, clarity, organization, corrections, topicFeedback,
                suggestions.stream().map(Suggestion::general).collect(Collectors.toList()), null);
    }

    public static EssayReview annotated(int spelling, int grammar, int clarity, int organization,
                                        List<Correction> corrections, List<Suggestion> annotations,
                                        TopicFeedback topicFeedback) {
        return annotated(spelling, grammar, clarity, organization, corrections, annotations, topicFeedback, null);
    }

    public static EssayReview annotated(int spelling, int grammar, int clarity, int organization,
                                        List<Correction> corrections, List<Suggestion> annotations,
                                        TopicFeedback topicFeedback, Comparison comparison) {
        return new EssayReview(spelling, grammar, clarity, organization, corrections, topicFeedback, annotations, comparison);
    }

    private EssayReview(int spelling, int grammar, int clarity, int organization, List<Correction> corrections,
                        TopicFeedback topicFeedback, List<Suggestion> annotations, Comparison comparison) {
        this.topicFeedback = topicFeedback;
        this.comparison = comparison;
        int maximum = pointsPerDimension();
        this.spelling = points(spelling, maximum);
        this.grammar = points(grammar, maximum);
        this.clarity = points(clarity, maximum);
        this.organization = points(organization, maximum);
        this.corrections = List.copyOf(corrections);
        this.annotations = List.copyOf(annotations);
        this.suggestions = this.annotations.stream().map(item -> item.advice).collect(Collectors.toUnmodifiableList());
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

    /** Concise observations comparing the current text with its immediately preceding draft. */
    public static final class Comparison {
        public final List<String> improved;
        public final List<String> remaining;

        public Comparison(List<String> improved, List<String> remaining) {
            this.improved = observations(improved);
            this.remaining = observations(remaining);
        }

        private static List<String> observations(List<String> items) {
            if (items.size() > 3 || items.stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("A comparison section accepts up to three nonblank observations.");
            }
            return List.copyOf(items);
        }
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

    /** An empty quote means that the advice applies to the whole draft. */
    public static final class Suggestion {
        public final String quote;
        public final String priority;
        public final String advice;

        public Suggestion(String quote, String priority, String advice) {
            if (!List.of("high", "medium", "low").contains(priority) || advice.isBlank()) {
                throw new IllegalArgumentException("A revision suggestion needs a valid priority and advice.");
            }
            this.quote = quote;
            this.priority = priority;
            this.advice = advice;
        }

        /** Older reviews carried advice without a quoted passage. */
        public static Suggestion general(String advice) {
            return new Suggestion("", "low", advice);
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
