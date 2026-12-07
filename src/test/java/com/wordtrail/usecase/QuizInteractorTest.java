package com.wordtrail.usecase;

import com.wordtrail.entity.LearningProgress;
import com.wordtrail.entity.CurriculumWord;
import com.wordtrail.entity.QuizQuestion;
import java.util.*;
import com.wordtrail.entity.VocabularyWord;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuizInteractorTest {
    @Test void builtInAndPersonalDefinitionsUseTheFullBankWithoutRepeatingOrOfferingAnotherMeaningOfTheSameWord() {
        UseCaseFixture f = new UseCaseFixture();
        f.admin();
        f.store.words.clear();
        f.store.questions.clear();
        f.store.words.add(new VocabularyWord("seed-1", "journey", "Travel", "A trip.", "Example.", "Seed"));
        f.store.words.add(new VocabularyWord("p1", "transit", "Travel", "Passage.", "Example.", "Personal"));
        f.store.questions.add(new QuizQuestion("question-1", "seed-1", "What does \"journey\" mean?",
                List.of("A trip.", "Fixed one", "Fixed two", "Fixed three"), 0));
        List<CurriculumWord> bank = new ArrayList<>();
        bank.add(new CurriculumWord("c0", "journey", "Travel from place to place.", 1, "Test"));
        bank.add(new CurriculumWord("c1", "transit", "Movement between places.", 1, "Test"));
        for (int j = 0; j < 70; j++) {
            bank.add(new CurriculumWord("w" + j, "other" + j, "Bank definition " + j, 1, "Test"));
        }
        QuizInteractor quiz = new QuizInteractor(f.store, f.store, f.session, f.clock, new Random(5), bank);
        Set<String> previous = new HashSet<>();
        boolean changed = false;
        for (int run = 0; run < 3; run++) {
            Set<String> wrong = new HashSet<>();
            QuizUseCase.Question question = quiz.start("Travel", 2);
            for (int n = 0; n < 2; n++) {
                boolean journey = question.wordId.equals("seed-1");
                String answer = journey ? "A trip." : "Passage.";
                assertFalse(question.options.contains(journey ? "Travel from place to place." : "Movement between places."));
                for (String option : question.options) {
                    if (!option.equals(answer)) {
                        assertFalse(option.startsWith("Fixed "));
                        assertTrue(wrong.add(option), "Each distractor should be new in this quiz.");
                    }
                }
                assertEquals(n + 1, quiz.answer(question.options.indexOf(answer)).score);
                if (n == 0) { question = quiz.next(); }
            }
            assertTrue(wrong.stream().anyMatch(value -> value.startsWith("Bank definition")));
            if (run > 0 && !previous.equals(wrong)) { changed = true; }
            previous = wrong;
        }
        assertTrue(changed);
    }

    @Test
    void fewerThanFourDistinctDefinitionsCannotStartOrSaveAnUnanswerableQuiz() {
        UseCaseFixture f = new UseCaseFixture();
        f.admin();
        f.learner("alice");
        f.store.questions.clear();
        // Four words still provide only three distinct meanings, ignoring capitalization.
        f.store.words.set(3, new VocabularyWord("w3", "word3", "Nature",
                "DEFINITION0", "example", "original"));
        LearningProgress before = LearningProgress.empty().withReviewWord("w0", true);
        f.store.progress.put("alice", before);
        f.store.failSave = true;

        AppException failure = assertThrows(AppException.class, () -> f.quiz.start(null, 4));

        assertEquals("No questions are available. Add vocabulary with at least four different definitions.",
                failure.getMessage());
        assertEquals("Start a new quiz.", assertThrows(AppException.class, () -> f.quiz.answer(0)).getMessage());
        assertSame(before, f.store.getProgress("alice"));
        assertTrue(f.store.getProgress("alice").getAttempts().isEmpty());
        assertTrue(f.store.questions.isEmpty(), "A rejected quiz must not create stored questions.");
    }

    @Test void answersAreHiddenAndOnlyCompletedQuizzesAreSavedOnce() {
        UseCaseFixture f = new UseCaseFixture();
        f.admin();
        QuizUseCase.Question question = f.quiz.start("Travel", 20);
        assertEquals(3, question.total);
        assertEquals(-1, question.correctIndex);
        assertThrows(AppException.class, f.quiz::next);
        assertThrows(AppException.class, () -> f.quiz.answer(-1));
        for (int i = 0; i < 3; i++) {
            String correct = "correct" + question.wordId.substring(1);
            question = f.quiz.answer(question.options.indexOf(correct));
            assertTrue(question.answered);
            assertEquals(i + 1, question.score);
            assertThrows(AppException.class, () -> f.quiz.answer(0));
            if (i < 2) {
                assertTrue(f.store.getProgress("admin").getAttempts().isEmpty());
                question = f.quiz.next();
            }
        }
        assertTrue(question.finished);
        assertEquals(1, f.store.getProgress("admin").getAttempts().size());
        assertEquals(3, f.store.getProgress("admin").getAttempts().get(0).getCorrect());
        assertThrows(AppException.class, f.quiz::next);
    }

    @Test void failedFinalSaveCanBeRetriedWithoutDoubleCounting() {
        UseCaseFixture f = new UseCaseFixture();
        f.admin();
        QuizUseCase.Question question = f.quiz.start("Nature", 5);
        int answer = question.options.indexOf("correct3");
        f.store.failSave = true;
        assertThrows(AppException.class, () -> f.quiz.answer(answer));
        f.store.failSave = false;
        assertEquals(1, f.quiz.answer(answer).score);
        assertEquals(1, f.store.getProgress("admin").getAttempts().size());
    }

    @Test void abandonedSessionsNeverTransferToAnotherAccount() {
        UseCaseFixture f = new UseCaseFixture();
        f.admin();
        f.quiz.start(null, 5);
        f.learner("alice");
        assertThrows(AppException.class, () -> f.quiz.answer(0));
        assertTrue(f.store.getProgress("alice").getAttempts().isEmpty());
        assertThrows(AppException.class, () -> f.quiz.start("Missing", 5));
        assertThrows(AppException.class, () -> f.quiz.start(null, 0));
        QuizUseCase.Question question = f.quiz.start("Nature", 1);
        int wrong = (question.options.indexOf("correct3") + 1) % 4;
        assertEquals(0, f.quiz.answer(wrong).score);
    }

    @Test void correctChoiceMovesBetweenPositionsWithoutChangingScoring() {
        UseCaseFixture f = new UseCaseFixture(); f.admin();
        java.util.Set<Integer> positions = new java.util.HashSet<>();
        for (int i = 0; i < 16; i++) {
            QuizUseCase.Question question = f.quiz.start("Nature", 1);
            int correct = question.options.indexOf("correct3");
            positions.add(correct);
            assertEquals(4, new java.util.HashSet<>(question.options).size());
            assertEquals(1, f.quiz.answer(correct).score);
        }
        assertTrue(positions.size() > 1, "Correct answers must not always occupy the same position.");
    }
}
