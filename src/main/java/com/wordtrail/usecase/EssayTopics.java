package com.wordtrail.usecase;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/** Builds a short opinion-writing task from a question and a way to develop the answer. */
final class EssayTopics {
    private static final List<String> QUESTIONS = List.of(
            "Should a library stay open later or use the money to buy more books?",
            "Is it better to learn a new skill alone or with a friend?",
            "Should a school turn an empty classroom into a quiet study room or a music room?",
            "Is a handwritten letter worth sending when a text message is faster?",
            "Would a weekly car-free afternoon be good for a busy shopping street?",
            "Should a language class spend more time on conversation or on reading?",
            "Should a town turn an unused parking lot into a community garden or a basketball court?",
            "When choosing a flatmate, is a similar daily routine more important than shared interests?",
            "Should students help choose the books they read in class?",
            "Is it better to repair a broken item yourself or take it to a professional?",
            "Would a school day with longer breaks help students learn?",
            "Should a museum offer one free day each week or charge a smaller fee every day?",
            "Should a student club spend its budget on one big event or several smaller ones?",
            "Is a part-time job a good way for students to learn to manage their time?",
            "Should a city put more benches or more bicycle racks near its train station?",
            "Is it easier to build a new habit with a fixed schedule or a flexible one?");
    private static final List<String> DIRECTIONS = List.of(
            "State your view and use one concrete example to support it.",
            "Explain your choice and respond to one reason someone might disagree.",
            "Use a real or imagined situation to show who would benefit and why.");

    private EssayTopics() { }

    static String next(String previous) {
        List<String> candidates = new ArrayList<>(QUESTIONS);
        candidates.removeIf(previous::startsWith);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        String question = candidates.get(random.nextInt(candidates.size()));
        return question + " " + DIRECTIONS.get(random.nextInt(DIRECTIONS.size()));
    }
}
