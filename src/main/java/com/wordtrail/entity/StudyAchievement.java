package com.wordtrail.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/** Earned badges are derived from durable guided rounds, including profiles saved by older builds. */
public final class StudyAchievement {
    private static final int[] WORD_TARGETS = {100, 200, 500, 1000, 2000, 3000};
    public final String title;
    public final int progress;
    public final int target;
    public final String earnedAt;

    private StudyAchievement(String title, int progress, int target, String earnedAt) {
        this.title = title;
        this.progress = Math.min(progress, target);
        this.target = target;
        this.earnedAt = earnedAt;
    }

    public boolean earned() { return progress == target; }

    public static List<StudyAchievement> from(StudyState state) {
        List<StudyState.Round> completed = state.history.stream()
                .filter(round -> "STUDY".equals(round.mode) && "COMPLETED".equals(round.phase))
                .collect(Collectors.toList());
        boolean started = state.round != null || !state.history.isEmpty() || !state.firstRoundAt.isEmpty();
        List<StudyAchievement> badges = new ArrayList<>();
        badges.add(new StudyAchievement("First round", started ? 1 : 0, 1, state.firstRoundAt));
        for (int threshold : WORD_TARGETS) {
            int roundNumber = threshold / 20;
            String when = completed.size() < roundNumber ? "" : completed.get(roundNumber - 1).completedAt;
            badges.add(new StudyAchievement("Practice " + threshold + " words", state.practiced, threshold, when));
        }
        return List.copyOf(badges);
    }
}
