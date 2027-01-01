package com.mukocode.arbede;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/** Instant, persistent TR / EN localization backed by SharedPreferences and Android resources. */
final class ArbedeLocale {
    static final String PREFS = "arbede_locale";
    static final String KEY_LANG = "lang";
    static final String TR = "tr";
    static final String EN = "en";

    private ArbedeLocale() {}

    static String normalize(String code) {
        return EN.equalsIgnoreCase(code) ? EN : TR;
    }

    static String systemDefault() {
        Locale def = Locale.getDefault();
        return def != null && EN.equalsIgnoreCase(def.getLanguage()) ? EN : TR;
    }

    static String load(SharedPreferences prefs) {
        if (prefs == null) return systemDefault();
        String saved = prefs.getString(KEY_LANG, null);
        return saved == null ? systemDefault() : normalize(saved);
    }

    static String load(Context context) {
        return load(context.getSharedPreferences(PREFS, 0));
    }

    static String save(SharedPreferences prefs, String code) {
        String lang = normalize(code);
        prefs.edit().putString(KEY_LANG, lang).apply();
        return lang;
    }

    static String save(Context context, String code) {
        return save(context.getSharedPreferences(PREFS, 0), code);
    }

    static String toggle(SharedPreferences prefs) {
        return save(prefs, EN.equals(load(prefs)) ? TR : EN);
    }

    static String toggle(Context context) {
        return toggle(context.getSharedPreferences(PREFS, 0));
    }

    static Locale locale(String lang) {
        return new Locale(normalize(lang));
    }

    static Locale locale(Context context) {
        return locale(load(context));
    }

    static Resources resources(Context context) {
        Configuration config = new Configuration(context.getResources().getConfiguration());
        config.setLocale(locale(context));
        return context.createConfigurationContext(config).getResources();
    }
}
