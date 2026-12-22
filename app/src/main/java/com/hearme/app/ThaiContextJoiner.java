package com.hearme.app;

/** Conservative text alignment for an optional overlapping acoustic decode.
 * Never guess missing words: retain the independent result when anchors disagree. */
final class ThaiContextJoiner {
    private static String compact(String text) {
        return text.replaceAll("\\s+", "");
    }
    static String choose(String previous, String current, String contextual) {
        if (previous == null || current == null || contextual == null) return current;
        String p = compact(previous), c = compact(current), x = compact(contextual);
        if (p.length() < 5 || c.length() < 6 || x.length() < 10) return current;
        int max = Math.min(24, Math.min(p.length(), x.length() - 5));
        int match = 0;
        for (int n = max; n >= 5; n--) {
            if (x.startsWith(p.substring(p.length() - n))) { match = n; break; }
        }
        if (match == 0) return current;
        int end = 0, count = 0;
        while (end < contextual.length() && count < match) {
            if (!Character.isWhitespace(contextual.charAt(end))) count++;
            end++;
        }
        if (count != match) return current;
        String candidate = contextual.substring(end).trim();
        String k = compact(candidate);
        int anchor = Math.min(8, c.length() - 1);
        if (k.length() < anchor || !k.endsWith(c.substring(c.length() - anchor))) return current;
        if (Math.abs(k.length() - c.length()) > Math.max(3, c.length() / 4)) return current;
        if (candidate.isEmpty()) return current;
        int type = Character.getType(candidate.codePointAt(0));
        if (type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK) return current;
        return k.equals(c) ? current : candidate;
    }
    private ThaiContextJoiner() {}
}
