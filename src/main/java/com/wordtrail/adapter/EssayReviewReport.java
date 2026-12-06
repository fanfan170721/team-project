package com.wordtrail.adapter;

import java.util.List;

/** A submission snapshot, with offsets into exactly the text the writer submitted. */
public final class EssayReviewReport {
    public enum Mark { ERROR, HIGH, MEDIUM, LOW }

    public static final class Passage {
        public final int start;
        public final int end;
        public final Mark mark;

        Passage(int start, int end, Mark mark) {
            this.start = start;
            this.end = end;
            this.mark = mark;
        }
    }

    public final String draft;
    public final String topic;
    public final String feedback;
    public final List<Passage> passages;

    EssayReviewReport(String draft, String topic, String feedback, List<Passage> passages) {
        this.draft = draft;
        this.topic = topic;
        this.feedback = feedback;
        this.passages = List.copyOf(passages);
    }
}
