package com.hearme.app;

import android.content.Context;

import com.k2fsa.sherpa.onnx.OfflineRecognizer;
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig;
import com.k2fsa.sherpa.onnx.OfflineModelConfig;
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig;
import com.k2fsa.sherpa.onnx.OfflineStream;

public class WhisperEngine {

    private OfflineRecognizer recognizer;

    public WhisperEngine(Context context, String language) {

        OfflineWhisperModelConfig whisper =
                new OfflineWhisperModelConfig();

        whisper.setEncoder("whisper/tiny-encoder.int8.onnx");
        whisper.setDecoder("whisper/tiny-decoder.int8.onnx");
        whisper.setLanguage(language);
        whisper.setTask("transcribe");

        OfflineModelConfig model =
                new OfflineModelConfig();

        model.setWhisper(whisper);
        model.setTokens("whisper/tiny-tokens.txt");
        model.setModelType("whisper");
        model.setNumThreads(2);
        model.setProvider("cpu");
        model.setDebug(false);

        OfflineRecognizerConfig config =
                new OfflineRecognizerConfig();

        config.setModelConfig(model);

        recognizer = new OfflineRecognizer(
                context.getAssets(), config);
    }

    public synchronized String transcribe(
            float[] samples, int sampleRate) {

        if (recognizer == null ||
                samples == null ||
                samples.length == 0) {
            return "";
        }

        OfflineStream stream = recognizer.createStream();

        try {
            stream.acceptWaveform(samples, sampleRate);
            recognizer.decode(stream);

            return recognizer.getResult(stream)
                    .getText().trim();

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
