package com.wordtrail.data;

import com.wordtrail.app.Application;
import com.wordtrail.entity.LearningProgress;
import com.wordtrail.entity.Role;
import com.wordtrail.entity.User;
import com.wordtrail.entity.VocabularyWord;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TopicLearningTest {
    @TempDir Path directory;

    @Test void aFreshAccountCanBrowseStudyAndAnswerQuestionsFromEveryThematicPool() throws Exception {
        try (Application app = new Application(directory)) {
            var controller = app.controller();
            controller.setup("reader", "password123".toCharArray());
            var library = controller.browse(null, "");
            assertEquals(7504, library.words.stream().map(w -> w.term).distinct().count());
            assertEquals(69, library.topics.size());
            assertTrue(library.words.stream().anyMatch(w -> w.term.equals("drought") && w.topic.equals("Weather and climate")));
            assertTrue(library.words.stream().anyMatch(w -> w.term.equals("teach") && w.topic.equals("Education and teaching")
                    && w.definition.contains("knowledge") && w.source.contains("WordNet")));
            assertTrue(library.words.stream().anyMatch(w -> w.term.equals("chapter") && w.topic.equals("Books and publishing")));
            var mouse = library.words.stream().filter(w -> w.term.equals("mouse")).findFirst().orElseThrow();
            assertEquals("Technology", mouse.topic);
            assertTrue(mouse.definition.toLowerCase().contains("computer"), mouse.definition);
            assertTrue(mouse.source.contains("WordNet"));
            Map<String, Long> sizes = library.words.stream().collect(Collectors.groupingBy(w -> w.topic, Collectors.counting()));
            Set<String> browsedIds = new HashSet<>();
            for (String topic : library.topics) {
                var filtered = controller.browse(topic, "").words;
                assertEquals(sizes.get(topic).longValue(), filtered.size(), topic);
                assertTrue(filtered.size() >= 25, topic);
                for (var word : filtered) {
                    assertEquals(topic, word.topic);
                    assertTrue(browsedIds.add(word.id), word.term);
                }
                var question = controller.startQuiz(topic, 100);
                assertTrue(question.counter.endsWith("of " + Math.min(100, sizes.get(topic))));
                assertTrue(library.words.stream().anyMatch(w -> w.id.equals(question.wordId) && w.topic.equals(topic) && w.term.equals(question.term)));
                var card = controller.startCards(topic, false);
                assertEquals(topic, card.word.topic);
                assertTrue(card.counter.endsWith("of " + sizes.get(topic)), card.counter);
            }
            assertEquals(7504, browsedIds.size());
            Set<String> terms = new HashSet<>();
            var question = controller.startQuiz("Movement", 100);
            for (int i = 0; i < 100; i++) {
                assertTrue(terms.add(question.term), question.term);
                controller.answer(0);
                if (i < 99) { question = controller.nextQuestion(); }
            }
            assertEquals(1, controller.dashboard().quizRows.size());
        }
    }

    @Test void existingGuidedProgressStaysPrivateAndAThematicWordSurvivesBackup() throws Exception {
        String bundled;
        String term;
        Path archive = directory.resolve("backup.json");
        try (JsonFileStore store = new JsonFileStore(directory.resolve("from"))) {
            store.createUser(new User("alice", "hash", Role.ADMIN));
            VocabularyWord word = store.getWords().stream().filter(w -> w.getId().startsWith("guided-")).findFirst().orElseThrow();
            bundled = word.getId();
            term = word.getTerm();
            store.saveProgress("alice", LearningProgress.empty().withPersonalWord(new VocabularyWord(bundled,
                    term, "Level 1", word.getDefinition(), "", "Older guided round")).withDefinition(bundled, "My saved gloss.")
                    .withReviewWord(bundled, true));
            store.exportLearning("alice", archive.toString());
        }
        try (JsonFileStore store = new JsonFileStore(directory.resolve("to"))) {
            store.createUser(new User("bob", "hash", Role.LEARNER));
            var inspection = store.inspectLearning("bob", archive.toString());
            store.restoreLearning("bob", archive.toString(), inspection.digest);
        }
        try (JsonFileStore store = new JsonFileStore(directory.resolve("to"))) {
            assertEquals("My saved gloss.", store.getProgress("bob").getDefinitions().get(bundled));
            assertTrue(store.getProgress("bob").getReviewWordIds().contains(bundled));
        }
    }
}
