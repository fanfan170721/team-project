package com.wordtrail.adapter;

import com.wordtrail.usecase.EssayReviewInputBoundary;

public final class EssayReviewController {
    private final EssayReviewInputBoundary input;
    private final EssayReviewPresenter presenter;

    public EssayReviewController(EssayReviewInputBoundary input, EssayReviewPresenter presenter) {
        this.input = input;
        this.presenter = presenter;
    }

    public synchronized String analyze(String essay, char[] sessionKey) {
        return ControllerCalls.call(() -> {
            input.analyze(essay, sessionKey);
            return presenter.result();
        });
    }
}
