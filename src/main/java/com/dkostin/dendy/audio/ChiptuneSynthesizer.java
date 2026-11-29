package com.dkostin.dendy.audio;

import lombok.extern.slf4j.Slf4j;

import javax.sound.sampled.*;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure-Java 8-bit NES chiptune sound synthesizer using {@code javax.sound.sampled}.
 * Synthesizes pulse/square waves (25% & 50% duty cycle) and LFSR noise bursts into
 * compact in-memory PCM buffers with zero external audio files required.
 */
@Slf4j
public final class ChiptuneSynthesizer {

    public enum SoundEffect {
        STAGE_START,
        CANNON_FIRE,
        BRICK_CHIP,
        METAL_CLANG,
        POWERUP_SPAWN,
        POWERUP_PICKUP,
        TIME_FREEZE,
        TANK_EXPLOSION,
        BASE_EXPLOSION,
        STAGE_CLEAR,
        GAME_OVER
    }

    private static final float SAMPLE_RATE = 22_050f;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 8, 1, true, false);
    private static final long MIN_RETRIGGER_MS = 45L;

    private static final ChiptuneSynthesizer INSTANCE = new ChiptuneSynthesizer();

    private final Map<SoundEffect, byte[]> pcmBank = new EnumMap<>(SoundEffect.class);
    private final Map<SoundEffect, Long> lastPlayedMs = new ConcurrentHashMap<>();
    private volatile boolean muted = false;
    private final boolean audioSupported;

    private ChiptuneSynthesizer() {
        synthesizeAll();
        boolean supported = false;
        try {
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
            supported = AudioSystem.isLineSupported(info);
        } catch (Exception e) {
            log.debug("Audio output unavailable in this environment", e);
        }
        this.audioSupported = supported;
    }

    public static ChiptuneSynthesizer getInstance() {
        return INSTANCE;
    }

    public boolean toggleMute() {
        this.muted = !this.muted;
        return this.muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean isMuted() {
        return muted;
    }

    /** Exposed for headless unit tests to verify synthesized PCM waveforms. */
    public byte[] getPcmBuffer(SoundEffect effect) {
        byte[] buf = pcmBank.get(effect);
        return buf != null ? buf.clone() : new byte[0];
    }

    public void play(SoundEffect effect) {
        if (muted || !audioSupported || effect == null) {
            return;
        }
        long now = System.currentTimeMillis();
        Long prev = lastPlayedMs.get(effect);
        if (prev != null && (now - prev) < MIN_RETRIGGER_MS) {
            return;
        }
        lastPlayedMs.put(effect, now);

        byte[] pcm = pcmBank.get(effect);
        if (pcm == null || pcm.length == 0) {
            return;
        }

        Thread.ofVirtual().start(() -> {
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
            try (SourceDataLine line = (SourceDataLine) AudioSystem.getLine(info)) {
                line.open(FORMAT, Math.max(2048, pcm.length));
                line.start();
                line.write(pcm, 0, pcm.length);
                line.drain();
            } catch (Exception ignored) {
                // Ignore audio line contention or headless sandbox audio restrictions
            }
        });
    }

    private void synthesizeAll() {
        pcmBank.put(SoundEffect.CANNON_FIRE, synthPitchSweep(620, 130, 68, 0.25, 0.38));
        pcmBank.put(SoundEffect.BRICK_CHIP, synthNoiseBurst(55, 0.40, 190));
        pcmBank.put(SoundEffect.METAL_CLANG, concat(
            synthNote(1397, 32, 0.25, 0.34),
            synthNote(2093, 45, 0.25, 0.30)
        ));
        pcmBank.put(SoundEffect.POWERUP_SPAWN, synthMelody(
            new double[]{659.25, 783.99, 987.77},
            new int[]{45, 45, 70}, 0.25, 0.32
        ));
        pcmBank.put(SoundEffect.POWERUP_PICKUP, synthMelody(
            new double[]{523.25, 659.25, 783.99, 1046.50, 1318.51},
            new int[]{45, 45, 45, 55, 95}, 0.50, 0.35
        ));
        pcmBank.put(SoundEffect.TIME_FREEZE, synthMelody(
            new double[]{1174.66, 880.00, 698.46, 587.33},
            new int[]{50, 50, 55, 90}, 0.25, 0.32
        ));
        pcmBank.put(SoundEffect.TANK_EXPLOSION, synthNoiseBurst(250, 0.52, 85));
        pcmBank.put(SoundEffect.BASE_EXPLOSION, synthNoiseBurst(460, 0.60, 65));
        pcmBank.put(SoundEffect.STAGE_START, synthMelody(
            new double[]{523.25, 587.33, 659.25, 523.25, 783.99, 1046.50},
            new int[]{75, 75, 90, 70, 90, 170}, 0.25, 0.36
        ));
        pcmBank.put(SoundEffect.STAGE_CLEAR, synthMelody(
            new double[]{523.25, 659.25, 783.99, 659.25, 783.99, 1046.50},
            new int[]{70, 70, 70, 65, 85, 210}, 0.50, 0.38
        ));
        pcmBank.put(SoundEffect.GAME_OVER, synthMelody(
            new double[]{493.88, 466.16, 440.00, 392.00, 329.63},
            new int[]{95, 95, 95, 110, 240}, 0.50, 0.36
        ));
    }

    private static byte[] synthPitchSweep(
            double startHz, double endHz, int durationMs, double dutyCycle, double volume) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] out = new byte[samples];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            double freq = startHz + (endHz - startHz) * t;
            phase = (phase + freq / SAMPLE_RATE) % 1.0;
            double env = 1.0 - 0.75 * t;
            double wave = (phase < dutyCycle) ? 1.0 : -1.0;
            out[i] = (byte) Math.clamp(Math.round(wave * env * volume * 120.0), -127, 127);
        }
        return out;
    }

    private static byte[] synthNote(
            double freqHz, int durationMs, double dutyCycle, double volume) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] out = new byte[samples];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double t = i / (double) samples;
            phase = (phase + freqHz / SAMPLE_RATE) % 1.0;
            double env = Math.min(1.0, (1.0 - t) * 3.5);
            double wave = (phase < dutyCycle) ? 1.0 : -1.0;
            out[i] = (byte) Math.clamp(Math.round(wave * env * volume * 120.0), -127, 127);
        }
        return out;
    }

    private static byte[] synthMelody(
            double[] freqs, int[] durationsMs, double dutyCycle, double volume) {
        byte[][] parts = new byte[freqs.length][];
        for (int i = 0; i < freqs.length; i++) {
            parts[i] = synthNote(freqs[i], durationsMs[i], dutyCycle, volume);
        }
        return concat(parts);
    }

    private static byte[] synthNoiseBurst(int durationMs, double volume, double rumbleHz) {
        int samples = (int) (SAMPLE_RATE * durationMs / 1000.0);
        byte[] out = new byte[samples];
        int lfsr = 0xACE1;
        double subPhase = 0.0;

        for (int i = 0; i < samples; i++) {
            if (i % 6 == 0) {
                int bit = ((lfsr >> 0) ^ (lfsr >> 1)) & 1;
                lfsr = (lfsr >> 1) | (bit << 14);
            }
            double t = i / (double) samples;
            double env = Math.pow(1.0 - t, 1.4);
            double noise = ((lfsr & 1) == 1) ? 1.0 : -1.0;

            subPhase = (subPhase + (rumbleHz * (1.0 - 0.5 * t)) / SAMPLE_RATE) % 1.0;
            double sub = (subPhase < 0.5) ? 0.6 : -0.6;

            double mixed = 0.65 * noise + 0.35 * sub;
            out[i] = (byte) Math.clamp(Math.round(mixed * env * volume * 120.0), -127, 127);
        }
        return out;
    }

    private static byte[] concat(byte[]... chunks) {
        int total = 0;
        for (byte[] c : chunks) {
            total += c.length;
        }
        byte[] result = new byte[total];
        int pos = 0;
        for (byte[] c : chunks) {
            System.arraycopy(c, 0, result, pos, c.length);
            pos += c.length;
        }
        return result;
    }
}
