package com.wordtrail.usecase.port;

import com.wordtrail.entity.EssayReview;

public interface EssayReviewGateway {
    EssayReview analyze(String essay, char[] sessionKey);
}
