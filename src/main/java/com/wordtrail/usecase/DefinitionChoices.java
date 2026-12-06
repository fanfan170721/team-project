package com.wordtrail.usecase;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/** Samples different definitions without reusing earlier choices until the available pool is exhausted. */
final class DefinitionChoices {
    private static final Pattern PART_OF_SPEECH = Pattern.compile("^(?:n|v|a|adj|adv)\\.\\s+", Pattern.CASE_INSENSITIVE);
    private final List<String> definitions;
    private final Random random;
    private final Set<String> shown = new HashSet<>();

    DefinitionChoices(List<String> definitions, Random random) {
        this.definitions = definitions;
        this.random = random;
    }

    void remember(Collection<String> choices) {
        choices.forEach(choice -> shown.add(key(choice)));
    }

    List<String> draw(String answer, Collection<String> otherMeaningsOfWord) {
        List<String> pool = new ArrayList<>(definitions);
        Collections.shuffle(pool, random);
        List<String> options = new ArrayList<>();
        options.add(answer);
        Set<String> excluded = new HashSet<>();
        excluded.add(key(answer));
        otherMeaningsOfWord.forEach(meaning -> excluded.add(key(meaning)));
        collect(pool, shown, excluded, options);
        if (options.size() < 4) {
            collect(pool, Collections.emptySet(), excluded, options);
        }
        if (options.size() == 4) {
            Collections.shuffle(options, random);
            remember(options);
        }
        return options;
    }

    private static void collect(List<String> pool, Set<String> earlier, Set<String> excluded, List<String> options) {
        for (String text : pool) {
            String key = key(text);
            if (!earlier.contains(key) && excluded.add(key)) {
                options.add(text);
                if (options.size() == 4) { return; }
            }
        }
    }

    private static String key(String definition) {
        return PART_OF_SPEECH.matcher(definition.strip()).replaceFirst("").toLowerCase(Locale.ROOT);
    }
}
