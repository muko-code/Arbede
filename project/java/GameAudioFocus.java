package net.sourceforge.clonekeenplus;

import android.media.AudioManager;
import android.os.Handler;
import java.util.function.Consumer;

/**
 * Coordinates foreground/background game audio gating on the audio control looper without
 * requesting exclusive audio focus, so background media (Spotify, YouTube Music, etc.)
 * continues playing and mixes cleanly with game audio.
 */
final class GameAudioFocus {
    private final Consumer<Boolean> playback;
    private boolean active;

    GameAudioFocus(AudioManager manager, Handler handler, Consumer<Boolean> playback) {
        this.playback = playback;
    }

    void acquire() {
        if (active) return;
        active = true;
        playback.accept(true);
    }

    void abandon() {
        if (!active) {
            playback.accept(false);
            return;
        }
        active = false;
        playback.accept(false);
    }
}
