package com.wordtrail.usecase;

import java.util.function.BooleanSupplier;

public interface PronunciationUseCase {
    void speak(String word, String accent, BooleanSupplier cancelled, PronunciationOutputBoundary output);
    void stop();
}
