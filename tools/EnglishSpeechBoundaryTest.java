package com.hearme.app;
import java.util.Arrays;
public final class EnglishSpeechBoundaryTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError("English boundary"); }
    public static void main(String[] args) {
        int rate = 16000, frame = 320, nominal = 54400, cap = nominal + 12800;
        float[] audio = new float[cap];
        Arrays.fill(audio, 0.1f);
        check(EnglishSpeechBoundary.cut(audio, nominal - frame, nominal, rate, .003) == 0);
        check(EnglishSpeechBoundary.cut(audio, nominal, nominal, rate, .003) == 0);
        check(EnglishSpeechBoundary.cut(audio, cap, nominal, rate, .003) == cap);
        // A short dip is not a reliable speech boundary.
        Arrays.fill(audio, nominal - 3 * frame, nominal, 0f);
        check(EnglishSpeechBoundary.cut(audio, nominal, nominal, rate, .003) == 0);
        // A real pause following the nominal limit should be preferred.
        Arrays.fill(audio, nominal, nominal + 6 * frame, 0f);
        int end = EnglishSpeechBoundary.cut(audio, nominal + 6 * frame, nominal, rate, .003);
        check(end >= nominal && end <= nominal + 6 * frame && end % frame == 0);
        // A recent pause before the limit avoids extending the chunk.
        Arrays.fill(audio, 0.1f);
        Arrays.fill(audio, nominal - 12 * frame, nominal - 6 * frame, 0f);
        end = EnglishSpeechBoundary.cut(audio, nominal, nominal, rate, .003);
        check(end >= nominal - 12 * frame && end <= nominal - 6 * frame);
        check(EnglishSpeechBoundary.canRecover(48000,48000,rate,1000,4000,8000));
        check(!EnglishSpeechBoundary.canRecover(48000,48000,rate,1000,4000,4200-2000));
        check(!EnglishSpeechBoundary.canRecover(64000,64000,rate,1000,5000,8000));
        check(!EnglishSpeechBoundary.canRecover(48000,48000,rate,1000,5000,8000));
        check(!EnglishSpeechBoundary.canRecover(48000,48000,rate,1000,4000,12000));
        check(!EnglishSpeechBoundary.canRecover(48000,48000,rate,1000,4000,10501));
        System.out.println("EnglishSpeechBoundary checks passed");
    }
}
