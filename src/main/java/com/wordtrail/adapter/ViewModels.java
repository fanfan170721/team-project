package com.wordtrail.adapter;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Plain display data. Swing views do not import entities, repositories or interactors. */
public final class ViewModels {
    private ViewModels() { }

    public static final class Account {
        public final String username;
        public final boolean admin;
        public Account(String username, boolean admin) { this.username = username; this.admin = admin; }
    }

    public static final class Word {
        public final String id;
        public final String term;
        public final String topic;
        public final String definition;
        public final String example;
        public final String source;
        public final boolean saved;
        public final int reviewCount;
        public final String lastReviewed;
        public final ReviewTime reviewTime;
        public Word(String id, String term, String topic, String definition, String example, String source,
                    boolean saved, int reviewCount, String lastReviewed) {
            this(id, term, topic, definition, example, source, saved, reviewCount, lastReviewed, null);
        }

        public Word(String id, String term, String topic, String definition, String example, String source,
                    boolean saved, int reviewCount, String lastReviewed, Instant lastReviewedInstant) {
            this.id = id; this.term = term; this.topic = topic; this.definition = definition;
            this.example = example; this.source = source; this.saved = saved;
            this.reviewCount = reviewCount; this.lastReviewed = lastReviewed;
            this.reviewTime = new ReviewTime(lastReviewedInstant, lastReviewed);
        }
        @Override public String toString() { return term + " (" + topic + ")"; }
    }

    /** Keeps local display text while sorting by the actual instant, including during a DST overlap. */
    public static final class ReviewTime implements Comparable<ReviewTime> {
        private final Instant instant;
        private final String text;

        public ReviewTime(Instant instant, String text) {
            this.instant = instant;
            this.text = text;
        }

        @Override
        public int compareTo(ReviewTime other) {
            if (instant == null) {
                return other.instant == null ? 0 : -1;
            }
            if (other.instant == null) {
                return 1;
            }
            return instant.compareTo(other.instant);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof ReviewTime
                    && Objects.equals(instant, ((ReviewTime) other).instant);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(instant);
        }

        @Override
        public String toString() {
            return text;
        }
    }

    public static final class Library {
        public final List<String> topics;
        public final List<Word> words;
        public Library(List<String> topics, List<Word> words) {
            this.topics = List.copyOf(topics); this.words = List.copyOf(words);
        }
    }

    /** Account-specific display metadata, without exposing the persistence entity. */
    public static final class VocabularyProgress {
        public final Set<String> savedIds;
        public final Map<String, Integer> reviewCounts;
        public final Map<String, String> lastReviewed;
        public final Map<String, Instant> lastReviewedInstants;

        public VocabularyProgress(Set<String> savedIds, Map<String, Integer> reviewCounts,
                                  Map<String, String> lastReviewed) {
            this(savedIds, reviewCounts, lastReviewed, Map.of());
        }

        public VocabularyProgress(Set<String> savedIds, Map<String, Integer> reviewCounts,
                                  Map<String, String> lastReviewed, Map<String, Instant> lastReviewedInstants) {
            this.savedIds = Set.copyOf(savedIds);
            this.reviewCounts = Map.copyOf(reviewCounts);
            this.lastReviewed = Map.copyOf(lastReviewed);
            this.lastReviewedInstants = Map.copyOf(lastReviewedInstants);
        }
    }

    public static final class Card {
        public final Word word;
        public final String counter;
        public final boolean revealed;
        public final boolean studied;
        public final boolean reviewed;
        public Card(Word word, String counter, boolean revealed, boolean studied, boolean reviewed) {
            this.word = word; this.counter = counter; this.revealed = revealed; this.studied = studied;
            this.reviewed = reviewed;
        }
    }

    public static final class Quiz {
        public final String wordId;
        public final String term;
        public final String prompt;
        public final List<String> options;
        public final String counter;
        public final String feedback;
        public final boolean answered;
        public final boolean finished;
        public Quiz(String wordId, String term, String prompt, List<String> options, String counter,
                    String feedback, boolean answered, boolean finished) {
            this.wordId = wordId; this.term = term; this.prompt = prompt; this.options = List.copyOf(options);
            this.counter = counter; this.feedback = feedback; this.answered = answered; this.finished = finished;
        }
    }

    public static final class Dashboard {
        public final int studied;
        public final int totalWords;
        public final int saved;
        public final int quizzes;
        public final int accuracy;
        public final int streak;
        public final int reviews;
        public final List<String[]> dailyRows;
        public final List<String[]> quizRows;
        public Dashboard(int studied, int totalWords, int saved, int quizzes, int accuracy,
                         int streak, int reviews, List<String[]> dailyRows, List<String[]> quizRows) {
            this.studied = studied; this.totalWords = totalWords; this.saved = saved;
            this.quizzes = quizzes; this.accuracy = accuracy; this.streak = streak;
            this.reviews = reviews;
            this.dailyRows = List.copyOf(dailyRows); this.quizRows = List.copyOf(quizRows);
        }
    }

    public static final class Definition {
        public final String term;
        public final String definition;
        public final String example;
        public final String source;
        public Definition(String term, String definition, String example, String source) {
            this.term = term; this.definition = definition; this.example = example; this.source = source;
        }
    }
}
