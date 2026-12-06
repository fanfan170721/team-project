package com.wordtrail.entity;

/** A catalog entry. Answer options belong to a question actually asked of a learner. */
public class CurriculumWord {
    public final String id;
    public final String term;
    public final String definition;
    public final int level;
    public final String source;

    public CurriculumWord(String id, String term, String definition, int level, String source) {
        if (id.isBlank() || term.isBlank() || definition.isBlank() || level < 1 || level > 15) {
            throw new IllegalArgumentException("Invalid curriculum word.");
        }
        this.id = id;
        this.term = term;
        this.definition = definition;
        this.level = level;
        this.source = source;
    }
}
