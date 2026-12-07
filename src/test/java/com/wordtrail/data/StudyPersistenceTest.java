package com.wordtrail.data;

import com.wordtrail.app.Application;
import com.wordtrail.entity.StudyState;
import com.wordtrail.usecase.AppException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class StudyPersistenceTest {
    @TempDir Path directory;

    @Test void legacyProfilesLoadWithoutStudyWritesAndUnrelatedProgressSavesPreserveTheRound() throws Exception {
        try (Application app = new Application(directory)) {
            app.controller().setup("allen", "password123".toCharArray());
        }
        byte[] legacy = Files.readAllBytes(directory.resolve("wordtrail.json"));
        try (JsonFileStore store = new JsonFileStore(directory)) {
            assertNull(store.getStudy("allen").round);
            assertArrayEquals(legacy, Files.readAllBytes(directory.resolve("wordtrail.json")));
            assertThrows(AppException.class, () -> store.saveStudy("missing", new StudyState(), store.getProgress("allen")));
        }
        String token;
        try (Application app = new Application(directory)) {
            app.controller().login("allen", "password123".toCharArray());
            token = app.controller().study().start().round.token;
            String word = app.controller().browse(null, "").words.get(0).id;
            app.controller().saveWord(word, true);
        }
        try (Application app = new Application(directory)) {
            app.controller().login("allen", "password123".toCharArray());
            assertEquals(token, app.controller().study().show().round.token);
            assertEquals(1, app.controller().reviewList().words.size());
        }
    }

    @Test void corruptStudySnapshotIsReportedAndItsOriginalBytesArePreserved() throws Exception {
        try (Application app = new Application(directory)) {
            app.controller().setup("allen", "password123".toCharArray());
            app.controller().study().start();
        }
        Path file = directory.resolve("wordtrail.json");
        JSONObject data = new JSONObject(Files.readString(file));
        data.getJSONObject("guidedStudy").getJSONObject("allen").getJSONObject("round").put("position", 999);
        Files.writeString(file, data.toString());
        byte[] corrupt = Files.readAllBytes(file);
        assertThrows(AppException.class, () -> new JsonFileStore(directory));
        assertArrayEquals(corrupt, Files.readAllBytes(file));
    }
    @Test void legacyFixedPlacementKeepsTheVisibleQuestionAndAdaptsAfterTheNextAnswer() throws Exception {
        String visibleId;
        java.util.List<String> visibleOptions;
        try (Application app = new Application(directory)) {
            app.controller().setup("reader", "password123".toCharArray());
            app.controller().study().start();
        }
        try (JsonFileStore store = new JsonFileStore(directory)) {
            StudyState profile = store.getStudy("reader");
            var fixed = new StudyState.Round(profile.round);
            fixed.mode = "ASSESSMENT";
            fixed.phase = "TEST";
            fixed.position = 1;
            fixed.firstCorrect = 1;
            var previous = fixed.questions.get(0);
            fixed.answers.add(new int[]{1, 0, previous.options.indexOf(previous.definition)});
            visibleId = fixed.questions.get(1).id;
            visibleOptions = fixed.questions.get(1).options;
            profile.assessment = fixed;
            store.saveStudy("reader", profile, store.getProgress("reader"));
        }
        try (Application app = new Application(directory)) {
            app.controller().login("reader", "password123".toCharArray());
            var study = app.controller().study();
            var current = study.assess().assessment;
            assertEquals(visibleOptions, current.options);
            current = study.answer(current.token, current.options.indexOf(current.definition), true).assessment;
            assertEquals(3, current.position);
            assertEquals(2, current.level);
        }
        try (JsonFileStore store = new JsonFileStore(directory)) {
            var current = store.getStudy("reader").assessment;
            assertEquals(3, current.questions.size());
            assertEquals(visibleId, current.questions.get(1).id);
            assertEquals(visibleOptions, current.questions.get(1).options);
            Path backup = directory.resolve("partial-placement.json");
            store.exportLearning("reader", backup.toString());
            var preview = store.inspectLearning("reader", backup.toString());
            store.restoreLearning("reader", preview.source, preview.digest);
            var restored = store.getStudy("reader").assessment;
            assertNotEquals(current.token(), restored.token(), "Restore invalidates stale screen tokens");
            assertEquals(current.position, restored.position);
            assertEquals(current.phase, restored.phase);
            assertEquals(current.level, restored.level);
            assertEquals(current.pending, restored.pending);
            assertEquals(current.questions.get(2).id, restored.questions.get(2).id);
            assertEquals(current.questions.get(2).options, restored.questions.get(2).options);
        }
    }
}
