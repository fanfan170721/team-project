package com.wordtrail.data;

import com.wordtrail.entity.LearningProgress;
import com.wordtrail.usecase.BackupInspection;
import com.wordtrail.entity.StudyState;
import com.wordtrail.usecase.port.StudyRepository;
import com.wordtrail.entity.QuizAttempt;
import com.wordtrail.entity.QuizQuestion;
import com.wordtrail.entity.Role;
import com.wordtrail.entity.User;
import com.wordtrail.entity.VocabularyWord;
import com.wordtrail.usecase.AppException;
import com.wordtrail.usecase.port.AccountRepository;
import com.wordtrail.usecase.port.ContentRepository;
import com.wordtrail.usecase.port.ProgressRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One local unit of work for accounts, content and progress. Each mutation writes a
 * complete snapshot before publishing it in memory. A process lock prevents lost
 * updates from two app instances sharing the same directory.
 */
public final class JsonFileStore implements AccountRepository, ContentRepository,
        ProgressRepository, StudyRepository, com.wordtrail.usecase.port.BackupRepository, AutoCloseable {
    private final Path file;
    private FileChannel lockChannel;
    private FileLock lock;
    private JSONObject root;
    private boolean closed;

    public JsonFileStore(Path directory) {
        file = directory.toAbsolutePath().normalize().resolve("wordtrail.json");
        try {
            Files.createDirectories(file.getParent());
            lockChannel = FileChannel.open(file.resolveSibling("wordtrail.lock"),
                    StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            lock = lockChannel.tryLock();
            if (lock == null) { throw new AppException("This data folder is already open in another WordTrail window."); }
            if (Files.exists(file)) {
                try {
                    root = new JSONObject(Files.readString(file, StandardCharsets.UTF_8));
                    validate(root);
                }
                catch (RuntimeException ex) {
                    throw new AppException("The data file is invalid or from an unsupported version. "
                            + "It has been preserved: " + file, ex);
                }
            }
            else {
                try (InputStream stream = JsonFileStore.class.getResourceAsStream("/seed.json")) {
                    if (stream == null) { throw new IOException("Missing seed.json resource."); }
                    root = new JSONObject(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
                }
                validate(root);
                write(root);
            }
        }
        catch (IOException | RuntimeException ex) {
            closeAfterFailure();
            if (ex instanceof AppException) { throw (AppException) ex; }
            if (ex instanceof OverlappingFileLockException) {
                throw new AppException("This data folder is already open in another WordTrail window.", ex);
            }
            throw new AppException("Cannot open the data folder: " + file.getParent(), ex);
        }
    }

    @Override
    public synchronized Optional<User> findUser(String username) {
        ensureOpen();
        for (Object item : root.getJSONArray("users")) {
            User user = readUser((JSONObject) item);
            if (user.getUsername().equals(username)) { return Optional.of(user); }
        }
        return Optional.empty();
    }

    @Override
    public synchronized boolean hasAccounts() { ensureOpen(); return !root.getJSONArray("users").isEmpty(); }

    @Override
    public synchronized void createUser(User user) {
        if (findUser(user.getUsername()).isPresent()) { throw new AppException("That username is already taken."); }
        update(next -> {
            next.getJSONArray("users").put(new JSONObject().put("username", user.getUsername())
                    .put("passwordHash", user.getPasswordHash()).put("role", user.getRole().name()));
            StudyState initial = new StudyState();
            initial.onboarding = true;
            if (!next.has("guidedStudy")) { next.put("guidedStudy", new JSONObject()); }
            next.getJSONObject("guidedStudy").put(user.getUsername(), StudyJson.write(initial));
        });
    }

    @Override
    public synchronized List<VocabularyWord> getWords() {
        ensureOpen();
        Map<String, VocabularyWord> words = new LinkedHashMap<>(StudyContent.library());
        for (Object item : root.getJSONArray("words")) {
            VocabularyWord word = readWord((JSONObject) item);
            words.put(word.getId(), word);
        }
        return new ArrayList<>(words.values());
    }

    @Override
    public synchronized List<QuizQuestion> getQuestions() {
        ensureOpen();
        List<QuizQuestion> questions = new ArrayList<>();
        for (Object item : root.getJSONArray("questions")) { questions.add(readQuestion((JSONObject) item)); }
        return questions;
    }

    @Override
    public synchronized void addWord(VocabularyWord word) {
        if (getWords().stream().anyMatch(existing -> existing.getId().equals(word.getId())
                || (existing.getTerm().equalsIgnoreCase(word.getTerm())
                && existing.getTopic().equalsIgnoreCase(word.getTopic())))) {
            throw new AppException("That word already exists in this topic.");
        }
        update(next -> next.getJSONArray("words").put(new JSONObject().put("id", word.getId())
                .put("term", word.getTerm()).put("topic", word.getTopic())
                .put("definition", word.getDefinition()).put("example", word.getExample())
                .put("source", word.getSource())));
    }

    @Override
    public synchronized void addQuestion(QuizQuestion question) {
        if (getWords().stream().noneMatch(word -> word.getId().equals(question.getWordId()))) {
            throw new AppException("Choose a word that still exists.");
        }
        if (getQuestions().stream().anyMatch(existing -> existing.getId().equals(question.getId()))) {
            throw new AppException("That question already exists.");
        }
        update(next -> next.getJSONArray("questions").put(new JSONObject()
                .put("id", question.getId()).put("wordId", question.getWordId())
                .put("prompt", question.getPrompt()).put("options", question.getOptions())
                .put("correctIndex", question.getCorrectIndex())));
    }

    @Override
    public synchronized LearningProgress getProgress(String username) {
        ensureOpen();
        JSONObject json = root.getJSONObject("progress").optJSONObject(username);
        return json == null ? LearningProgress.empty() : readProgress(json);
    }

    @Override
    public synchronized void saveProgress(String username, LearningProgress progress) {
        if (findUser(username).isEmpty()) { throw new AppException("The account no longer exists."); }
        update(next -> next.getJSONObject("progress").put(username, writeProgress(progress)));
    }

    private void update(Consumer<JSONObject> mutation) {
        ensureOpen();
        JSONObject next = new JSONObject(root.toString());
        mutation.accept(next);
        try { write(next); }
        catch (IOException ex) { throw new AppException("Could not save changes. Check disk space and folder permissions.", ex); }
        root = next;
    }

    @Override
    public synchronized StudyState getStudy(String username) {
        ensureOpen();
        JSONObject study = root.optJSONObject("guidedStudy");
        return StudyJson.read(study == null ? null : study.optJSONObject(username));
    }

    @Override
    public synchronized void saveStudy(String username, StudyState state, LearningProgress progress) {
        if (findUser(username).isEmpty()) { throw new AppException("The account no longer exists."); }
        JSONObject snapshot = StudyJson.write(state);
        StudyJson.read(snapshot);
        update(next -> {
            if (!next.has("guidedStudy")) { next.put("guidedStudy", new JSONObject()); }
            next.getJSONObject("guidedStudy").put(username, snapshot);
            next.getJSONObject("progress").put(username, writeProgress(progress));
        });
    }

    private void write(JSONObject snapshot) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), "wordtrail-", ".tmp");
        try {
            byte[] bytes = snapshot.toString(2).getBytes(StandardCharsets.UTF_8);
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) { channel.write(buffer); }
                channel.force(true);
            }
            try { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        finally { Files.deleteIfExists(temporary); }
    }

    private static User readUser(JSONObject json) {
        return new User(json.getString("username"), json.getString("passwordHash"), Role.valueOf(json.getString("role")));
    }

    private static VocabularyWord readWord(JSONObject json) {
        return new VocabularyWord(json.getString("id"), json.getString("term"), json.getString("topic"),
                json.getString("definition"), json.getString("example"), json.getString("source"));
    }

    private static JSONObject writeWord(VocabularyWord word) {
        return new JSONObject().put("id", word.getId()).put("term", word.getTerm()).put("topic", word.getTopic())
                .put("definition", word.getDefinition()).put("example", word.getExample()).put("source", word.getSource());
    }

    private static QuizQuestion readQuestion(JSONObject json) {
        List<String> options = new ArrayList<>();
        JSONArray array = json.getJSONArray("options");
        for (int i = 0; i < array.length(); i++) { options.add(array.getString(i)); }
        return new QuizQuestion(json.getString("id"), json.getString("wordId"), json.getString("prompt"),
                options, json.getInt("correctIndex"));
    }

    private static LearningProgress readProgress(JSONObject json) {
        Set<String> review = new LinkedHashSet<>();
        JSONArray reviewArray = json.getJSONArray("reviewWordIds");
        for (int i = 0; i < reviewArray.length(); i++) { review.add(reviewArray.getString(i)); }
        Map<LocalDate, Set<String>> days = new LinkedHashMap<>();
        JSONObject dayJson = json.getJSONObject("studyDays");
        for (String date : dayJson.keySet()) {
            Set<String> ids = new LinkedHashSet<>();
            JSONArray array = dayJson.getJSONArray(date);
            for (int i = 0; i < array.length(); i++) { ids.add(array.getString(i)); }
            days.put(LocalDate.parse(date), ids);
        }
        List<QuizAttempt> attempts = new ArrayList<>();
        for (Object item : json.getJSONArray("attempts")) {
            JSONObject attempt = (JSONObject) item;
            attempts.add(new QuizAttempt(Instant.parse(attempt.getString("completedAt")), attempt.getString("topic"),
                    attempt.getInt("correct"), attempt.getInt("total")));
        }
        List<VocabularyWord> personalWords = new ArrayList<>();
        JSONArray wordArray = json.has("personalWords") ? json.getJSONArray("personalWords") : new JSONArray();
        for (Object item : wordArray) { personalWords.add(readWord((JSONObject) item)); }
        Map<String, String> definitions = new LinkedHashMap<>();
        JSONObject definitionJson = json.has("definitions") ? json.getJSONObject("definitions") : new JSONObject();
        for (String id : definitionJson.keySet()) { definitions.put(id, definitionJson.getString(id)); }
        Map<String, Integer> counts = new LinkedHashMap<>();
        JSONObject countJson = json.has("reviewCounts") ? json.getJSONObject("reviewCounts") : new JSONObject();
        for (String id : countJson.keySet()) {
            int count = countJson.getInt(id);
            if (count < 0) { throw new IllegalArgumentException("Negative review count."); }
            counts.put(id, count);
        }
        Map<String, Instant> times = new LinkedHashMap<>();
        JSONObject timeJson = json.has("lastReviewed") ? json.getJSONObject("lastReviewed") : new JSONObject();
        for (String id : timeJson.keySet()) { times.put(id, Instant.parse(timeJson.getString(id))); }
        return new LearningProgress(review, days, attempts, personalWords, definitions, counts, times);
    }

    private static JSONObject writeProgress(LearningProgress progress) {
        JSONObject days = new JSONObject();
        progress.getStudyDays().forEach((date, ids) -> days.put(date.toString(), new JSONArray(ids)));
        JSONArray attempts = new JSONArray();
        for (QuizAttempt attempt : progress.getAttempts()) {
            attempts.put(new JSONObject().put("completedAt", attempt.getCompletedAt().toString())
                    .put("topic", attempt.getTopic()).put("correct", attempt.getCorrect()).put("total", attempt.getTotal()));
        }
        JSONArray personalWords = new JSONArray();
        progress.getPersonalWords().forEach(word -> personalWords.put(writeWord(word)));
        JSONObject times = new JSONObject();
        progress.getLastReviewed().forEach((id, time) -> times.put(id, time.toString()));
        return new JSONObject().put("reviewWordIds", new JSONArray(progress.getReviewWordIds()))
                .put("studyDays", days).put("attempts", attempts).put("personalWords", personalWords)
                .put("definitions", new JSONObject(progress.getDefinitions()))
                .put("reviewCounts", new JSONObject(progress.getReviewCounts())).put("lastReviewed", times);
    }

    private static void validate(JSONObject json) { validate(json, true); }

    private static void validate(JSONObject json, boolean includeCurriculum) {
        if (json.getInt("schemaVersion") != 1) { throw new IllegalArgumentException("Unsupported schema."); }
        Set<String> users = new HashSet<>();
        for (Object item : json.getJSONArray("users")) {
            User user = readUser((JSONObject) item);
            if (user.getUsername().isBlank() || user.getPasswordHash().isBlank()
                    || !users.add(user.getUsername())) { throw new IllegalArgumentException("Invalid account."); }
        }
        Set<String> words = new HashSet<>();
        for (Object item : json.getJSONArray("words")) {
            VocabularyWord word = readWord((JSONObject) item);
            if (word.getId().isBlank() || word.getTerm().isBlank() || word.getTopic().isBlank()
                    || word.getDefinition().isBlank() || !words.add(word.getId())) {
                throw new IllegalArgumentException("Invalid word.");
            }
        }
        Set<String> shared = new HashSet<>(words);
        if (includeCurriculum) { shared.addAll(StudyContent.library().keySet()); }
        Set<String> questions = new HashSet<>();
        for (Object item : json.getJSONArray("questions")) {
            QuizQuestion question = readQuestion((JSONObject) item);
            if (!shared.contains(question.getWordId()) || !questions.add(question.getId())) {
                throw new IllegalArgumentException("Invalid question reference.");
            }
        }
        JSONObject progress = json.getJSONObject("progress");
        JSONObject study = json.optJSONObject("guidedStudy");
        if (study != null) {
            for (String username : study.keySet()) {
                if (!users.contains(username)) { throw new IllegalArgumentException("Invalid study account."); }
                StudyJson.read(study.getJSONObject(username));
            }
        }
        for (String username : progress.keySet()) {
            LearningProgress data = readProgress(progress.getJSONObject(username));
            Set<String> visible = new HashSet<>(words);
            for (VocabularyWord word : data.getPersonalWords()) {
                if (word.getId().isBlank() || word.getTerm().isBlank() || word.getTopic().isBlank()
                        || word.getDefinition().isBlank() || !visible.add(word.getId())) {
                    throw new IllegalArgumentException("Invalid personal word.");
                }
            }
            visible.addAll(shared);
            if (!users.contains(username) || !visible.containsAll(data.getReviewWordIds())
                    || !visible.containsAll(data.getStudiedWordIds()) || !visible.containsAll(data.getDefinitions().keySet())
                    || !visible.containsAll(data.getReviewCounts().keySet()) || !visible.containsAll(data.getLastReviewed().keySet())
                    || data.getDefinitions().values().stream().anyMatch(String::isBlank)) {
                throw new IllegalArgumentException("Invalid progress reference.");
            }
        }
    }


    private JSONObject learningPayload(String username) {
        if (findUser(username).isEmpty()) { throw new AppException("The account no longer exists."); }
        LearningProgress learning = getProgress(username);
        Set<String> referenced = new HashSet<>(learning.getReviewWordIds());
        referenced.addAll(learning.getStudiedWordIds());
        referenced.addAll(learning.getDefinitions().keySet());
        referenced.addAll(learning.getReviewCounts().keySet());
        referenced.addAll(learning.getLastReviewed().keySet());
        // Old guided rounds already saved private copies. Their original IDs travel with the account.
        learning.getPersonalWords().forEach(word -> referenced.remove(word.getId()));
        JSONArray shared = new JSONArray();
        for (VocabularyWord word : getWords()) {
            if (referenced.contains(word.getId())) { shared.put(writeWord(word)); }
        }
        return new JSONObject().put("owner", username).put("progress", writeProgress(learning))
                .put("study", StudyJson.write(getStudy(username))).put("referencedWords", shared);
    }

    @Override public synchronized void exportLearning(String username, String destination) {
        JSONObject payload = learningPayload(username);
        try { LearningBackupFiles.writeNew(Path.of(destination), LearningBackupFiles.envelope(payload)); }
        catch (IOException | java.nio.file.InvalidPathException failure) {
            throw new AppException("Could not export backup: " + failure.getMessage(), failure);
        }
    }

    private byte[] readBackup(String source) {
        try { return LearningBackupFiles.read(Path.of(source)); }
        catch (IOException | java.nio.file.InvalidPathException failure) {
            throw new AppException("Could not read backup: " + failure.getMessage(), failure);
        }
    }

    /** Check a portable account snapshot in isolation before reconciling shared vocabulary IDs. */
    private JSONObject restoredRoot(String username, JSONObject payload) {
        if (findUser(username).isEmpty()) { throw new AppException("The account no longer exists."); }
        try {
            if (!payload.keySet().equals(Set.of("owner", "progress", "study", "referencedWords"))
                    || payload.getString("owner").isBlank()) {
                throw new IllegalArgumentException("Invalid backup fields.");
            }
            JSONObject imported = new JSONObject(payload.getJSONObject("progress").toString());
            JSONObject study = payload.getJSONObject("study");
            JSONObject isolated = new JSONObject().put("schemaVersion", 1)
                    .put("users", new JSONArray().put(new JSONObject().put("username", username)
                            .put("passwordHash", "validation-only").put("role", "LEARNER")))
                    .put("words", payload.getJSONArray("referencedWords")).put("questions", new JSONArray())
                    .put("progress", new JSONObject().put(username, imported))
                    .put("guidedStudy", new JSONObject().put(username, study));
            validate(isolated, false);
            // Reuse an identical shared entry; otherwise import its old definition as a private word.
            Map<String, JSONObject> current = new LinkedHashMap<>();
            for (Object item : root.getJSONArray("words")) {
                JSONObject word = (JSONObject) item;
                current.put(word.getString("id"), word);
            }
            JSONArray personal = imported.optJSONArray("personalWords");
            if (personal == null) { personal = new JSONArray(); imported.put("personalWords", personal); }
            Map<String, String> remap = new LinkedHashMap<>();
            Set<String> storedIds = new HashSet<>(current.keySet());
            for (Object item : payload.getJSONArray("referencedWords")) {
                String id = ((JSONObject) item).getString("id");
                VocabularyWord bundled = StudyContent.library().get(id);
                if (bundled != null) { current.putIfAbsent(id, writeWord(bundled)); }
            }
            Set<String> used = new HashSet<>(current.keySet());
            used.addAll(StudyContent.library().keySet());
            for (Object item : personal) { used.add(((JSONObject) item).getString("id")); }
            for (Object item : personal) {
                JSONObject word = (JSONObject) item;
                String id = word.getString("id");
                if (storedIds.contains(id)) {
                    String replacement = "restored-" + java.util.UUID.randomUUID();
                    remap.put(id, replacement); word.put("id", replacement); used.add(replacement);
                }
            }
            for (Object item : payload.getJSONArray("referencedWords")) {
                JSONObject word = new JSONObject(item.toString());
                String id = word.getString("id");
                if (current.containsKey(id) && LearningBackupFiles.canonical(current.get(id))
                        .equals(LearningBackupFiles.canonical(word))) { continue; }
                String replacement = used.contains(id) ? "restored-" + java.util.UUID.randomUUID() : id;
                remap.put(id, replacement); used.add(replacement);
                word.put("id", replacement); personal.put(word);
            }
            remapArray(imported.getJSONArray("reviewWordIds"), remap);
            JSONObject days = imported.getJSONObject("studyDays");
            for (String date : days.keySet()) { remapArray(days.getJSONArray(date), remap); }
            for (String key : List.of("definitions", "reviewCounts", "lastReviewed")) {
                JSONObject old = imported.optJSONObject(key);
                if (old == null) { continue; }
                JSONObject mapped = new JSONObject();
                for (String id : old.keySet()) { mapped.put(remap.getOrDefault(id, id), old.get(id)); }
                imported.put(key, mapped);
            }
            JSONObject next = new JSONObject(root.toString());
            next.getJSONObject("progress").put(username, imported);
            if (!next.has("guidedStudy")) { next.put("guidedStudy", new JSONObject()); }
            // Fresh active tokens invalidate callbacks originating before the restore.
            JSONObject restoredStudy = new JSONObject(study.toString());
            for (String key : List.of("round", "assessment")) {
                if (restoredStudy.has(key)) {
                    restoredStudy.getJSONObject(key).put("id", java.util.UUID.randomUUID().toString());
                }
            }
            next.getJSONObject("guidedStudy").put(username, restoredStudy);
            validate(next);
            return next;
        } catch (RuntimeException | StackOverflowError invalid) {
            throw new AppException("The backup contains invalid learning data. Nothing was changed.", invalid);
        }
    }

    private static void remapArray(JSONArray values, Map<String, String> remap) {
        for (int index = 0; index < values.length(); index++) {
            String id = values.getString(index);
            values.put(index, remap.getOrDefault(id, id));
        }
    }

    @Override public synchronized BackupInspection inspectLearning(String username, String source) {
        byte[] bytes = readBackup(source);
        JSONObject payload = LearningBackupFiles.payload(bytes);
        restoredRoot(username, payload);
        return new BackupInspection(source, LearningBackupFiles.digest(bytes), payload.getString("owner"), username);
    }

    @Override public synchronized String restoreLearning(String username, String source, String expectedDigest) {
        byte[] bytes = readBackup(source);
        if (!LearningBackupFiles.digest(bytes).equals(expectedDigest)) {
            throw new AppException("The backup changed after validation. Validate it again before restoring.");
        }
        JSONObject next = restoredRoot(username, LearningBackupFiles.payload(bytes));
        Path recovery = file.getParent().resolve("backups").resolve("before-restore-"
                + java.util.UUID.randomUUID() + ".json");
        try {
            Files.createDirectories(recovery.getParent());
            LearningBackupFiles.writeNew(recovery, LearningBackupFiles.envelope(learningPayload(username)));
            write(next);
        } catch (IOException failure) {
            throw new AppException("Restore was not completed. Current data remains unchanged. "
                    + "Check disk space and folder permissions.", failure);
        }
        root = next;
        return recovery.toString();
    }

    private void ensureOpen() {
        if (closed) { throw new IllegalStateException("The data store is closed."); }
    }

    private void closeAfterFailure() {
        try { close(); }
        catch (IOException ignored) { /* Preserve the original failure. */ }
    }

    @Override
    public synchronized void close() throws IOException {
        closed = true;
        try { if (lock != null && lock.isValid()) { lock.release(); } }
        finally { if (lockChannel != null) { lockChannel.close(); } }
    }
}
