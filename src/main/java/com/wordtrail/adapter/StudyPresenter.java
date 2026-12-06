package com.wordtrail.adapter;

import com.wordtrail.entity.StudyState;
import com.wordtrail.entity.StudyState.Question;
import com.wordtrail.entity.StudyState.Round;
import com.wordtrail.usecase.StudyOutputBoundary;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class StudyPresenter implements StudyOutputBoundary {
    private StudyViewModel result;

    @Override public void present(StudyState state, String feedback) {
        StudyViewModel view = new StudyViewModel();
        view.summary = "Level L" + state.level + "  |  Mastered: " + state.mastered.size()
                + "  |  Net-new learned: " + state.learned + "  |  Practice words: " + state.practiced
                + "\nNew-word goal: " + (state.learned - state.goalBaseline) + " / " + state.goalTarget;
        view.goal = state.goalTarget;
        view.level = state.level;
        view.mastered = state.mastered.size();
        view.goalProgress = state.learned - state.goalBaseline;
        view.onboarding = state.onboarding;
        view.badges = new ArrayList<>();
        for (com.wordtrail.entity.StudyAchievement badge : com.wordtrail.entity.StudyAchievement.from(state)) {
            String date = badge.earnedAt.isEmpty() ? "" : badge.earnedAt.substring(0, Math.min(10, badge.earnedAt.length()));
            view.badges.add(new Object[]{badge.title, badge.earned() ? "Earned" : "Locked",
                    badge.progress + " / " + badge.target, date});
            if (badge.earned()) { view.earnedBadges++; }
        }
        view.feedback = feedback;
        view.round = render(state.round);
        view.assessment = render(state.assessment);
        view.history = new ArrayList<>();
        Map<String, Question> words = new LinkedHashMap<>();
        for (Round round : state.history) {
            round.questions.forEach(q -> words.put(q.id, q));
            view.history.add(new StudyViewModel.HistoryRow(round.id,
                    new Object[]{round.completedAt, round.mode, round.phase, "L" + round.level,
                            round.firstCorrect, round.netNew}, round.phase.equals("COMPLETED")));
        }
        if (state.round != null) { state.round.questions.forEach(q -> words.put(q.id, q)); }
        StringBuilder mistakes = new StringBuilder();
        state.mistakes.forEach((id, counts) -> {
            Question word = words.get(id);
            mistakes.append(word == null ? id : word.term + " — " + word.definition)
                    .append("\nIncorrect: ").append(counts[0]).append(" | Unknown: ").append(counts[1])
                    .append(" | Retests: ").append(counts[2]).append("\n\n");
        });
        view.mistakes = mistakes.length() == 0 ? "No mistakes recorded yet." : mistakes.toString();
        result = view;
    }

    private StudyViewModel.RoundView render(Round round) {
        if (round == null) { return null; }
        StudyViewModel.RoundView view = new StudyViewModel.RoundView();
        view.level = round.level;
        view.token = round.token();
        view.phase = round.phase;
        view.mode = round.mode;
        view.adopted = !round.adopted.isEmpty();
        String mode = round.mode.equals("ASSESSMENT") ? "Placement"
                : round.mode.equals("REPLAY") ? "History replay" : "Guided round";
        view.title = Map.of("OVERVIEW", "Round overview", "LEARN", "Learn the words", "TEST", "Choose the meaning",
                "REVIEW", "Relearn missed words", "COMPLETED", "Round complete", "SUPERSEDED", "Round replaced").get(round.phase);
        if ("ASSESSMENT".equals(round.mode)) { view.title = round.phase.equals("COMPLETED") ? "Placement result" : "Check my level"; }
        view.total = "ASSESSMENT".equals(round.mode) ? Round.SIZE : round.pending.size();
        view.position = Math.min(round.position + 1, view.total);
        if ("OVERVIEW".equals(round.phase)) {
            view.heading = mode + " · Mark any words you already know.";
        } else if ("COMPLETED".equals(round.phase)) {
            view.heading = mode + " · Level " + round.level;
        } else if ("ASSESSMENT".equals(round.mode)) {
            int testedLevel = round.questions.get(round.pending.get(round.position)).level;
            view.heading = "Adaptive placement · Question " + view.position + " / " + view.total + " · Level " + testedLevel;
        } else {
            view.heading = mode + " · Pass " + round.pass + " · " + view.position + " / " + view.total;
        }
        view.result = round.mode.equals("ASSESSMENT") ? "Score: " + round.firstCorrect
                + " / 20. Recommended starting level: L" + round.level
                + ".\nUse this level to choose your next practice words."
                : "Round complete. New words learned: " + round.netNew
                + ".\nAll 20 words are mastered; earlier mistakes remain in your notebook.";
        view.options = Collections.emptyList();
        view.word = "";
        view.definition = "";
        if (round.position < round.pending.size()) {
            Question word = round.questions.get(round.pending.get(round.position));
            view.word = word.term;
            view.definition = word.definition;
            view.options = word.options;
        }
        view.overview = new ArrayList<>();
        for (int i = 0; i < round.questions.size(); i++) {
            Question q = round.questions.get(i);
            view.overview.add(new Object[]{q.term, q.definition, "L" + q.level, round.known.contains(i)});
        }
        return view;
    }

    public StudyViewModel result() { return result; }
}
