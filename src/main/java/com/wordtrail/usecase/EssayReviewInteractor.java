package com.wordtrail.usecase;

import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.port.EssayReviewGateway;
import java.util.Arrays;
import java.util.Objects;

/** Generates prompts locally and validates that feedback belongs to the submitted topic and draft. */
public final class EssayReviewInteractor implements EssayReviewInputBoundary {
    public static final int MAX_CHARACTERS = 12000;
    private final SessionContext session;
    private final EssayReviewGateway gateway;
    private final EssayReviewOutputBoundary output;

    public EssayReviewInteractor(SessionContext session, EssayReviewGateway gateway, EssayReviewOutputBoundary output) {
        this.session = session;
        this.gateway = gateway;
        this.output = output;
    }

    @Override public String newTopic(String previousTopic) {
        session.requireUser();
        return EssayTopics.next(previousTopic == null ? "" : previousTopic);
    }

    @Override public void analyze(String essay, String topic, char[] sessionKey) {
        try {
            session.requireUser();
            String draft = essay == null ? "" : essay.strip();
            if (draft.isEmpty() || draft.length() > MAX_CHARACTERS) {
                throw new AppException("Enter an English draft of 1 to 12,000 characters.");
            }
            if (topic != null && topic.isBlank()) {
                throw new AppException("Choose a writing topic or switch to free writing.");
            }
            EssayReview review = gateway.analyze(draft, topic, sessionKey);
            String reviewedTopic = review.topicFeedback == null ? null : review.topicFeedback.topic;
            if (!Objects.equals(topic, reviewedTopic)) {
                throw new AppException("The review did not match the selected writing topic. Please try again.");
            }
            for (EssayReview.Correction correction : review.corrections) {
                if (!draft.contains(correction.original)) {
                    throw new AppException("The feedback quoted text outside your draft. Please try again.");
                }
            }
            output.present(review);
        } finally {
            if (sessionKey != null) { Arrays.fill(sessionKey, '\0'); }
        }
    }
}
