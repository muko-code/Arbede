package com.mukocode.arbede;

import android.content.SharedPreferences;

import java.util.Locale;

/** Persistent real gameplay statistics recorded from live OpenArena matches. */
final class CareerStats {
    static final String PREFS = "arbede_career";
    static final String GITHUB_URL = "https://github.com/muko-code/Arbede";
    private static final String KEY_MATCHES = "matches";
    private static final String KEY_WINS = "wins";
    private static final String KEY_SCORE = "score";
    private static final String KEY_DEATHS = "deaths";
    private static final String KEY_BEST = "best_score";

    final int matches;
    final int wins;
    final int score;
    final int deaths;
    final int bestScore;

    CareerStats(int matches, int wins, int score, int deaths, int bestScore) {
        this.matches = Math.max(0, matches);
        this.wins = Math.max(0, wins);
        this.score = Math.max(0, score);
        this.deaths = Math.max(0, deaths);
        this.bestScore = Math.max(0, bestScore);
    }

    static CareerStats load(SharedPreferences prefs) {
        if (prefs == null) return new CareerStats(0, 0, 0, 0, 0);
        return new CareerStats(
                prefs.getInt(KEY_MATCHES, 0),
                prefs.getInt(KEY_WINS, 0),
                prefs.getInt(KEY_SCORE, 0),
                prefs.getInt(KEY_DEATHS, 0),
                prefs.getInt(KEY_BEST, 0)
        );
    }

    static CareerStats record(SharedPreferences prefs, int addMatches, int addWins,
                              int addScore, int addDeaths, int matchBest) {
        CareerStats current = load(prefs);
        int dm = Math.max(0, addMatches);
        int dw = Math.max(0, addWins);
        int ds = Math.max(0, addScore);
        int dd = Math.max(0, addDeaths);
        int mb = Math.max(0, matchBest);
        if (dm == 0 && dw == 0 && ds == 0 && dd == 0 && mb <= current.bestScore) return current;
        CareerStats updated = new CareerStats(
                current.matches + dm,
                current.wins + dw,
                current.score + ds,
                current.deaths + dd,
                Math.max(current.bestScore, mb)
        );
        if (prefs != null) {
            prefs.edit()
                    .putInt(KEY_MATCHES, updated.matches)
                    .putInt(KEY_WINS, updated.wins)
                    .putInt(KEY_SCORE, updated.score)
                    .putInt(KEY_DEATHS, updated.deaths)
                    .putInt(KEY_BEST, updated.bestScore)
                    .apply();
        }
        return updated;
    }

    static CareerStats reset(SharedPreferences prefs) {
        if (prefs != null) {
            prefs.edit()
                    .putInt(KEY_MATCHES, 0)
                    .putInt(KEY_WINS, 0)
                    .putInt(KEY_SCORE, 0)
                    .putInt(KEY_DEATHS, 0)
                    .putInt(KEY_BEST, 0)
                    .apply();
        }
        return new CareerStats(0, 0, 0, 0, 0);
    }

    String kdText() {
        if (score == 0 && deaths == 0) return "0.00";
        float ratio = deaths == 0 ? (float) score : (float) score / deaths;
        return String.format(Locale.US, "%.2f", ratio);
    }

    int winRatePercent() {
        return matches <= 0 ? 0 : Math.min(100, Math.round(wins * 100f / matches));
    }
}
