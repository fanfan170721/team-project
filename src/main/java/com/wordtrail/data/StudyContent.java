package com.wordtrail.data;

import com.wordtrail.entity.CurriculumWord;
import com.wordtrail.entity.VocabularyWord;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;

/** One immutable curriculum shared by guided study and the topic-based learning tools. */
public final class StudyContent {
    private static final StudyContent BANK = new StudyContent();
    private final List<CurriculumWord> words;
    private final Map<String, VocabularyWord> library;

    private StudyContent() {
        try {
            JSONObject extension = read("/english-study-topics.json");
            JSONObject groups = extension.getJSONObject("topics");
            JSONObject themedSenses = extension.getJSONObject("topicSenses");
            Map<String, String> topics = new HashMap<>();
            for (String name : groups.keySet()) {
                for (Object id : groups.getJSONArray(name)) {
                    if (topics.put((String) id, name) != null) { throw new IOException("Duplicate category for " + id); }
                }
            }
            Map<String, String> seedIds = new HashMap<>();
            for (Object item : read("/seed.json").getJSONArray("words")) {
                JSONObject seed = (JSONObject) item;
                seedIds.put(seed.getString("term").toLowerCase(Locale.ROOT), seed.getString("id"));
            }
            Map<String, VocabularyWord> entries = new LinkedHashMap<>();
            List<CurriculumWord> catalog = new ArrayList<>();
            Set<String> terms = new HashSet<>();
            for (JSONObject part : List.of(read("/english-study-content.json"), read("/english-study-wordnet.json"), extension)) {
                if (part.getInt("version") != 1) { throw new IOException("Unsupported curriculum version."); }
                for (Object item : part.getJSONArray("words")) {
                    JSONObject row = (JSONObject) item;
                    String id = row.getString("id");
                    String term = row.getString("term");
                    String key = term.toLowerCase(Locale.ROOT);
                    CurriculumWord word = new CurriculumWord(id, term, row.getString("definition"), row.getInt("level"),
                            row.getString("source"), seedIds.getOrDefault(key, "guided-" + id));
                    String topic = topics.remove(word.id);
                    if (topic == null || !terms.add(key) || word.source.isBlank()) {
                        throw new IOException("Duplicate, uncategorised or unattributed word: " + word.id);
                    }
                    catalog.add(word);
                    // Seed cards retain their original IDs, topics, examples, and custom questions.
                    if (!seedIds.containsKey(key)) {
                        JSONObject sense = themedSenses.optJSONObject(word.id);
                        String meaning = sense == null ? word.definition : sense.getString("definition");
                        String source = sense == null ? word.source : sense.getString("source");
                        entries.put(word.libraryId, new VocabularyWord(word.libraryId, word.term, topic, meaning, "", source));
                    }
                }
            }
            if (!topics.isEmpty()) { throw new IOException("Unrecognised curriculum IDs in the topic index."); }
            words = List.copyOf(catalog);
            library = java.util.Collections.unmodifiableMap(entries);
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot read the bundled English curriculum.", failure);
        }
    }

    public static List<CurriculumWord> load() { return BANK.words; }
    static Map<String, VocabularyWord> library() { return BANK.library; }

    private static JSONObject read(String resource) throws IOException {
        try (InputStream input = StudyContent.class.getResourceAsStream(resource)) {
            if (input == null) { throw new IOException("Missing curriculum resource " + resource); }
            return new JSONObject(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}
