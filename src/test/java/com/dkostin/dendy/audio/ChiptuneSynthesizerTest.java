package com.dkostin.dendy.audio;

import com.dkostin.dendy.audio.ChiptuneSynthesizer.SoundEffect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.*;

class ChiptuneSynthesizerTest {

    @ParameterizedTest
    @EnumSource(SoundEffect.class)
    void synthesizesNonSilentPcmWaveformForEverySoundEffect(SoundEffect effect) {
        ChiptuneSynthesizer synth = ChiptuneSynthesizer.getInstance();
        byte[] pcm = synth.getPcmBuffer(effect);

        assertTrue(pcm.length > 500, effect + " PCM buffer should have audible length");

        boolean hasNonZeroSample = false;
        for (byte sample : pcm) {
            if (sample != 0) {
                hasNonZeroSample = true;
                break;
            }
        }
        assertTrue(hasNonZeroSample, effect + " PCM buffer must contain non-silent waveform samples");
    }

    @Test
    void muteToggleWorksSafelyInHeadlessEnvironment() {
        ChiptuneSynthesizer synth = ChiptuneSynthesizer.getInstance();
        boolean original = synth.isMuted();
        try {
            synth.setMuted(true);
            assertTrue(synth.isMuted());
            assertDoesNotThrow(() -> synth.play(SoundEffect.CANNON_FIRE));
            assertFalse(synth.toggleMute());
        } finally {
            synth.setMuted(original);
        }
    }
}
