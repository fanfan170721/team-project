package com.wordtrail.data;
import com.wordtrail.entity.CurriculumWord;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Offline English curriculum with stable legacy identifiers and explicit source metadata. */
public final class StudyContent {
    private StudyContent() { }
    public static List<CurriculumWord> load() {
        try {
            JSONArray rows = readWords("/english-study-content.json");
            for (Object word : readWords("/english-study-wordnet.json")) { rows.put(word); }
            List<CurriculumWord> result = new ArrayList<>();
            Set<String> ids = new HashSet<>();
            Set<String> terms = new HashSet<>();
            for (Object item : rows) {
                JSONObject row = (JSONObject) item;
                String source = row.getString("source");
                if (!ids.add(row.getString("id")) || !terms.add(row.getString("term").toLowerCase(java.util.Locale.ROOT))
                        || source.isBlank()) {
                    throw new IllegalArgumentException("Duplicate or unattributed curriculum word.");
                }
                result.add(new CurriculumWord(row.getString("id"), row.getString("term"), row.getString("definition"),
                        row.getInt("level"), source));
            }
            return List.copyOf(result);
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot read the bundled English curriculum.", failure);
        }
    }

    private static JSONArray readWords(String resource) throws IOException {
        try (InputStream input = StudyContent.class.getResourceAsStream(resource)) {
            if (input == null) { throw new IOException("Missing curriculum resource " + resource); }
            JSONObject document = new JSONObject(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            if (document.getInt("version") != 1) { throw new IllegalArgumentException("Unsupported curriculum."); }
            return document.getJSONArray("words");
        }
    }
}
