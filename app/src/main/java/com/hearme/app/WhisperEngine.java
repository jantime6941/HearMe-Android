package com.hearme.app;

import android.content.Context;
import com.k2fsa.sherpa.onnx.*;

public class WhisperEngine {

    private OfflineRecognizer recognizer;

    public WhisperEngine(Context context, String language) {
        this(context, language, false);
    }

    // Step 75.3: the existing multilingual Whisper Small assets can serve
    // as a second opinion for suspicious standalone Thai recognition results.
    public WhisperEngine(Context context, String language, boolean forceWhisper) {

        OfflineModelConfig model =
                new OfflineModelConfig();

        final boolean cinema = "auto".equals(language);
        if ("th".equals(language) && !forceWhisper) {

            OfflineTransducerModelConfig thai =
                    new OfflineTransducerModelConfig();

            thai.setEncoder("zipformer_th/encoder-epoch-12-avg-5.int8.onnx");
            thai.setDecoder("zipformer_th/decoder-epoch-12-avg-5.onnx");
            thai.setJoiner("zipformer_th/joiner-epoch-12-avg-5.int8.onnx");

            model.setTransducer(thai);
            model.setModelType("transducer");
            model.setTokens("zipformer_th/tokens.txt");

        } else {

            OfflineWhisperModelConfig whisper =
                    new OfflineWhisperModelConfig();

            whisper.setEncoder("whisper/base-encoder.int8.onnx");
            whisper.setDecoder("whisper/base-decoder.int8.onnx");
            // Automatic speech language; English is the internal translation bridge.
            whisper.setLanguage(cinema ? "" : language);
            whisper.setTask("transcribe");

            model.setWhisper(whisper);
            model.setTokens("whisper/base-tokens.txt");
        }

        model.setNumThreads(2);
        model.setProvider("cpu");
        model.setDebug(false);

        OfflineRecognizerConfig config =
                new OfflineRecognizerConfig();

        config.setModelConfig(model);

        recognizer = new OfflineRecognizer(
                context.getAssets(), config);
    }

    public static final class Recognition {
        public final String text, language;
        Recognition(String text, String language) { this.text = text; this.language = language; }
    }

    public synchronized String transcribe(float[] samples, int sampleRate) {
        return recognize(samples, sampleRate).text;
    }

    public synchronized Recognition recognize(float[] samples, int sampleRate) {

        if (recognizer == null ||
                samples == null ||
                samples.length == 0) {
            return new Recognition("", "");
        }

        OfflineStream stream =
                recognizer.createStream();

        try {
            stream.acceptWaveform(samples, sampleRate);
            recognizer.decode(stream);

            OfflineRecognizerResult result = recognizer.getResult(stream);
            String language = "";
            try {
                Object detected = result.getClass().getMethod("getLang").invoke(result);
                if (detected instanceof String) language = ((String) detected).trim();
            } catch (ReflectiveOperationException | RuntimeException ignored) { }
            language = language.toLowerCase(java.util.Locale.ROOT).replace("<|", "").replace("|>", "");
            if ("fil".equals(language)) language = "tl";
            return new Recognition(result.getText().trim(), language);

        } finally {
            stream.release();
        }
    }

    public synchronized void close() {
        if (recognizer != null) {
            recognizer.release();
            recognizer = null;
        }
    }
}
