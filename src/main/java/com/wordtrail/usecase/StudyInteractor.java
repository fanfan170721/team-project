package com.wordtrail.usecase;

import com.wordtrail.entity.CurriculumWord;
import com.wordtrail.entity.LearningProgress;
import com.wordtrail.entity.QuizAttempt;
import com.wordtrail.entity.StudyState;
import com.wordtrail.entity.StudyState.Question;
import com.wordtrail.entity.StudyState.Round;
import com.wordtrail.entity.VocabularyWord;
import com.wordtrail.usecase.port.ProgressRepository;
import com.wordtrail.usecase.port.StudyRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Durable 20-word mastery loop. Quiz scores and progress are committed with completion. */
public final class StudyInteractor implements StudyInputBoundary {
    private final StudyQuestionBank bank;
    private final StudyRepository repository;
    private final ProgressRepository progress;
    private final SessionContext session;
    private final Clock clock;
    private final StudyOutputBoundary output;

    public StudyInteractor(List<? extends CurriculumWord> catalog, StudyRepository repository, ProgressRepository progress,
                           SessionContext session, Clock clock, Random random, StudyOutputBoundary output) {
        this.bank = new StudyQuestionBank(catalog, random);
        this.repository = repository;
        this.progress = progress;
        this.session = session;
        this.clock = clock;
        this.output = output;
    }

    @Override public List<CurriculumWord> curriculum() { user(); return bank.words; }

    private String user() {
        return session.requireUser().getUsername();
    }

    private StudyState load() {
        return new StudyState(repository.getStudy(user()));
    }

    private void save(StudyState state, String message) {
        save(state, progress.getProgress(user()), message);
    }

    private void save(StudyState state, LearningProgress learning, String message) {
        repository.saveStudy(user(), state, learning);
        output.present(new StudyState(state), message);
    }

    @Override public void show() {
        output.present(load(), "");
    }

    @Override public void start() {
        StudyState state = load();
        if (state.round == null || state.round.phase.equals("COMPLETED")) {
            state.round = createStudyRound(state, false);
            save(state, "Review the 20 words and mark only those you already know.");
        } else {
            output.present(state, "Your saved round is ready to continue.");
        }
    }

    private Round createStudyRound(StudyState state, boolean placementRefresh) {
        state.onboarding = false;
        if (state.firstRoundAt.isEmpty() && state.round == null && state.history.isEmpty()) {
            state.firstRoundAt = Instant.now(clock).toString();
        }
        Round round = new Round();
        round.id = UUID.randomUUID().toString();
        round.level = state.level;
        Map<String, String> edits = progress.getProgress(user()).getDefinitions();
        bank.fillStudyRound(round, state, placementRefresh, edits);
        return round;
    }

    private Round checked(Round round, String token) {
        if (round == null || !round.token().equals(token)) {
            throw new AppException("This screen is out of date. Refresh to continue the saved round.");
        }
        return round;
    }

    @Override public void known(String token, int index, boolean value) {
        StudyState state = load();
        Round round = checked(state.round, token);
        if (!round.phase.equals("OVERVIEW") || index < 0 || index >= 20) {
            throw new AppException("Mark known words in the round overview.");
        }
        if (value) {
            round.known.add(index);
        } else {
            round.known.remove(index);
        }
        save(state, "Known-word selection saved.");
    }

    @Override public void advance(String token) {
        StudyState state = load();
        Round round = checked(state.round, token);
        if (round.phase.equals("OVERVIEW")) {
            round.pending.removeAll(round.known);
            round.phase = "LEARN";
        } else if (round.phase.equals("LEARN") || round.phase.equals("REVIEW")) {
            round.position++;
            if (round.position == round.pending.size()) {
                round.position = 0;
                round.phase = "TEST";
            }
        } else {
            throw new AppException("Choose an answer before continuing.");
        }
        if (round.pending.isEmpty()) {
            finish(state);
        } else {
            save(state, "Learning step saved.");
        }
    }

    @Override public void answer(String token, int choice, boolean assessment) {
        StudyState state = load();
        Round round = checked(assessment ? state.assessment : state.round, token);
        if (!round.phase.equals("TEST") || choice < 0 || choice > 4) {
            throw new AppException("Choose one answer or I don't know.");
        }
        int index = round.pending.get(round.position);
        Question question = round.questions.get(index);
        boolean correct = choice < 4 && question.options.get(choice).equals(question.definition);
        round.answers.add(new int[]{round.pass, index, choice});
        if (correct && round.pass == 1) {
            round.firstCorrect++;
        }
        if (!correct && !assessment) {
            round.wrong.add(index);
            int[] counts = state.mistakes.computeIfAbsent(question.id, key -> new int[3]);
            counts[choice == 4 ? 1 : 0]++;
        }
        if (round.pass > 1 && !assessment) {
            state.mistakes.get(question.id)[2]++;
        }
        round.position++;
        String message = correct ? "Correct." : "Answer: " + question.definition;
        if (assessment) {
            if (round.position == Round.SIZE) {
                round.phase = "COMPLETED";
                round.level = bank.recommendation(round);
                round.completedAt = Instant.now(clock).toString();
                message = "Placement complete. Recommended level: L" + round.level + ".";
            } else {
                // Legacy placements stored all 20 in advance. Keep the answered prefix and replace only unseen items.
                round.questions.subList(round.position, round.questions.size()).clear();
                round.pending.subList(round.position, round.pending.size()).clear();
                bank.addPlacementWord(round, bank.nextLevel(question, choice), progress.getProgress(user()).getDefinitions());
            }
            save(state, message);
        } else if (round.position < round.pending.size()) {
            save(state, message);
        } else if (round.wrong.isEmpty()) {
            finish(state);
        } else {
            round.pending.clear();
            round.pending.addAll(round.wrong);
            round.wrong.clear();
            round.position = 0;
            round.pass++;
            round.phase = "REVIEW";
            save(state, message + " Relearn and retest only the words you missed.");
        }
    }

