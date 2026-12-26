package com.hearme.app;

/** Bounded acoustic lookahead; all positions are aligned to 20 ms frames. */
final class EnglishSpeechBoundary {
    static final int EXTRA_MS = 800;
    // Return zero to wait for more sound, or the cut index. No audio is discarded.
    static int cut(float[] audio, int length, int nominal, int rate, double quietRms) {
        int frame = rate / 50;
        if (length < nominal) return 0;
        int earliest = Math.max(frame, length - rate * 6 / 10);
        int run = 0;
        for (int end = length; end - frame >= earliest; end -= frame) {
            double sum = 0;
            for (int i = end - frame; i < end; i++) sum += (double) audio[i] * audio[i];
            if (Math.sqrt(sum / frame) < quietRms) {
                if (++run >= 5) return end + 2 * frame; // middle of >=100 ms pause
            } else run = 0;
        }
        return length >= nominal + rate * EXTRA_MS / 1000 ? length : 0;
    }
    private EnglishSpeechBoundary() {}
}
