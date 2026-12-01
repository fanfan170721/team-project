package com.wordtrail.adapter;

import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.EssayReviewOutputBoundary;

public final class EssayReviewPresenter implements EssayReviewOutputBoundary {
    private String result;

    @Override public void present(EssayReview review) {
        StringBuilder text = new StringBuilder();
        String maximum = "/" + review.pointsPerDimension();
        text.append("Practice score   ").append(review.total()).append(" / 100\n\n")
                .append("Spelling ").append(review.spelling).append(maximum)
                .append("     Grammar ").append(review.grammar).append(maximum)
                .append("     Clarity ").append(review.clarity).append(maximum)
                .append("     Organization ").append(review.organization).append(maximum).append("\n\n");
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
        for (int i = 0; i < review.suggestions.size(); i++) {
            text.append("\n").append(i + 1).append(". ").append(review.suggestions.get(i)).append("\n");
        }
        result = text.toString();
    }

    public String result() { return result; }
}
