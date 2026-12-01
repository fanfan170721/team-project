package com.wordtrail.usecase;

public interface EssayReviewInputBoundary {
    String newTopic(String previousTopic);
    void analyze(String essay, String topic, char[] sessionKey);

    default void analyze(String essay, char[] sessionKey) {
        analyze(essay, null, sessionKey);
    }
}
