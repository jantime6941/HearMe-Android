package com.hearme.app;

/** Experimental conservative spectral noise reduction for already denoised
 * mixed speech/music only. Not vocal separation. All samples stay on device.
 * Returns the original array if there is insufficient evidence of noise. */
final class MixedAudioEnhancer {
    private static final int N = 512, HOP = 256, BINS = N / 2 + 1;
    private static final double[] WINDOW = new double[N];
    static {
        for (int i = 0; i < N; i++)
            WINDOW[i] = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * i / N);
    }

    static float[] reduce(float[] input, float[] speech) {
        if (input == null || speech == null || input.length < 16000
                || speech.length != (input.length + N - 1) / N) return input;
        for (float v : input) if (!Float.isFinite(v)) return input;
        for (float v : speech) if (!Float.isFinite(v) || v < 0f || v > 1f) return input;
        double[] noise = new double[BINS], re = new double[N], im = new double[N];
        int frames = 0;
        for (int i = 0; i < speech.length; i++) {
            // Do not learn the noise spectrum from speech edges or padded tails.
            if ((i + 1) * N > input.length || speech[i] > 0.15f) continue;
            if ((i > 0 && speech[i - 1] > 0.25f)
                    || (i + 1 < speech.length && speech[i + 1] > 0.25f)) continue;
            load(input, i * N, re, im);
            fft(re, im, false);
            for (int k = 0; k < BINS; k++) noise[k] += re[k]*re[k] + im[k]*im[k];
            frames++;
        }
        if (frames < 3) return input;
        double energy = 0;
        for (int k = 0; k < BINS; k++) {
            noise[k] /= frames;
            energy += noise[k];
        }
        if (energy < 1e-6 || !Double.isFinite(energy)) return input;

        double[] sum = new double[input.length], weight = new double[input.length];
        double[] gain = new double[BINS];
        for (int start = -HOP; start < input.length; start += HOP) {
            load(input, start, re, im);
            fft(re, im, false);
            int center = Math.max(0, Math.min(speech.length - 1, (start + HOP) / N));
            float nearby = speech[center];
            if (center > 0) nearby = Math.max(nearby, speech[center - 1]);
            if (center + 1 < speech.length) nearby = Math.max(nearby, speech[center + 1]);
            // At least 80% amplitude in plausible speech; no hard muting.
            double floor = nearby >= 0.25f ? 0.80 : 0.55;
            for (int k = 0; k < BINS; k++) {
                double power = re[k]*re[k] + im[k]*im[k];
                double ratio = Math.max(0.0, 1.0 - 0.75 * noise[k] / (power + 1e-12));
                gain[k] = Math.max(floor, Math.sqrt(ratio));
            }
            for (int k = 0; k < N; k++) {
                int b = Math.min(k, N - k);
                // Gentle frequency smoothing limits isolated spectral holes.
                double g = (2 * gain[b] + gain[Math.max(0, b - 1)]
                        + gain[Math.min(BINS - 1, b + 1)]) / 4;
                re[k] *= g; im[k] *= g;
            }
            fft(re, im, true);
            for (int i = 0; i < N; i++) {
                int at = start + i;
                if (at < 0 || at >= input.length) continue;
                sum[at] += re[i] * WINDOW[i];
                weight[at] += WINDOW[i] * WINDOW[i];
            }
        }
        float[] out = new float[input.length];
        for (int i = 0; i < out.length; i++) {
            double v = weight[i] > 1e-9 ? sum[i] / weight[i] : input[i];
            // Blend back original to further protect consonants.
            v = 0.8 * v + 0.2 * input[i];
            if (!Double.isFinite(v)) return input;
            out[i] = (float)Math.max(-1.0, Math.min(1.0, v));
        }
        return out;
    }

    private static void load(float[] input, int start, double[] re, double[] im) {
        for (int i = 0; i < N; i++) {
            int at = start + i;
            re[i] = (at >= 0 && at < input.length ? input[at] : 0.0) * WINDOW[i];
            im[i] = 0.0;
        }
    }
    private static void fft(double[] re, double[] im, boolean inverse) {
        for (int i = 1, j = 0; i < N; i++) {
            int bit = N >> 1;
            while ((j & bit) != 0) { j ^= bit; bit >>= 1; }
            j ^= bit;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= N; len <<= 1) {
            double angle = (inverse ? 2.0 : -2.0) * Math.PI / len;
            double cr = Math.cos(angle), ci = Math.sin(angle);
            for (int i = 0; i < N; i += len) {
                double wr = 1.0, wi = 0.0;
                for (int j = 0; j < len / 2; j++) {
                    int a = i + j, b = a + len / 2;
                    double tr = wr * re[b] - wi * im[b], ti = wr * im[b] + wi * re[b];
                    re[b] = re[a] - tr; im[b] = im[a] - ti;
                    re[a] += tr; im[a] += ti;
                    double next = wr * cr - wi * ci;
                    wi = wr * ci + wi * cr; wr = next;
                }
            }
        }
        if (inverse) for (int i = 0; i < N; i++) { re[i] /= N; im[i] /= N; }
    }
}
