package com.wordtrail.adapter;

import com.wordtrail.entity.EssayQuotation;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.EssayReviewOutputBoundary;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

public final class EssayReviewPresenter implements EssayReviewOutputBoundary {
    private String result;
    private EssayReview reviewed;

    @Override public void present(EssayReview review) {
        reviewed = review;
        StringBuilder text = new StringBuilder();
        String maximum = "/" + review.pointsPerDimension();
        text.append("Practice score   ").append(review.total()).append(" / 100\n\n")
                .append("Spelling ").append(review.spelling).append(maximum)
                .append("     Grammar ").append(review.grammar).append(maximum)
                .append("     Clarity ").append(review.clarity).append(maximum)
                .append("     Organization ").append(review.organization).append(maximum).append("\n\n");
        if (review.comparison != null) {
            appendChanges(text, "What improved", review.comparison.improved, "No specific improvement identified in this revision.");
            appendChanges(text, "What still needs work", review.comparison.remaining, "No outstanding changes identified.");
        }
        if (review.topicFeedback != null) {
            EssayReview.TopicFeedback topic = review.topicFeedback;
            text.append("Topic relevance   ").append(topic.score).append(maximum)
                    .append("\n").append(topic.topic).append("\n\n").append(topic.assessment)
                    .append("\nNext revision: ").append(topic.advice).append("\n\n");
        }
        text.append("Spelling and grammar\n\n");
        if (review.corrections.isEmpty()) { text.append("No spelling or grammar corrections identified.\n\n"); }
        for (EssayReview.Correction item : review.corrections) {
            text.append(item.kind).append("   “").append(item.original).append("” → ")
                    .append(item.revision.isEmpty() ? "(remove)" : "“" + item.revision + "”")
                    .append("\n").append(item.reason).append("\n\n");
        }
        text.append("Revision suggestions\n");
        if (review.annotations.isEmpty()) { text.append("\nNo further revisions suggested.\n"); }
        int number = 0;
        for (EssayReview.Suggestion suggestion : review.annotations) {
            text.append("\n").append(++number).append(". ");
            if (!suggestion.quote.isEmpty()) {
                text.append(suggestion.priority.substring(0, 1).toUpperCase(Locale.ROOT))
                        .append(suggestion.priority.substring(1)).append(" priority · “")
                        .append(suggestion.quote).append("”\n");
            }
            text.append(suggestion.advice).append("\n");
        }
        result = text.toString();
    }

    public String result() { return result; }

    private static void appendChanges(StringBuilder text, String heading, List<String> points, String empty) {
        text.append(heading).append("\n");
        if (points.isEmpty()) { text.append(empty).append("\n"); }
        for (String point : points) { text.append("• ").append(point).append("\n"); }
        text.append("\n");
    }

    EssayReviewReport forDraft(String draft, String topic) {
        List<EssayReviewReport.Passage> passages = new ArrayList<>();
        for (EssayReview.Correction item : reviewed.corrections) {
            markUnique(passages, draft, item.original, EssayReviewReport.Mark.ERROR);
        }
        for (EssayReview.Suggestion item : reviewed.annotations) {
            markUnique(passages, draft, item.quote,
                    EssayReviewReport.Mark.valueOf(item.priority.toUpperCase(Locale.ROOT)));
        }
        return new EssayReviewReport(draft, topic, result, passages);
    }

    private static void markUnique(List<EssayReviewReport.Passage> passages, String draft, String quote,
                                   EssayReviewReport.Mark mark) {
        if (quote.isBlank()) { return; }
        Matcher matches = EssayQuotation.matches(draft, quote);
        if (!matches.find()) { return; }
        int start = matches.start();
        if (!matches.find(start + 1)) {
            passages.add(new EssayReviewReport.Passage(start, start + quote.length(), mark));
        }
    }
}
