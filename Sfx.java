package com.dynamicisron.app;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/** Synthesized sound effects with 4 sound packs (no audio files). Buffers are generated once and cached. */
final class Sfx {
    static final int TICK = 0, OPEN = 1, CLOSE = 2, ON = 3, OFF = 4, OK = 5, FAIL = 6, DONE = 7, PAGE = 8,
            G_HIT = 9, G_SCORE = 10, G_LOSE = 11, G_WIN = 12;
    static final String[] PACKS = {"Crystal", "Soft", "Arcade", "Glass"};
    private static final int RATE = 32000, N = 13;
    private static final short[][][] CACHE = new short[4][N][];
    private static final Handler H = new Handler(Looper.getMainLooper());

    private Sfx() { }

    static void play(AnimConfig cfg, int type) {
        if (cfg == null || !cfg.sfx || type < 0 || type >= N) return;
        try {
            int pk = Math.max(0, Math.min(3, cfg.sfxPack));
            short[] s = CACHE[pk][type];
            if (s == null) { s = make(pk, type); CACHE[pk][type] = s; }
            final AudioTrack at = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(s.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC).build();
            at.write(s, 0, s.length);
            at.setVolume(Math.max(0f, Math.min(1f, cfg.sfxVol / 100f)));
            at.play();
            H.postDelayed(() -> { try { at.release(); } catch (Throwable ignored) { } }, s.length * 1000L / RATE + 250);
        } catch (Throwable ignored) { }
    }

    private static final float[][] RATIO = {{1f, 2f, 3.01f}, {1f, 0.5f, 2f}, {1f, 1f, 1f}, {1f, 2.76f, 5.4f}};
    private static final float[][] GAIN = {{1f, 0.35f, 0.12f}, {1f, 0.3f, 0.08f}, {1f, 0f, 0f}, {1f, 0.5f, 0.22f}};
    private static final float[] DECAY = {5.5f, 3.6f, 6.5f, 4.2f};
    private static final float[] ATTACK = {0.002f, 0.010f, 0.001f, 0.003f};

    /** One note: pitch glides f0 -> f1 over ms. Timbre, attack and decay depend on the pack. */
    private static void note(short[] b, int at, float f0, float f1, int ms, float vol, int pk) {
        int n = RATE * ms / 1000;
        double[] ph = new double[3];
        int att = Math.max(8, (int) (ATTACK[pk] * RATE));
        for (int i = 0; i < n && at + i < b.length; i++) {
            float t = i / (float) n;
            double f = f0 + (f1 - f0) * t;
            double v = 0;
            for (int k = 0; k < 3; k++) {
                if (GAIN[pk][k] == 0f) continue;
                ph[k] += 2 * Math.PI * f * RATIO[pk][k] / RATE;
                v += Math.sin(ph[k]) * GAIN[pk][k];
            }
            if (pk == 2) { ph[0] += 2 * Math.PI * f / RATE; v = Math.signum(Math.sin(ph[0])) * 0.45; }
            float env = (float) Math.exp(-DECAY[pk] * t) * Math.min(1f, i / (float) att);
            int o = b[at + i] + (int) (v * env * vol * 9000);
            b[at + i] = (short) Math.max(-30000, Math.min(30000, o));
        }
    }

    private static void echo(short[] b, int delayMs, float gain) {
        int dl = RATE * delayMs / 1000;
        for (int i = b.length - 1; i >= dl; i--) {
            int o = b[i] + (int) (b[i - dl] * gain);
            b[i] = (short) Math.max(-30000, Math.min(30000, o));
        }
    }

    private static short[] make(int pk, int type) {
        short[] b = new short[RATE * 9 / 10];
        float pf = pk == 1 ? 0.8f : 1f;
        int g = RATE * 85 / 1000;
        switch (type) {
            case TICK: note(b, 0, 1500 * pf, 1200 * pf, 34, 0.7f, pk); break;
            case PAGE: note(b, 0, 900 * pf, 1150 * pf, 50, 0.55f, pk); break;
            case OPEN: note(b, 0, 520 * pf, 780 * pf, 90, 0.7f, pk); note(b, g, 780 * pf, 1180 * pf, 150, 0.8f, pk); break;
            case CLOSE: note(b, 0, 1000 * pf, 700 * pf, 80, 0.7f, pk); note(b, g, 700 * pf, 460 * pf, 130, 0.7f, pk); break;
            case ON: note(b, 0, 620 * pf, 620 * pf, 70, 0.8f, pk); note(b, g, 930 * pf, 930 * pf, 140, 0.8f, pk); break;
            case OFF: note(b, 0, 930 * pf, 930 * pf, 70, 0.7f, pk); note(b, g, 620 * pf, 560 * pf, 150, 0.7f, pk); break;
            case OK: note(b, 0, 660 * pf, 660 * pf, 80, 0.7f, pk); note(b, g, 880 * pf, 880 * pf, 80, 0.7f, pk); note(b, 2 * g, 1320 * pf, 1320 * pf, 180, 0.7f, pk); break;
            case FAIL: note(b, 0, 300, 260, 140, 0.9f, pk); note(b, g * 2, 260, 190, 200, 0.9f, pk); break;
            case G_HIT: note(b, 0, 760 * pf, 520 * pf, 45, 0.7f, pk); break;
            case G_SCORE: note(b, 0, 880 * pf, 880 * pf, 60, 0.7f, pk); note(b, g * 3 / 4, 1320 * pf, 1320 * pf, 110, 0.7f, pk); break;
            case G_LOSE: note(b, 0, 440, 330, 140, 0.8f, pk); note(b, g * 2, 330, 180, 260, 0.8f, pk); break;
            case G_WIN: note(b, 0, 660 * pf, 660 * pf, 90, 0.7f, pk); note(b, g, 880 * pf, 880 * pf, 90, 0.7f, pk); note(b, 2 * g, 1320 * pf, 1320 * pf, 90, 0.7f, pk); note(b, 3 * g, 1760 * pf, 1760 * pf, 220, 0.7f, pk); break;
            default: for (int i = 0; i < 3; i++) note(b, i * g * 2, 1250 * pf, 1250 * pf, 90, 0.8f, pk); break;
        }
        if (pk == 0) echo(b, 95, 0.28f);
        else if (pk == 3) echo(b, 140, 0.36f);
        return b;
    }
}
