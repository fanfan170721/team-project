package com.wordtrail.usecase;

import com.wordtrail.entity.EssayReview;
import com.wordtrail.usecase.port.EssayReviewGateway;
import java.util.Arrays;

/** Sends only the explicitly submitted draft and accepts corrections grounded in that draft. */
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

    @Override public void analyze(String essay, char[] sessionKey) {
        try {
            session.requireUser();
            String draft = essay == null ? "" : essay.strip();
            if (draft.isEmpty() || draft.length() > MAX_CHARACTERS) {
                throw new AppException("Enter an English draft of 1 to 12,000 characters.");
            }
            EssayReview review = gateway.analyze(draft, sessionKey);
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
