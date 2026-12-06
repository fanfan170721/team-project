package com.wordtrail.adapter;

import com.wordtrail.usecase.EssayReviewInputBoundary;
import com.wordtrail.entity.EssayRevisionContext;

public final class EssayReviewController {
    private final EssayReviewInputBoundary input;
    private final EssayReviewPresenter presenter;

    public EssayReviewController(EssayReviewInputBoundary input, EssayReviewPresenter presenter) {
        this.input = input;
        this.presenter = presenter;
    }

    public String newTopic(String previousTopic) {
        return ControllerCalls.call(() -> input.newTopic(previousTopic));
    }

    public String analyze(String essay, char[] sessionKey) {
        return analyze(essay, null, sessionKey);
    }

    public synchronized String analyze(String essay, String topic, char[] sessionKey) {
        return review(essay, topic, sessionKey).feedback;
    }

    public synchronized EssayReviewReport review(String essay, String topic, char[] sessionKey) {
        return ControllerCalls.call(() -> {
            input.analyze(essay, topic, sessionKey);
            return presenter.forDraft(essay, topic);
        });
    }

    public synchronized EssayReviewReport revise(String essay, EssayReviewReport previous, char[] sessionKey) {
        return ControllerCalls.call(() -> {
            EssayRevisionContext context = new EssayRevisionContext(previous.draft, previous.feedback);
            input.analyze(essay, previous.topic, context, sessionKey);
            return presenter.forDraft(essay, previous.topic);
        });
    }
}
