package com.wordtrail.usecase;

import com.wordtrail.entity.EssayQuotation;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.entity.EssayRevisionContext;
import com.wordtrail.usecase.port.EssayReviewGateway;
import com.wordtrail.usecase.port.StudyRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Generates prompts locally and validates that feedback belongs to the submitted topic and draft. */
public final class EssayReviewInteractor implements EssayReviewInputBoundary {
    public static final int MAX_CHARACTERS = EssayRevisionContext.MAX_DRAFT_CHARACTERS;
    private final SessionContext session;
    private final StudyRepository study;
    private final EssayReviewGateway gateway;
    private final EssayReviewOutputBoundary output;

    public EssayReviewInteractor(SessionContext session, StudyRepository study,
                                 EssayReviewGateway gateway, EssayReviewOutputBoundary output) {
        this.session = session;
        this.study = study;
        this.gateway = gateway;
        this.output = output;
    }

    @Override public String newTopic(String previousTopic) {
        session.requireUser();
        return EssayTopics.next(previousTopic == null ? "" : previousTopic);
    }

    @Override public void analyze(String essay, String topic, EssayRevisionContext previous, char[] sessionKey) {
        analyze(essay, topic, previous, sessionKey, false);
    }

    @Override public void analyze(String essay, String topic, EssayRevisionContext previous, char[] sessionKey,
                                  boolean publicDemoConsent) {
        try {
            String username = session.requireUser().getUsername();
            String draft = essay == null ? "" : essay.strip();
            if (draft.isEmpty() || essay.length() > MAX_CHARACTERS) {
                throw new AppException("Enter an English draft of 1 to 12,000 characters.");
            }
            if (previous != null && draft.equals(previous.draft.strip())) {
                throw new AppException("Make a change to your draft before submitting a revision.");
            }
            if (topic != null && topic.isBlank()) {
                throw new AppException("Choose a writing topic or switch to free writing.");
            }
            int level = study.getStudy(username).level;
            EssayReview review = gateway.analyze(draft, topic, level, previous, sessionKey, publicDemoConsent);
            if ((previous == null) != (review.comparison == null)) {
                throw new AppException("The review did not match this submission. Your draft is still here.");
            }
            String reviewedTopic = review.topicFeedback == null ? null : review.topicFeedback.topic;
            if (!Objects.equals(topic, reviewedTopic)) {
                throw new AppException("The review did not match the selected writing topic. Please try again.");
            }
            output.present(feedbackForDraft(review, draft, previous));
        } finally {
            if (sessionKey != null) { Arrays.fill(sessionKey, '\0'); }
        }
    }

    private static EssayReview feedbackForDraft(EssayReview review, String draft, EssayRevisionContext previous) {
        List<EssayReview.Correction> corrections = new ArrayList<>();
        for (EssayReview.Correction item : review.corrections) {
            if (EssayQuotation.matches(draft, item.original).find()) {
                corrections.add(item);
            } else if (previous == null || !EssayQuotation.matches(previous.draft, item.original).find()) {
                throw new AppException("The feedback quoted text outside your draft. Please try again.");
            }
        }
        List<EssayReview.Suggestion> suggestions = new ArrayList<>();
        for (EssayReview.Suggestion item : review.annotations) {
            if (previous == null || item.quote.isBlank() || EssayQuotation.matches(draft, item.quote).find()
                    || !EssayQuotation.matches(previous.draft, item.quote).find()) {
                suggestions.add(item);
            }
        }
        if (corrections.size() == review.corrections.size() && suggestions.size() == review.annotations.size()) {
            return review;
        }
        return EssayReview.annotated(review.spelling, review.grammar, review.clarity, review.organization,
                corrections, suggestions, review.topicFeedback, review.comparison);
    }
}
