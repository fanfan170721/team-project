package com.wordtrail.usecase;

import com.wordtrail.entity.CurriculumWord;
import com.wordtrail.entity.QuizAttempt;
import com.wordtrail.entity.QuizQuestion;
import com.wordtrail.entity.VocabularyWord;
import com.wordtrail.entity.LearningProgress;
import com.wordtrail.usecase.port.ContentRepository;
import com.wordtrail.usecase.port.ProgressRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;
import java.util.function.Supplier;
import java.util.Map;
import java.util.Locale;
import java.util.stream.Collectors;

/** US-04: randomized multiple-choice quizzes with a single durable completion record. */
public final class QuizInteractor implements QuizUseCase {
    private final ContentRepository content;
    private final ProgressRepository progress;
    private final SessionContext session;
    private final Clock clock;
    private final Random random;
    private final List<CurriculumWord> curriculum;
    private List<QuizQuestion> questions = Collections.emptyList();
    private Map<String, VocabularyWord> sessionWords = Collections.emptyMap();
    private long sessionVersion = -1;
    private int position;
    private int score;
    private int selected = -1;
    private String topic;

    public QuizInteractor(ContentRepository content, ProgressRepository progress, SessionContext session,
                          Clock clock, Random random) {
        this(content, progress, session, clock, random, List.of());
    }

    public QuizInteractor(ContentRepository content, ProgressRepository progress, SessionContext session,
                          Clock clock, Random random, List<CurriculumWord> curriculum) {
        this.curriculum = List.copyOf(curriculum);
        this.content = content;
        this.progress = progress;
        this.session = session;
        this.clock = clock;
        this.random = random;
    }

    @Override
    public Question start(String selectedTopic, int maximumQuestions) {
        LearningProgress data = progress.getProgress(session.requireUser().getUsername());
        if (maximumQuestions < 1 || maximumQuestions > MAX_QUESTIONS) {
            throw new AppException("Choose 1-" + MAX_QUESTIONS + " questions.");
        }
        List<VocabularyWord> visible = ContentQueries.visibleWords(content, data);
        List<VocabularyWord> topicWords = ContentQueries.filter(visible, selectedTopic, "");
        Map<String, VocabularyWord> byId = topicWords.stream()
                .collect(Collectors.toMap(VocabularyWord::getId, word -> word));
        Map<String, List<String>> meanings = new HashMap<>();
        for (VocabularyWord word : visible) {
            meanings.computeIfAbsent(word.getTerm().toLowerCase(Locale.ROOT), key -> new ArrayList<>())
                    .add(word.getDefinition());
        }
        for (CurriculumWord word : curriculum) {
            meanings.computeIfAbsent(word.term.toLowerCase(Locale.ROOT), key -> new ArrayList<>())
                    .add(data.getDefinitions().getOrDefault("guided-" + word.id, word.definition));
        }
        List<String> pool = meanings.values().stream().flatMap(List::stream).collect(Collectors.toList());
        DefinitionChoices choices = new DefinitionChoices(pool, random);
        Set<String> covered = new HashSet<>();
        List<Supplier<QuizQuestion>> candidates = new ArrayList<>();
        for (QuizQuestion saved : content.getQuestions()) {
            VocabularyWord word = byId.get(saved.getWordId());
            if (word != null && !data.getDefinitions().containsKey(word.getId())) {
                covered.add(word.getId());
                candidates.add(() -> storedQuestion(saved, word, meanings, choices));
            }
        }
        for (VocabularyWord word : topicWords) {
            if (!covered.contains(word.getId())) {
                candidates.add(() -> definitionQuestion("personal-" + word.getId(), word, meanings, choices));
            }
        }
        Collections.shuffle(candidates, random);
        List<QuizQuestion> randomized = new ArrayList<>();
        for (Supplier<QuizQuestion> candidate : candidates) {
            QuizQuestion question = candidate.get();
            if (question != null) { randomized.add(question); }
            if (randomized.size() == maximumQuestions) { break; }
        }
        if (randomized.isEmpty()) {
            throw new AppException(
                    "No questions are available. Add vocabulary with at least four different definitions.");
        }
        questions = randomized;
        sessionWords = byId;
        position = 0;
        score = 0;
        selected = -1;
        topic = selectedTopic == null || selectedTopic.isBlank() ? "All topics" : selectedTopic;
        sessionVersion = session.getVersion();
        return current();
    }

    private QuizQuestion storedQuestion(QuizQuestion saved, VocabularyWord word, Map<String, List<String>> meanings,
                                        DefinitionChoices choices) {
        // The bundled starter pairs have stable IDs in previously saved profiles.
        if (word.getId().startsWith("seed-")
                && saved.getId().equals("question-" + word.getId().substring("seed-".length()))) {
            QuizQuestion generated = definitionQuestion(saved.getId(), word, meanings, choices);
            if (generated != null) { return generated; }
        }
        String answer = saved.getOptions().get(saved.getCorrectIndex());
        List<String> options = new ArrayList<>(saved.getOptions());
        Collections.shuffle(options, random);
        choices.remember(options);
        return new QuizQuestion(saved.getId(), saved.getWordId(), saved.getPrompt(), options, options.indexOf(answer));
    }

    private QuizQuestion definitionQuestion(String id, VocabularyWord word, Map<String, List<String>> meanings,
                                            DefinitionChoices choices) {
        String answer = word.getDefinition();
        List<String> options = choices.draw(answer, meanings.get(word.getTerm().toLowerCase(Locale.ROOT)));
        if (options.size() < 4) { return null; }
        return new QuizQuestion(id, word.getId(), "What does \"" + word.getTerm() + "\" mean?",
                options, options.indexOf(answer));
    }

    @Override
    public Question answer(int optionIndex) {
        requireQuiz();
        if (selected != -1) {
            throw new AppException("This question has already been answered.");
        }
        if (optionIndex < 0 || optionIndex >= 4) {
            throw new AppException("Select one answer first.");
        }
        int nextScore = score + (optionIndex == questions.get(position).getCorrectIndex() ? 1 : 0);
        if (position == questions.size() - 1) {
            String username = session.requireUser().getUsername();
            progress.saveProgress(username, progress.getProgress(username)
                    .withAttempt(new QuizAttempt(Instant.now(clock), topic, nextScore, questions.size())));
        }
        // Only advance in-memory state after a successful final save, allowing safe retries.
        score = nextScore;
        selected = optionIndex;
        return current();
    }

    @Override
    public Question next() {
        requireQuiz();
        if (selected == -1) {
            throw new AppException("Submit an answer before continuing.");
        }
        if (position == questions.size() - 1) {
            throw new AppException("Quiz complete. Start a new quiz.");
        }
        position++;
        selected = -1;
        return current();
    }

    private void requireQuiz() {
        session.requireUser();
        if (questions.isEmpty() || sessionVersion != session.getVersion()) {
            throw new AppException("Start a new quiz.");
        }
    }

    private Question current() {
        requireQuiz();
        QuizQuestion question = questions.get(position);
        boolean answered = selected != -1;
        return new Question(question.getWordId(), sessionWords.get(question.getWordId()).getTerm(), question.getPrompt(), question.getOptions(), position + 1,
                questions.size(), answered, answered && position == questions.size() - 1,
                selected, answered ? question.getCorrectIndex() : -1, score);
    }
}