    private void finish(StudyState state) {
        Round round = state.round;
        LearningProgress learning = progress.getProgress(user());
        if (!round.mode.equals("REPLAY")) {
            for (int index = 0; index < round.questions.size(); index++) {
                Question word = round.questions.get(index);
                if (state.mastered.add(word.id) && !round.known.contains(index)) {
                    round.netNew++;
                }
                String legacyId = "guided-" + word.id;
                boolean hasPrivateCopy = learning.getPersonalWords().stream().anyMatch(w -> w.getId().equals(legacyId));
                String id = hasPrivateCopy ? legacyId : bank.libraryId(word);
                if (!hasPrivateCopy && id.equals(legacyId)) {
                    learning = learning.withPersonalWord(new VocabularyWord(id, word.term, "Level " + word.level,
                            word.definition, "", "WordTrail English curriculum; see bundled content credits"));
                }
                if (!round.known.contains(index)) {
                    learning = learning.withCompletedReview(id, LocalDate.now(clock), Instant.now(clock));
                }
                if (state.mistakes.containsKey(word.id)) {
                    learning = learning.withReviewWord(id, true);
                }
            }
            state.learned += round.netNew;
            state.practiced += 20;
            learning = learning.withAttempt(new QuizAttempt(Instant.now(clock), "Guided study L" + round.level,
                    round.firstCorrect + round.known.size(), 20));
        }
        round.phase = "COMPLETED";
        round.completedAt = Instant.now(clock).toString();
        state.history.add(new Round(round));
        save(state, learning, "Round completed. Net-new words: " + round.netNew + ".");
    }

    @Override public void assess() {
        StudyState state = load();
        if (state.assessment == null || !state.assessment.adopted.isEmpty()) {
            Round placement = new Round();
            placement.id = UUID.randomUUID().toString();
            placement.mode = "ASSESSMENT";
            placement.phase = "TEST";
            bank.addPlacementWord(placement, (bank.levels + 1) / 2, progress.getProgress(user()).getDefinitions());
            state.assessment = placement;
            save(state, "Adaptive placement: 20 questions. Your study round stays saved.");
        } else {
            output.present(state, "Continue your saved assessment or adopt its completed result.");
        }
    }

    @Override public void adopt(String token) {
        StudyState state = load();
        Round assessment = checked(state.assessment, token);
        if (!assessment.phase.equals("COMPLETED")) {
            throw new AppException("Finish the assessment before adopting its result.");
        }
        if (assessment.adopted.isEmpty()) {
            if (state.round != null && !state.round.phase.equals("COMPLETED")) {
                state.round.phase = "SUPERSEDED";
                state.history.add(new Round(state.round));
            }
            state.level = assessment.level;
            state.round = createStudyRound(state, true);
            assessment.adopted = state.round.id;
            save(state, "Level applied. A fresh 20-word round is ready; unfinished work earned no credit.");
        } else {
            output.present(state, "This result was already applied. Your current round is unchanged.");
        }
    }

    @Override public void goal(int target) {
        if (target < 1 || target > 1000000) {
            throw new AppException("Choose a new-word goal from 1 to 1000000.");
        }
        StudyState state = load();
        state.goalTarget = target;
        state.goalBaseline = state.learned;
        save(state, "Goal starts from today's net-new count.");
    }

    @Override public void configure(int level, int target, boolean replaceUnfinished) {
        if (level < 1 || level > bank.levels || target < 1 || target > 1000000) {
            throw new AppException("Select an available level and a goal from 1 to 1000000 new words.");
        }
        StudyState state = load();
        boolean replace = level != state.level && state.round != null && !state.round.phase.equals("COMPLETED");
        if (replace && !replaceUnfinished) {
            throw new AppException("Confirm replacing the unfinished round before changing its level.");
        }
        if (state.onboarding && state.assessment != null) {
            if (state.assessment.phase.equals("COMPLETED")) {
                state.assessment.adopted = "initial-profile";
            } else {
                state.assessment = null;
            }
        }
        state.onboarding = false;
        state.level = level;
        if (state.goalTarget != target) {
            state.goalTarget = target;
            state.goalBaseline = state.learned;
        }
        if (replace) {
            state.round.phase = "SUPERSEDED";
            state.history.add(new Round(state.round));
            state.round = createStudyRound(state, true);
        }
        save(state, "Study preferences saved.");
    }

    @Override public void replay(String id) {
        StudyState state = load();
        if (state.round != null && !state.round.phase.equals("COMPLETED")) {
            throw new AppException("Finish the active round before replaying history.");
        }
        Round previous = state.history.stream().filter(item -> item.id.equals(id)
                && item.phase.equals("COMPLETED")).findFirst()
                .orElseThrow(() -> new AppException("Choose a completed round to replay."));
        Round round = new Round();
        round.id = UUID.randomUUID().toString();
        round.mode = "REPLAY";
        round.level = previous.level;
        round.questions.addAll(previous.questions);
        for (int index = 0; index < round.questions.size(); index++) {
            round.pending.add(index);
        }
        state.round = round;
        save(state, "Replaying saved questions. This does not increase mastery, goals or practice totals.");
    }
}
