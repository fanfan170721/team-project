package com.wordtrail.usecase;

import com.wordtrail.entity.EssayReview;
import com.wordtrail.entity.Role;
import com.wordtrail.entity.User;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EssayReviewInteractorTest {
    private static final EssayReview.Correction FIX = new EssayReview.Correction("Grammar", "She go", "She goes",
            "Use the third-person singular verb.");
    private static final EssayReview REVIEW = new EssayReview(24, 18, 22, 20, List.of(FIX), List.of("Add a specific example."));

    @Test void sendsAnExplicitSignedInDraftAndPresentsTheReviewedText() {
        SessionContext session = new SessionContext();
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<EssayReview> displayed = new AtomicReference<>();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, (text, key) -> {
            calls.incrementAndGet();
            assertEquals("She goes", FIX.revision);
            assertEquals("She go home.", text);
            return REVIEW;
        }, displayed::set);
        char[] token = "temporary".toCharArray();
        assertThrows(AppException.class, () -> useCase.analyze("She go home.", token));
        assertEquals(0, calls.get());
        assertArrayEquals(new char[9], token);
        session.signIn(new User("learner", "hash", Role.LEARNER));
        assertThrows(AppException.class, () -> useCase.analyze(null, null));
        assertThrows(AppException.class, () -> useCase.analyze("  ", null));
        assertThrows(AppException.class, () -> useCase.analyze("a".repeat(12001), null));
        useCase.analyze("  She go home.  ", "key".toCharArray());
        assertEquals(84, displayed.get().total());
        assertEquals(1, calls.get());
    }

    @Test void rejectsUnquotedEvidenceAndIllegalScoresButAllowsCleanDrafts() {
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, (s, k) -> REVIEW, r -> fail());
        assertThrows(AppException.class, () -> useCase.analyze("Different draft.", new char[0]));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(-1, 20, 20, 20, List.of(), List.of("Revise.")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(25, 26, 20, 20, List.of(), List.of("Revise.")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(1, 2, 3, 4, List.of(), List.of(" ")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.Correction("Scope", "x", "y", "why"));
        EssayReview clean = new EssayReview(25, 25, 25, 25, List.of(), List.of("Develop another example."));
        assertEquals(100, clean.total());
    }
}
