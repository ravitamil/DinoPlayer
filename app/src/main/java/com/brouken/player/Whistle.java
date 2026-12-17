package com.brouken.player;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.json.JSONException;

final class Whistle {
    private static boolean loaded;
    private static native void load(byte[] weights);
    private static native byte[] recognize(float[] audio,String language);

    static boolean supported() {
        return android.os.Build.VERSION.SDK_INT >= 26 && android.os.Process.is64Bit()
                && "arm64-v8a".equals(android.os.Build.SUPPORTED_ABIS[0]);
    }

    static synchronized void prepare(File directory) throws IOException {
        if (loaded) return;
        if (!supported()) throw new IOException("Whistle requires an ARM64 device with Android 8 or newer.");
        System.loadLibrary("dinowhistle");
        byte[] weights = new byte[(int) CaptionPack.WHISTLE.assets[0].bytes];
        try (DataInputStream input = new DataInputStream(new FileInputStream(new File(directory,"whistle.cact")))) {
            input.readFully(weights);
        }
        load(weights);
        loaded = true;
    }

    static synchronized String transcribe(float[] audio,String language) {
        if (!loaded) throw new IllegalStateException("Whistle is not loaded");
        byte[] bytes = recognize(audio,"auto".equals(language) ? "" : language);
        try {
            return new JSONObject(new String(bytes,StandardCharsets.UTF_8)).getString("text").trim();
        } catch (JSONException ex) {
            throw new IllegalStateException("Invalid Whistle transcription",ex);
        }
    }
}
