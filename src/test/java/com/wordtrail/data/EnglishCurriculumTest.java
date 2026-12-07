package com.wordtrail.data;
import com.wordtrail.entity.CurriculumWord;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class EnglishCurriculumTest {
    @Test void bankIsEnglishDiverseAndKeepsEveryLegacyIdentifierAndMeaning() throws Exception {
        List<CurriculumWord> bank=StudyContent.load();
        assertEquals(7500,bank.size());
        assertEquals(bank.size(),bank.stream().map(q->q.term.toLowerCase()).distinct().count());
        for(int level=1;level<=15;level++) {
            int chosen=level;
            assertEquals(chosen < 13 ? 400 : 900,bank.stream().filter(q->q.level==chosen).count(),"Level "+level);
        }
        for(CurriculumWord word:bank) {
            assertFalse(word.definition.matches(".*[\\u3400-\\u9fff].*"));
            assertTrue(word.definition.length()>5);
            assertFalse(word.source.isBlank());
        }
        try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(
                getClass().getResourceAsStream("/study-content.csv"),java.nio.charset.StandardCharsets.UTF_8))) {
            reader.readLine(); String row; int checked=0;
            while((row=reader.readLine())!=null) {
                String[] fields=row.split(",",-1);
                CurriculumWord word=bank.stream().filter(q->q.id.equals("reference-"+fields[0])).findFirst().orElseThrow();
                assertEquals(fields[1],word.term); assertEquals(fields[2],word.definition); checked++;
            }
            assertEquals(60,checked);
        }
    }
    @Test void preservesEveryOriginalEntryAndExposesTraceableWordNetSenses() throws Exception {
        List<CurriculumWord> bank = StudyContent.load();
        try (java.io.InputStream input = getClass().getResourceAsStream("/english-study-content.json")) {
            assertNotNull(input);
            org.json.JSONArray original = new org.json.JSONObject(new String(input.readAllBytes(),
                    java.nio.charset.StandardCharsets.UTF_8)).getJSONArray("words");
            assertEquals(1128, original.length());
            for (int i = 0; i < original.length(); i++) {
                org.json.JSONObject row = original.getJSONObject(i);
                CurriculumWord item = bank.get(i);
                assertEquals(row.getString("id"), item.id);
                assertEquals(row.getString("term"), item.term);
                assertEquals(row.getString("definition"), item.definition);
                assertEquals(row.getInt("level"), item.level);
                assertEquals(row.getString("source"), item.source);
            }
        }
        List<CurriculumWord> additions = bank.subList(1128, bank.size());
        assertEquals(6372, additions.size());
        for (CurriculumWord item : additions) {
            assertEquals("wordnet30-" + item.term, item.id);
            assertTrue(item.source.matches("Princeton WordNet 3[.]0 \\((noun|verb|adjective|adverb) [0-9]{8}\\)"), item.id);
        }
        CurriculumWord commute = additions.stream().filter(q -> q.term.equals("commute")).findFirst().orElseThrow();
        assertEquals("Princeton WordNet 3.0 (verb 02061846)", commute.source);
        assertTrue(commute.definition.contains("place of work and home"));
    }

    @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory;
    @Test void placementStartsAtEightGetsHarderAndImmediatelyAppliesTheResult() throws Exception {
        try(com.wordtrail.app.Application app=new com.wordtrail.app.Application(directory)) {
            app.controller().setup("allen","password123".toCharArray());
            app.controller().study().goal(42); app.controller().study().start();
            com.wordtrail.adapter.StudyViewModel view=app.controller().study().assess();
            for(int i=0;i<20;i++) {
                view=app.controller().study().answer(view.assessment.token,
                        view.assessment.options.indexOf(view.assessment.definition),true);
            }
            assertTrue(view.assessment.result.contains("L15"));
            app.controller().study().adopt(view.assessment.token);
            assertEquals(42,app.controller().study().show().goal);
        }
        try(JsonFileStore store=new JsonFileStore(directory)) {
            var questions = store.getStudy("allen").assessment.questions;
            for (int i = 0; i < 20; i++) { assertEquals(Math.min(15, 8 + i), questions.get(i).level); }
            assertEquals(20, questions.stream().map(q -> q.id).distinct().count());
            assertTrue(store.getStudy("allen").round.questions.stream().allMatch(q->q.level==15));
            assertEquals(0,store.getStudy("allen").learned);
        }
    }
    @Test void equalRawScoresCanRecommendDifferentLevelsDependingOnTheDifficultyAnswered() throws Exception {
        int[] expected = {7, 9};
        for (int sequence = 0; sequence < 2; sequence++) {
            try (com.wordtrail.app.Application app = new com.wordtrail.app.Application(directory.resolve("path" + sequence))) {
                app.controller().setup("reader", "password123".toCharArray());
                var study = app.controller().study();
                var round = study.assess().assessment;
                int target = 8;
                for (int i = 0; i < 20; i++) {
                    assertEquals(20, round.total);
                    assertEquals(target, round.level);
                    boolean correct = (i < 10) == (sequence == 0);
                    int correctIndex = round.options.indexOf(round.definition);
                    int choice = correct ? correctIndex : ((i % 2 == 0) ? 4 : (correctIndex + 1) % 4);
                    target = Math.max(1, Math.min(15, target + (correct ? 1 : -1)));
                    round = study.answer(round.token, choice, true).assessment;
                }
                assertTrue(round.result.contains("10 / 20"));
                assertEquals(expected[sequence], round.level);
            }
        }
    }
}
