package com.hearme.app;

/** Immutable presentation-only speech row. Shared sequence orders first display
 * of speech and submission of typed messages, not microphone sample times. */
final class ConversationRow {
    private static final java.util.concurrent.atomic.AtomicLong LAST =
            new java.util.concurrent.atomic.AtomicLong();
    final long id;
    final String text;
    final boolean paragraphStart;
    // Optional original input to the translator, kept only with in-memory live rows.
    final String translationSource;
    ConversationRow(long id, String text) { this(id, text, true); }
    ConversationRow(long id, String text, boolean paragraphStart) {
        this(id, text, paragraphStart, null);
    }
    ConversationRow(long id, String text, boolean paragraphStart, String translationSource) {
        this.id = id;
        this.text = text;
        this.paragraphStart = paragraphStart;
        this.translationSource = translationSource;
    }
    static long nextId() {
        return LAST.updateAndGet(previous -> Math.max(previous + 1L,
                android.os.SystemClock.elapsedRealtimeNanos()));
    }
    static void observe(long id) { LAST.accumulateAndGet(id, Math::max); }
}
