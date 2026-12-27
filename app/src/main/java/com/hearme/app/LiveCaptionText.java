package com.hearme.app;

import java.util.regex.Pattern;

/** Remove only explicit Whisper end-of-caption markers, not spoken words,
 * speaker changes, laughter, or arbitrary bracketed text. */
final class LiveCaptionText {
    private static final Pattern END = Pattern.compile(
            "[\\[（(]\\s*(?:끝|끝나는 중|종료|end|the end|終了|終わり|结束|結束)\\s*[\\]）)]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static String clean(String text) {
        if (text == null) return "";
        return END.matcher(text).replaceAll(" ").replaceAll("[ \\t]{2,}", " ").trim();
    }
    static boolean canJoin(String a, String b, long gapMs) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
        if (gapMs < -350 || gapMs > 300 || a.length() + b.length() > 160) return false;
        // Avoid combining independent sentences or explicit speaker changes.
        return !a.matches("(?s).*[.!?。！？؟۔।॥…]$") && !b.matches("^\\s*[-–—].*");
    }
    // Do not fuse separate English turns just because Whisper omitted punctuation.
    // Only combine a plausible continuation with very little acoustic gap.
    static boolean canJoinForTranslation(String a, String b, String language, long gapMs) {
        if (!canJoin(a, b, gapMs)) return false;
        if (!"en".equals(language)) return true;
        String next = b.trim();
        if (next.isEmpty() || gapMs > 120) return false;
        if (Character.isUpperCase(next.codePointAt(0))) return false;
        return !next.toLowerCase(java.util.Locale.ROOT).matches(
                "^(what|where|when|why|who|whom|whose|which|how|do|does|did|is|are|was|were|can|could|will|would|should|have|has|had|still|want|of course|yes|no)\\b.*");
    }
    // Conservative fragment detection: do not delay punctuated sentences.
    static boolean incompleteEnglish(String text) {
        if (text == null) return false;
        String s = stripTrailingEllipsis(text).toLowerCase(java.util.Locale.ROOT);
        if (s.isEmpty() || s.matches("(?s).*[.!?…]$")) return false;
        // An unfinished list also benefits from the next acoustic segment.
        if (s.endsWith(",") && s.codePoints().anyMatch(Character::isLetter)) return true;
        if (s.matches("(?s).*\\b(?:and|or|but|because|although|if|while)$")) return true;
        if (s.matches("(?s).*(?:^|[.!?]\\s+)but\\s+(?:today|tomorrow|now|this morning|this afternoon)$")) return true;
        if (s.matches("(?s).*[.!?]\\s+i\\s*[-–—]+$")) return true;
        // A few strongly transitive verbs at a clause boundary need an object.
        // Require an explicit subject so an unrelated noun such as "put" is
        // not sufficient to delay a caption.
        if (s.matches("(?s).*(?:\\b(?:i|you|we|they|he|she|it)\\s+(?:(?:also|now|just|still)\\s+)?(?:put|puts|need|needs|want|wants))$")) return true;
        // Perfect/progressive auxiliary tails often need their complement.
        // A complete unpunctuated question such as "where have you been" does not.
        if (s.matches("(?s).*(?:\\bbeen|\\bbeing)$"))
            return !s.matches("^(what|where|when|why|who|how|have|has|had)\\b.*");
        if (s.matches("(?s).*\\b(?:very|quite|rather)$")) return true;
        return s.matches("(?s)(?:.*\\b)?(?:a|an|the|my|your|his|her|our|their|to|of|for|with|was|were|is|are|am|can|could|will|would|should|have|has|had|do|does|did)\\s*$");
    }
    // An isolated article does not denote a number. Preserve the source
    // rather than present a numeric hallucination as its translation.
    static boolean invalidArticleTranslation(String source, String translated) {
        if (source == null || translated == null) return false;
        return stripTrailingEllipsis(source).matches("(?i)^(a|an|the)$")
                && translated.trim().matches("[\\p{Nd}]+");
    }
    private static String stripTrailingEllipsis(String text) {
        return text.trim().replaceFirst("(?:\\.{3,}|…+)\\s*$", "").trim();
    }
    static String completeEnglish(String a, String b) {
        String left = stripTrailingEllipsis(a);
        String right = b.trim();
        // A cut-off "I--" followed by a fresh "I ..." retains one subject.
        // Do not remove it when the following audio does not confirm it.
        if (left.matches("(?is).*[.!?]\\s+i\\s*[-–—]+$")
                && right.matches("(?i)^i\\s+.+")) {
            left = left.replaceFirst("(?i)\\s+i\\s*[-–—]+$", "");
            return left + " " + right;
        }
        // At a verified continuation boundary only, smooth an immediately
        // duplicated connector. Never remove repeated content words.
        java.util.regex.Matcher tail = Pattern.compile("(?i)\\b(to|of|for|with|in|on|at|from|the|a|an)$").matcher(left);
        if (tail.find()) {
            java.util.regex.Matcher head = Pattern.compile("(?i)^" + tail.group(1) + "\\s+").matcher(right);
            if (head.find() && Character.isLowerCase(right.codePointAt(0))) right = right.substring(head.end());
        }
        return left + " " + right;
    }
    static boolean canCompleteEnglish(String a, String b, long gapMs) {
        if (!incompleteEnglish(a) || b == null || b.trim().isEmpty()) return false;
        // Capture queue timestamps are approximate; tolerate a short
        // pre-roll/quiet-tail discrepancy only for lower-case continuations.
        long maxGap = Character.isLowerCase(b.trim().codePointAt(0)) ? 950L : 650L;
        if (gapMs < -600 || gapMs > maxGap || a.length() + b.length() > 160) return false;
        String s = b.trim().toLowerCase(java.util.Locale.ROOT);
        String previous = stripTrailingEllipsis(a).toLowerCase(java.util.Locale.ROOT);
        String next = stripTrailingEllipsis(b).toLowerCase(java.util.Locale.ROOT);
        if (next.equals(previous) || next.startsWith(previous + " ")) return false;
        if (s.startsWith("-") || s.startsWith("–") || s.startsWith("—") || s.startsWith("[") || s.startsWith("(")) return false;
        // A narrow exception for a confirmed unfinished clause.
        if (previous.matches("(?s).*[.!?]\\s+i\\s*[-–—]+$")
                && s.matches("^i\\s+.+")) return true;
        if (previous.matches("(?s).*(?:^|[.!?]\\s+)but\\s+(?:today|tomorrow|now|this morning|this afternoon)$")
                && s.matches("^(?:i|we|they|he|she|it|you)\\s+.+")) return true;
        // Do not join a restarted sentence or a new question.
        return !s.matches("^(what|where|when|why|who|whom|whose|which|how|do|does|did|is|are|was|were|can|could|will|would|should|have|has|had|yes|no|hello|hi|i|we|they|he|she|it|you)\\b.*");
    }
    // An editorial-looking bracketed fragment is a reason to verify,
    // not proof that the words are invented. Preserve confirmed speech.
    static boolean needsKoreanRecheck(String text) {
        if (text == null) return false;
        String s = text.trim();
        if (!s.startsWith("[")) return false;
        int close = s.indexOf(']');
        return close < 0 || s.substring(close + 1).trim().isEmpty();
    }
    private static String hangul(String value) {
        return value.replaceAll("[^가-힣]", "");
    }
    static boolean preferKoreanAlternative(String original, String alternative) {
        if (!needsKoreanRecheck(original) || alternative == null
                || alternative.trim().isEmpty() || needsKoreanRecheck(alternative)) return false;
        String a = hangul(original), b = hangul(alternative);
        if (b.length() < 4 || b.length() > Math.max(12, a.length() * 2)) return false;
        // Require a shared acoustic-text anchor; never substitute an unrelated guess.
        for (int i = 0; i + 3 <= a.length(); i++) {
            if (b.contains(a.substring(i, i + 3))) return true;
        }
        return false;
    }
    // Manual Whisper Small has no Irish or Esperanto language tokens.
    // Both remain available as translation targets.
    static boolean supportsInternalSource(String code) {
        return code != null && !code.isEmpty() && !"ga".equals(code) && !"eo".equals(code);
    }

    // Generalize the Korean verification gate to other manual languages.
    // A bracketed fragment or repeated phrase is evidence for a second
    // acoustic pass, never evidence to delete a real spoken phrase.
    static boolean needsRecheck(String text) {
        if (text == null) return false;
        String s = text.trim();
        if (needsKoreanRecheck(s)) return true;
        if (s.startsWith("【") && (!s.contains("】") || s.endsWith("】"))) return true;
        return repeatScore(s) > 0;
    }

    private static int[] letters(String value) {
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
                .toLowerCase(java.util.Locale.ROOT).codePoints()
                .filter(cp -> Character.isLetterOrDigit(cp)
                        || Character.getType(cp) == Character.NON_SPACING_MARK)
                .limit(512).toArray();
    }

    // Only flag three or more consecutive copies of a substantial phrase.
    // Ordinary short repetitions like "yes yes" are not candidates.
    private static int repeatScore(String text) {
        int[] a = letters(text);
        for (int width = 5; width <= Math.min(36, a.length / 3); width++) {
            for (int i = 0; i + 3 * width <= a.length; i++) {
                boolean same = true;
                for (int j = 0; j < 2 * width; j++) {
                    if (a[i + j] != a[i + width + j]) { same = false; break; }
                }
                if (same) return width;
            }
        }
        return 0;
    }

    // English decoder loops: four or more consecutive copies of a multiword
    // phrase. Preserve ordinary emphasis ("very very") and genuine repeated
    // speech unless a second acoustic reading supports a different result.
    private static String englishWords(String text) {
        return text == null ? "" : text.toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[^a-z0-9'’]+", " ").replace('’', '\'').trim();
    }

    private static String englishLoopAnchor(String text) {
        String normalized = englishWords(text);
        if (normalized.isEmpty()) return "";
        String[] words = normalized.split(" ");
        for (int start = 0; start < words.length; start++) {
            for (int width = 2; width <= 6 && start + 4 * width <= words.length; width++) {
                int end = start + width;
                while (end + width <= words.length) {
                    boolean same = true;
                    for (int j = 0; j < width; j++) {
                        if (!words[start + j].equals(words[end + j])) { same = false; break; }
                    }
                    if (!same) break;
                    end += width;
                }
                if (end - start < 4 * width) continue;
                StringBuilder anchor = new StringBuilder();
                for (int i = 0; i < words.length; i++) {
                    if (i >= start + width && i < end) continue;
                    if (anchor.length() > 0) anchor.append(' ');
                    anchor.append(words[i]);
                }
                return anchor.toString();
            }
        }
        return "";
    }

    static boolean strongEnglishLoop(String text) {
        return !englishLoopAnchor(text).isEmpty();
    }

    static boolean preferEnglishLoopAlternative(String original, String alternative) {
        String anchor = englishLoopAnchor(original);
        String candidate = englishWords(alternative);
        if (anchor.isEmpty() || candidate.isEmpty() || needsRecheck(alternative)) return false;
        // Do not accept an isolated matching phrase that loses the rest of the
        // sentence. The alternate acoustic pass must retain the full anchor.
        return candidate.equals(anchor) || (candidate.startsWith(anchor + " ")
                && candidate.length() <= anchor.length() + 48
                && candidate.length() < englishWords(original).length());
    }

    static boolean preferAlternative(String original, String alternative) {
        if (!needsRecheck(original) || alternative == null || alternative.trim().isEmpty()
                || needsRecheck(alternative)) return false;
        int[] a = letters(original), b = letters(alternative);
        if (b.length < 4 || b.length > Math.max(12, a.length * 2)
                || b.length < Math.max(4, a.length / (repeatScore(original) > 0 ? 4 : 2))) return false;
        // Require overlapping text (not a translation or unrelated guess).
        int anchor = Math.min(8, Math.max(4, b.length / 2));
        for (int i = 0; i + anchor <= a.length; i++) {
            for (int j = 0; j + anchor <= b.length; j++) {
                int k = 0;
                while (k < anchor && a[i+k] == b[j+k]) k++;
                if (k == anchor) return true;
            }
        }
        return false;
    }

    static String joinSource(String a, String b, String language) {
        // Chinese and Japanese normally do not insert a space between
        // adjacent ideographs/kana; preserve spaces in mixed Latin text.
        if (("zh".equals(language) || "ja".equals(language)) && !a.isEmpty() && !b.isEmpty()) {
            int x = a.codePointBefore(a.length()), y = b.codePointAt(0);
            if (eastAsian(x) && eastAsian(y)) return a + b;
        }
        return a + " " + b;
    }
    private static boolean eastAsian(int cp) {
        Character.UnicodeScript s = Character.UnicodeScript.of(cp);
        return s == Character.UnicodeScript.HAN || s == Character.UnicodeScript.HIRAGANA
                || s == Character.UnicodeScript.KATAKANA;
    }

    private LiveCaptionText() {}
}
