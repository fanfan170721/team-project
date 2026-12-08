package com.wordtrail.usecase.port;

import com.wordtrail.entity.EssayReview;
import com.wordtrail.entity.EssayRevisionContext;

@FunctionalInterface
public interface EssayReviewGateway {
    /** A null topic requests the four-dimension free-writing rubric. */
    EssayReview analyze(String essay, String topic, int level, EssayRevisionContext previous, char[] sessionKey);

    default EssayReview analyze(String essay, String topic, int level, EssayRevisionContext previous,
                                char[] sessionKey, boolean publicDemoConsent) {
        return analyze(essay, topic, level, previous, sessionKey);
    }

    default EssayReview analyze(String essay, String topic, int level, char[] sessionKey) {
        return analyze(essay, topic, level, null, sessionKey);
    }

    default EssayReview analyze(String essay, String topic, char[] sessionKey) {
        return analyze(essay, topic, 1, sessionKey);
    }

    default EssayReview analyze(String essay, char[] sessionKey) {
        return analyze(essay, null, sessionKey);
    }
}
