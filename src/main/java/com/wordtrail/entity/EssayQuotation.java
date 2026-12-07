package com.wordtrail.entity;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Matches exact evidence from a draft without cutting English words or contractions in two. */
public final class EssayQuotation {
    private static final String WORD = "[\\p{L}\\p{M}\\p{N}_]";
    private static final Pattern STARTS_WITH_WORD = Pattern.compile("^" + WORD);
    private static final Pattern ENDS_WITH_WORD = Pattern.compile(WORD + "\\z");
    private static final String LEFT_EDGE = "(?<!" + WORD + ")(?<!" + WORD + "['’])";
    private static final String RIGHT_EDGE = "(?!" + WORD + ")(?!['’]" + WORD + ")";

    private EssayQuotation() { }

    public static Matcher matches(String draft, String quote) {
        String left = STARTS_WITH_WORD.matcher(quote).find() ? LEFT_EDGE : "";
        String right = ENDS_WITH_WORD.matcher(quote).find() ? RIGHT_EDGE : "";
        return Pattern.compile(left + Pattern.quote(quote) + right).matcher(draft);
    }
}
