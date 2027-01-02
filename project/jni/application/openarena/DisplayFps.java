package com.mukocode.arbede;

import android.content.SharedPreferences;

/**
 * Persistent user FPS limit policy (60 / 90 / 120 / Unlimited) and LTPO display mode / VSync math.
 * Stored in SharedPreferences so legacy q3config.cfg com_maxfps values never override the user's choice.
 */
final class DisplayFps {
    static final String PREFS = "arbede_display";
    static final String KEY_FPS = "fps_limit";

    static final int FPS_60 = 60;
    static final int FPS_90 = 90;
    static final int FPS_120 = 120;
    static final int FPS_UNLIMITED = 0;

    static final int[] CHOICES = { FPS_60, FPS_90, FPS_120, FPS_UNLIMITED };

    private DisplayFps() {}

    static int normalize(int fps) {
        for (int c : CHOICES) {
            if (c == fps) return c;
        }
        return FPS_60;
    }

    static int indexOf(int fps) {
        int n = normalize(fps);
        for (int i = 0; i < CHOICES.length; i++) {
            if (CHOICES[i] == n) return i;
        }
        return 0;
    }

    static int fromIndex(int index) {
        if (index < 0 || index >= CHOICES.length) return FPS_60;
        return CHOICES[index];
    }

    static int load(SharedPreferences prefs) {
        if (prefs == null) return FPS_60;
        return normalize(prefs.getInt(KEY_FPS, FPS_60));
    }

    static int save(SharedPreferences prefs, int fps) {
        int normalized = normalize(fps);
        if (prefs != null) {
            prefs.edit().putInt(KEY_FPS, normalized).apply();
        }
        return normalized;
    }

    /**
     * Swap interval for Android SurfaceFlinger: always 0 so EGL never hard-stalls onto a 60->30->20 FPS
     * VSync halving cliff when a frame slightly exceeds budget; SurfaceFlinger still composites tear-free
     * on VSync while Com_Frame's CLOCK_MONOTONIC pacer and Surface.setFrameRate/Display.Mode hold the
     * exact user FPS target without double pacing.
     */
    static int preferredSwapInterval(int fpsLimit) {
        normalize(fpsLimit);
        return 0;
    }

    /** True when hardware VSync (swapInterval >= 1) already matches target FPS within +-2 Hz. */
    static boolean shouldBypassSoftwarePacing(int swapInterval, int fpsLimit, float actualDisplayHz) {
        if (swapInterval <= 0 || fpsLimit <= 0) return false;
        if (actualDisplayHz < 30f || actualDisplayHz > 360f) return false;
        return Math.abs(actualDisplayHz - (float) fpsLimit) <= 2.0f;
    }

    /** Fixed-source frame rate hint for 60/90/120 so LTPO panels lock cleanly; default for Unlimited. */
    static boolean isFixedSourceFrameRate(int fpsLimit) {
        return normalize(fpsLimit) != FPS_UNLIMITED;
    }

    /** Target Surface.setFrameRate value aligned with both user preference and panel ceiling. */
    static float targetFrameRateHz(int fpsLimit, float maxDisplayHz) {
        float panelMax = (maxDisplayHz >= 30f && maxDisplayHz <= 360f) ? maxDisplayHz : 60f;
        int n = normalize(fpsLimit);
        if (n == FPS_UNLIMITED) {
            return panelMax;
        }
        return Math.min((float) n, panelMax);
    }

    /**
     * Picks the best display mode index matching the current physical resolution.
     * - Unlimited (0): selects the highest refresh rate available at the current resolution.
     * - Fixed target (60/90/120): selects the lowest refresh rate >= target - 0.5 Hz (saves LTPO power),
     *   or the highest available refresh rate if the panel max is below the target.
     */
    static int pickDisplayModeIndex(int fpsLimit, float[] modeHz, int[] modeW, int[] modeH,
                                    int curW, int curH) {
        if (modeHz == null || modeHz.length == 0) return -1;
        int n = normalize(fpsLimit);
        int highestIdx = -1;
        float highestHz = -1f;
        int bestMeetIdx = -1;
        float bestMeetHz = Float.MAX_VALUE;

        for (int i = 0; i < modeHz.length; i++) {
            if (modeW != null && modeH != null && i < modeW.length && i < modeH.length) {
                if (curW > 0 && curH > 0 && (modeW[i] != curW || modeH[i] != curH)) {
                    continue;
                }
            }
            float hz = modeHz[i];
            if (hz < 30f || hz > 360f) continue;

            if (hz > highestHz) {
                highestHz = hz;
                highestIdx = i;
            }
            if (n > 0 && hz >= (float) n - 0.5f && hz < bestMeetHz) {
                bestMeetHz = hz;
                bestMeetIdx = i;
            }
        }
        if (n == FPS_UNLIMITED) {
            return highestIdx;
        }
        return bestMeetIdx >= 0 ? bestMeetIdx : highestIdx;
    }
}
