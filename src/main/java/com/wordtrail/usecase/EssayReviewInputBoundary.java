package com.wordtrail.usecase;

import com.wordtrail.entity.EssayRevisionContext;

public interface EssayReviewInputBoundary {
    String newTopic(String previousTopic);
    void analyze(String essay, String topic, EssayRevisionContext previous, char[] sessionKey);

    default void analyze(String essay, String topic, EssayRevisionContext previous, char[] sessionKey,
                         boolean publicDemoConsent) {
        analyze(essay, topic, previous, sessionKey);
    }

    default void analyze(String essay, String topic, char[] sessionKey) {
        analyze(essay, topic, null, sessionKey);
    }

    default void analyze(String essay, char[] sessionKey) {
        analyze(essay, null, sessionKey);
    }
}
