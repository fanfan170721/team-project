package com.wordtrail.usecase;

import com.wordtrail.entity.CurriculumWord;
import com.wordtrail.entity.StudyState;
import com.wordtrail.entity.StudyState.Question;
import com.wordtrail.entity.StudyState.Round;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Draws distinct headwords and multiple-choice definitions from the whole offline curriculum. */
final class StudyQuestionBank {
    final List<CurriculumWord> words;
    final int levels;
    private final Random random;
    private final Map<String, String> libraryIds = new java.util.HashMap<>();

    StudyQuestionBank(List<? extends CurriculumWord> catalog, Random random) {
        if (catalog.size() < Round.SIZE) {
            throw new IllegalArgumentException("Guided study requires at least 20 words.");
        }
        words = List.copyOf(catalog);
        words.forEach(word -> libraryIds.put(word.id, word.libraryId));
        levels = words.stream().mapToInt(q -> q.level).max().orElseThrow();
        this.random = random;
    }

    String libraryId(Question question) { return libraryIds.getOrDefault(question.id, question.libraryId); }

    private String definition(CurriculumWord word, Map<String, String> edits) {
        return edits.getOrDefault(word.libraryId, edits.getOrDefault("guided-" + word.id, word.definition));
    }

    void fillStudyRound(Round round, StudyState state, boolean replaced, Map<String, String> edits) {
        DefinitionChoices choices = choices(edits);
        for (CurriculumWord word : studyWords(state, replaced)) {
            addQuestion(round, word, edits, choices);
        }
    }

    private List<CurriculumWord> studyWords(StudyState state, boolean replaced) {
        List<CurriculumWord> available = shuffledWords();
        Comparator<CurriculumWord> distance = Comparator.comparingInt(q -> Math.abs(q.level - state.level));
        Comparator<CurriculumWord> mastered = Comparator.comparingInt(q -> state.mastered.contains(q.id) ? 1 : 0);
        available.sort(replaced ? distance.thenComparing(mastered) : mastered.thenComparing(distance));
        return available.subList(0, Round.SIZE);
    }

    void addPlacementWord(Round round, int target, Map<String, String> edits) {
        Set<String> asked = new HashSet<>();
        round.questions.forEach(q -> asked.add(q.id));
        List<CurriculumWord> candidates = shuffledWords();
        candidates.removeIf(q -> asked.contains(q.id));
        CurriculumWord word = Collections.min(candidates, Comparator.comparingInt(q -> Math.abs(q.level - target)));
        round.level = word.level;
        DefinitionChoices choices = choices(edits);
        round.questions.forEach(previous -> choices.remember(previous.options));
        addQuestion(round, word, edits, choices);
    }

    private DefinitionChoices choices(Map<String, String> edits) {
        List<String> definitions = new ArrayList<>(words.size());
        for (CurriculumWord candidate : words) {
            definitions.add(definition(candidate, edits));
        }
        return new DefinitionChoices(definitions, random);
    }

    private void addQuestion(Round round, CurriculumWord word, Map<String, String> edits, DefinitionChoices choices) {
        String correct = definition(word, edits);
        List<String> options = choices.draw(correct, List.of());
        if (options.size() < 4) {
            throw new AppException("The word bank needs at least four distinct definitions.");
        }
        round.pending.add(round.questions.size());
        round.questions.add(new Question(word.id, word.term, correct, word.level, options, word.source));
    }

    private List<CurriculumWord> shuffledWords() {
        List<CurriculumWord> result = new ArrayList<>(words);
        Collections.shuffle(result, random);
        return result;
    }

    int nextLevel(Question question, int choice) {
        boolean correct = choice < 4 && question.definition.equals(question.options.get(choice));
        return Math.max(1, Math.min(levels, question.level + (correct ? 1 : -1)));
    }

    int recommendation(Round placement) {
        // The last five post-answer estimates smooth one lucky guess or slip near a level boundary.
        int sum = 0;
        int start = placement.answers.size() - 5;
        for (int i = start; i < placement.answers.size(); i++) {
            int[] answer = placement.answers.get(i);
            sum += nextLevel(placement.questions.get(answer[1]), answer[2]);
        }
        return Math.round(sum / 5.0f);
    }
}
