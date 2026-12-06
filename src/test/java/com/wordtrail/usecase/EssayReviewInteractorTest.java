package com.wordtrail.usecase;

import com.wordtrail.data.JsonFileStore;
import com.wordtrail.entity.EssayReview;
import com.wordtrail.entity.EssayRevisionContext;
import com.wordtrail.entity.StudyState;
import com.wordtrail.usecase.port.EssayReviewGateway;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import com.wordtrail.entity.Role;
import com.wordtrail.entity.User;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EssayReviewInteractorTest {
    @TempDir Path directory;
    private JsonFileStore store;

    @BeforeEach void open() {
        store = new JsonFileStore(directory);
        store.createUser(new User("learner", "hash", Role.LEARNER));
    }

    @AfterEach void close() throws Exception { store.close(); }

    @Test void usesTheSignedInWritersCurrentLevelForEachSubmission() {
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        AtomicInteger sentLevel = new AtomicInteger();
        EssayReviewGateway gateway = (draft, topic, level, previous, key) -> {
            sentLevel.set(level);
            return REVIEW;
        };
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store, gateway, ignored -> { });
        StudyState study = store.getStudy("learner");
        study.level = 14;
        store.saveStudy("learner", study, store.getProgress("learner"));
        useCase.analyze("She go home.", null);
        assertEquals(14, sentLevel.get());
        User other = new User("new-writer", "hash", Role.LEARNER);
        store.createUser(other);
        session.signIn(other);
        useCase.analyze("She go home.", null);
        assertEquals(1, sentLevel.get());
        assertSame(REVIEW, gateway.analyze("She go home.", null, null));
        assertSame(REVIEW, gateway.analyze("She go home.", null));
    }
    private static final EssayReview.Correction FIX = new EssayReview.Correction("Grammar", "She go", "She goes",
            "Use the third-person singular verb.");
    private static final EssayReview REVIEW = new EssayReview(24, 18, 22, 20, List.of(FIX), List.of("Add a specific example."));

    @Test void comparesOnlyEditedSubmissionsAndRequiresAComparisonForEveryRevision() {
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        String earlier = "Trees gives shade.";
        EssayRevisionContext context = new EssayRevisionContext(earlier, "Correct subject-verb agreement.");
        EssayReview revised = EssayReview.annotated(25, 25, 25, 25, List.of(), List.of(), null,
                new EssayReview.Comparison(List.of("The verb now agrees with its subject."), List.of()));
        AtomicReference<EssayReview> next = new AtomicReference<>(revised);
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<EssayReview> shown = new AtomicReference<>();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store, (text, topic, level, prior, key) -> {
            calls.incrementAndGet();
            return next.get();
        }, shown::set);
        assertThrows(AppException.class, () -> useCase.analyze("  " + earlier, null, context, null));
        assertEquals(0, calls.get());
        useCase.analyze("Trees give shade.", null, context, null);
        assertSame(revised, shown.get());
        assertThrows(AppException.class, () -> useCase.analyze("Trees give shade.", null));
        next.set(REVIEW);
        assertThrows(AppException.class, () -> useCase.analyze("Trees give shade.", null, context, null));
    }

    @Test void preservesThePreviousDraftAndBoundsPriorFeedbackWithoutSplittingUnicode() {
        String previous = "  Original draft.\n";
        String prefix = "A".repeat(5999);
        EssayRevisionContext context = new EssayRevisionContext(previous, prefix + "🌳 and more");
        assertEquals(previous, context.draft);
        assertEquals(prefix, context.feedback);
        assertThrows(IllegalArgumentException.class, () -> new EssayRevisionContext("", "Feedback"));
        assertThrows(IllegalArgumentException.class, () -> new EssayRevisionContext("x".repeat(12001), "Feedback"));
        assertThrows(IllegalArgumentException.class, () -> new EssayRevisionContext("A draft", " "));
    }

    @Test void aRevisionKeepsScoresAndCurrentEvidenceWhenTheReviewerRepeatsAnEarlierCorrection() {
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        EssayRevisionContext earlier = new EssayRevisionContext("My friend come. We stil wait.", "Correct the verb.");
        EssayReview.Correction stale = new EssayReview.Correction("Grammar", "come", "comes", "Agreement.");
        EssayReview.Correction valid = new EssayReview.Correction("Spelling", "stil", "still", "Double the l.");
        EssayReview.Suggestion oldAdvice = new EssayReview.Suggestion("My friend come", "high", "Change the verb.");
        EssayReview.Suggestion newAdvice = new EssayReview.Suggestion("We stil wait.", "low", "Say where you wait.");
        EssayReview revised = EssayReview.annotated(23, 25, 24, 23, List.of(stale, valid),
                List.of(oldAdvice, newAdvice), null, new EssayReview.Comparison(List.of("Agreement improved."), List.of()));
        AtomicReference<EssayReview> shown = new AtomicReference<>();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store,
                (text, topic, level, prior, key) -> revised, shown::set);
        useCase.analyze("My friend comes. We stil wait.", null, earlier, null);
        assertEquals(List.of(valid), shown.get().corrections);
        assertEquals(List.of(newAdvice), shown.get().annotations);
        assertSame(revised.comparison, shown.get().comparison);
        assertEquals(revised.total(), shown.get().total());
        assertThrows(AppException.class, () -> useCase.analyze("My friend comes. We still wait.", null,
                new EssayRevisionContext("My friend arrives. We are waiting.", "Give a time."), null));
    }

    @Test void sendsAnExplicitSignedInDraftAndPresentsTheReviewedText() {
        SessionContext session = new SessionContext();
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<EssayReview> displayed = new AtomicReference<>();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store, (text, topic, level, previous, key) -> {
            assertNull(topic);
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

    @Test void generatesTopicsLocallyAndEveryRerollChangesTheQuestion() {
        SessionContext session = new SessionContext();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store,
                (draft, topic, level, previous, key) -> { throw new AssertionError("Generating a topic must stay offline."); },
                ignored -> fail("No review should be presented."));
        assertThrows(AppException.class, () -> useCase.newTopic(null));
        session.signIn(new User("learner", "hash", Role.LEARNER));
        String current = useCase.newTopic(null);
        for (int i = 0; i < 40; i++) {
            int end = current.indexOf('?') + 1;
            assertTrue(end > 1);
            assertFalse(current.substring(end).isBlank(), "The prompt includes a writing task.");
            String next = useCase.newTopic(current);
            assertFalse(next.startsWith(current.substring(0, end)), "New topic must change the question.");
            current = next;
        }
    }

    @Test void validatesTheTopicAndKeepsEachRubricOutOf100() {
        String prompt = "Should a library stay open later?";
        EssayReview.TopicFeedback relevance = new EssayReview.TopicFeedback(prompt, 12,
                "The draft mentions opening hours but gives no example.", "Show how a late shift affects a reader.");
        EssayReview review = new EssayReview(20, 20, 19, 18, List.of(), List.of("Support the claim."), relevance);
        assertEquals(89, review.total());
        assertEquals(20, review.pointsPerDimension());
        assertEquals(25, REVIEW.pointsPerDimension());
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(21, 20, 19, 18,
                List.of(), List.of("Revise."), relevance));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.TopicFeedback(prompt, 21, "Reason", "Advice"));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.TopicFeedback(" ", 12, "Reason", "Advice"));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.TopicFeedback(prompt, 12, " ", "Advice"));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.TopicFeedback(prompt, 12, "Reason", " "));
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        AtomicReference<EssayReview> displayed = new AtomicReference<>();
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store, (text, topic, level, previous, key) -> review, displayed::set);
        char[] token = "key".toCharArray();
        assertThrows(AppException.class, () -> useCase.analyze("Draft", " ", token));
        assertArrayEquals(new char[3], token);
        assertThrows(AppException.class, () -> useCase.analyze("Draft", null, null));
        assertThrows(AppException.class, () -> useCase.analyze("Draft", "Another topic?", null));
        assertNull(displayed.get());
        useCase.analyze("Draft", prompt, null);
        assertSame(review, displayed.get());
        EssayReviewInteractor missing = new EssayReviewInteractor(session, store, (text, topic, level, previous, key) -> REVIEW, ignored -> fail());
        assertThrows(AppException.class, () -> missing.analyze("She go home.", prompt, null));
    }

    @Test void rejectsUnquotedEvidenceAndIllegalScoresButAllowsCleanDrafts() {
        SessionContext session = new SessionContext();
        session.signIn(new User("learner", "hash", Role.LEARNER));
        EssayReviewInteractor useCase = new EssayReviewInteractor(session, store, (s, topic, level, previous, k) -> REVIEW, r -> fail());
        assertThrows(AppException.class, () -> useCase.analyze("Different draft.", new char[0]));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(-1, 20, 20, 20, List.of(), List.of("Revise.")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(25, 26, 20, 20, List.of(), List.of("Revise.")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview(1, 2, 3, 4, List.of(), List.of(" ")));
        assertThrows(IllegalArgumentException.class, () -> new EssayReview.Correction("Scope", "x", "y", "why"));
        EssayReview clean = new EssayReview(25, 25, 25, 25, List.of(), List.of("Develop another example."));
        assertEquals(100, clean.total());
    }
}
