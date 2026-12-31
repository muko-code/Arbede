package net.sourceforge.clonekeenplus;

import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import java.util.function.Consumer;

/** All state and audio service calls are confined to the audio control looper. */
final class GameAudioFocus {
    private final AudioManager manager;
    private final Handler handler;
    private final Consumer<Boolean> playback;
    private Listener current;
    private Object request;

    GameAudioFocus(AudioManager manager, Handler handler, Consumer<Boolean> playback) {
        this.manager = manager;
        this.handler = handler;
        this.playback = playback;
    }

    private final class Listener implements AudioManager.OnAudioFocusChangeListener {
        @Override public void onAudioFocusChange(int change) {
            // Legacy callbacks can arrive on the UI looper or after a new request.
            handler.post(() -> {
                if (current != this) return;
                if (change == AudioManager.AUDIOFOCUS_LOSS) {
                    abandon();
                } else {
                    // Keep the transient request registered to receive the matching gain.
                    playback.accept(change == AudioManager.AUDIOFOCUS_GAIN);
                }
            });
        }
    }

    void acquire() {
        if (current != null || manager == null) return;
        current = new Listener();
        try {
            int result;
            if (Build.VERSION.SDK_INT >= 26) {
                AudioFocusRequest game = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAcceptsDelayedFocusGain(true)
                        .setWillPauseWhenDucked(true)
                        .setOnAudioFocusChangeListener(current, handler).build();
                request = game;
                result = manager.requestAudioFocus(game);
            } else {
                result = manager.requestAudioFocus(current, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN);
            }
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) playback.accept(true);
            else if (result != AudioManager.AUDIOFOCUS_REQUEST_DELAYED) abandon();
        } catch (SecurityException | IllegalStateException denied) {
            Log.w("SDL", "Audio focus unavailable", denied);
            abandon();
        }
    }

    void abandon() {
        Listener old = current;
        current = null;
        playback.accept(false);
        if (old == null) return;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                if (request != null) manager.abandonAudioFocusRequest((AudioFocusRequest) request);
            } else {
                manager.abandonAudioFocus(old);
            }
        } catch (SecurityException | IllegalStateException denied) {
            Log.w("SDL", "Cannot release audio focus", denied);
        } finally {
            request = null;
        }
    }
}
