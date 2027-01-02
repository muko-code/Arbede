package com.mukocode.arbede;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.ControlConfig.*;
import static com.mukocode.arbede.GameSettings.*;
import static com.mukocode.arbede.MenuState.*;

final class ControlPanel extends TacticalPanel {
    private final SharedPreferences prefs;
    private final ControlConfig draft;
    private String[] names;
    private Draft values;
    private HudEditor editor;
    private ControlConfig layout;
    private TextView selection;
    private Dock dock;
    private SeekBar size, opacity;
    private ScrollView settingsScroll;
    private LinearLayout content;
    private EditText player;
    private String[] models;
    private int tab;
    private GameSettings.Quality.GraphicsConfig gfxConfig;
    private boolean isApplyingPreset;

    ControlPanel(MainActivity host, TouchOverlay touch, MenuState state, Runnable close) {
        super(host, touch, state, close);
        prefs = host.getSharedPreferences(PREFS, 0);
        draft = ControlConfig.load(prefs);
        names = labels(R.array.arb_control_names);
        tab = state.panel == CONTROLS ? 2 : 0;
    }

    @Override void display() {
        reloadLocale();
        names = labels(R.array.arb_control_names);
        if (state.panel == EDITOR) {
            edit();
            return;
        }
        if (editor != null) {
            removeView(editor);
            editor = null;
        }
        LinearLayout root = shell(R.string.arb_center, null);
        if (values == null) {
            mutedNote(root, text(R.string.arb_reading_settings)).setPadding(dp(18), dp(20), dp(18), dp(12));
            request(READ, GameSettings.keys(), snapshot -> {
                values = new Draft(snapshot);
                if (root.getParent() == chrome) display();
            });
        } else {
            settings(root);
        }
    }

    private void settings(LinearLayout root) {
        HorizontalScrollView tabScroll = new HorizontalScrollView(getContext());
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setPadding(dp(16), dp(2), dp(16), 0);
        root.addView(tabScroll, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout tabs = row();
        tabScroll.addView(tabs, WRAP_CONTENT, WRAP_CONTENT);
        divider(root);

        settingsScroll = new ScrollView(getContext());
        root.addView(settingsScroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        content = column();
        content.setPadding(dp(20), dp(10), dp(20), dp(20));
        settingsScroll.addView(content, MATCH_PARENT, WRAP_CONTENT);

        dock = addDock(root, text(R.string.arb_settings_ready), text(R.string.arb_apply), this::save);

        String[] headings = labels(R.array.arb_tabs);
        TextView[] tabViews = new TextView[headings.length];
        for (int i = 0; i < headings.length; i++) {
            int index = i;
            tabViews[i] = tabButton(tabs, headings[i], i == tab, () -> {
                tab = index;
                for (int j = 0; j < tabViews.length; j++) styleTab(tabViews[j], j == tab);
                showTab();
                settingsScroll.scrollTo(0, 0);
            });
        }
        showTab();
    }

    private void save() {
        if (player != null) values.put(PLAYER, player.getText().toString());
        try {
            String command = values.commands();
            if (!command.isEmpty() && touch.send(APPLY, command) == 0) {
                message(R.string.arb_engine_busy);
                return;
            }
            draft.save(prefs);
            close.run();
        } catch (IllegalArgumentException invalid) {
            message(R.string.arb_invalid_name);
        }
    }

    private void updateApply() {
        boolean restart = values.restartNeeded();
        dock.action.setText(text(restart ? R.string.arb_restart_video : R.string.arb_apply));
        dock.summary.setText(text(restart ? R.string.arb_settings_restart_note : R.string.arb_settings_ready));
    }

    private void refreshGraphicsTabKeepingScroll() {
        int scrollY = settingsScroll != null ? settingsScroll.getScrollY() : 0;
        showTab();
        if (settingsScroll != null) {
            settingsScroll.post(() -> settingsScroll.scrollTo(0, scrollY));
        }
    }

    private void applyCustomChange(SharedPreferences displayPrefs, Runnable mutate) {
        if (isApplyingPreset) return;
        boolean wasCustom = gfxConfig.quality == GameSettings.Quality.CUSTOM;
        mutate.run();
        gfxConfig = GameSettings.Quality.saveCustom(displayPrefs, gfxConfig);
        touch.applyGraphicsConfig(gfxConfig);
        if (!wasCustom) {
            refreshGraphicsTabKeepingScroll();
        }
    }

    private void showTab() {
        if (player != null) values.put(PLAYER, player.getText().toString());
        player = null;
        content.removeAllViews();
        updateApply();
        switch (tab) {
            case 0:
                SharedPreferences displayPrefs = getContext().getSharedPreferences(DisplayFps.PREFS, 0);
                int savedFps = DisplayFps.load(displayPrefs);
                pillGroup(content, text(R.string.arb_fps_limit), labels(R.array.arb_fps_limits),
                        DisplayFps.indexOf(savedFps), idx -> {
                            int chosen = DisplayFps.save(displayPrefs, DisplayFps.fromIndex(idx));
                            touch.applyDisplayFps(chosen);
                        });
                gfxConfig = GameSettings.Quality.loadConfig(displayPrefs);
                pillGroup(content, text(R.string.arb_graphics_quality), labels(R.array.arb_graphics_qualities),
                        GameSettings.Quality.indexOf(gfxConfig.quality), idx -> {
                            int level = GameSettings.Quality.fromIndex(idx);
                            isApplyingPreset = true;
                            try {
                                if (level < GameSettings.Quality.CUSTOM) {
                                    gfxConfig = GameSettings.Quality.savePreset(displayPrefs, level);
                                } else {
                                    gfxConfig = GameSettings.Quality.saveCustom(displayPrefs, gfxConfig);
                                }
                                touch.applyGraphicsConfig(gfxConfig);
                                refreshGraphicsTabKeepingScroll();
                            } finally {
                                isApplyingPreset = false;
                            }
                        });
                divider(content);
                sectionLabel(content, text(R.string.arb_gfx_custom_section));
                pillGroup(content, text(R.string.arb_gfx_shadows), labels(R.array.arb_gfx_shadows_opts),
                        GameSettings.Quality.clamp(gfxConfig.shadows, 0, 3),
                        idx -> applyCustomChange(displayPrefs, () -> gfxConfig.shadows = idx));
                toggleRow(content, text(R.string.arb_gfx_soft_particles), gfxConfig.softParticles != 0,
                        on -> applyCustomChange(displayPrefs, () -> gfxConfig.softParticles = on ? 1 : 0));
                toggleRow(content, text(R.string.arb_gfx_surface_detail), gfxConfig.surfaceDetail != 0,
                        on -> applyCustomChange(displayPrefs, () -> gfxConfig.surfaceDetail = on ? 1 : 0));
                pillGroup(content, text(R.string.arb_gfx_parallax), labels(R.array.arb_gfx_parallax_opts),
                        GameSettings.Quality.clamp(gfxConfig.parallax, 0, 2),
                        idx -> applyCustomChange(displayPrefs, () -> gfxConfig.parallax = idx));
                toggleRow(content, text(R.string.arb_gfx_dlight), gfxConfig.dlight != 0,
                        on -> applyCustomChange(displayPrefs, () -> gfxConfig.dlight = on ? 1 : 0));
                pillGroup(content, text(R.string.arb_gfx_aniso), labels(R.array.arb_gfx_aniso_opts),
                        GameSettings.Quality.anisoIndex(gfxConfig.aniso),
                        idx -> applyCustomChange(displayPrefs, () ->
                                gfxConfig.aniso = GameSettings.Quality.ANISO_VALUES[
                                        GameSettings.Quality.clamp(idx, 0, GameSettings.Quality.ANISO_VALUES.length - 1)]));
                pillGroup(content, text(R.string.arb_gfx_ssao), labels(R.array.arb_gfx_ssao_opts),
                        GameSettings.Quality.clamp(gfxConfig.ssao, 0, 2),
                        idx -> applyCustomChange(displayPrefs, () -> gfxConfig.ssao = idx));
                toggleRow(content, text(R.string.arb_gfx_bloom_tone), gfxConfig.bloomTone != 0,
                        on -> applyCustomChange(displayPrefs, () -> gfxConfig.bloomTone = on ? 1 : 0));
                toggleRow(content, text(R.string.arb_gfx_fxaa), gfxConfig.fxaa != 0,
                        on -> applyCustomChange(displayPrefs, () -> gfxConfig.fxaa = on ? 1 : 0));
                divider(content);
                sectionLabel(content, text(R.string.arb_gfx_display_section));
                select(LIGHT, R.string.arb_lighting, labels(R.array.arb_lighting), "0", "1");
                select(DETAIL, R.string.arb_geometry, labels(R.array.arb_detail), "0", "1", "2");
                select(TEXTURES, R.string.arb_texture, labels(R.array.arb_detail), "0", "1", "2");
                sliderRow(content, text(R.string.arb_fov), 80, 120, Math.round(values.number(FOV)),
                        v -> text(R.string.arb_degrees, v), v -> values.put(FOV, Integer.toString(v)));
                flag(FLARES, R.string.arb_flares);
                flag(FPS, R.string.arb_fps);
                break;
            case 1:
                volume(VOLUME, R.string.arb_volume);
                volume(MUSIC, R.string.arb_music);
                volume(EFFECTS, R.string.arb_effects);
                break;
            case 2:
                controls(content);
                break;
            case 3:
                player = field(content, R.string.arb_player, values.get(PLAYER));
                if (models == null) {
                    TextView busy = mutedNote(content, text(R.string.arb_reading_models));
                    catalog(c -> {
                        models = c.models.toArray(new String[0]);
                        if (tab == 3 && busy.getParent() == content) {
                            content.removeView(busy);
                            model();
                        }
                    });
                } else model();
                select(RATE, R.string.arb_rate, labels(R.array.arb_rates), "10000", "25000", "50000");
                divider(content);
                flag(DOWNLOAD, R.string.arb_download);
                flag(DELAG, R.string.arb_delag);
                divider(content);
                int langIndex = ArbedeLocale.EN.equals(ArbedeLocale.load(getContext())) ? 1 : 0;
                pillGroup(content, text(R.string.arb_language), labels(R.array.arb_languages), langIndex, idx -> {
                    String nextLang = idx == 1 ? ArbedeLocale.EN : ArbedeLocale.TR;
                    if (nextLang.equals(ArbedeLocale.load(getContext()))) return;
                    if (player != null) values.put(PLAYER, player.getText().toString());
                    ArbedeLocale.save(getContext(), nextLang);
                    reloadLocale();
                    touch.menu.reloadStrings();
                    display();
                });
                LinearLayout aboutRow = row();
                aboutRow.setPadding(0, dp(6), 0, dp(6));
                content.addView(aboutRow, MATCH_PARENT, WRAP_CONTENT);
                pillButton(aboutRow, text(R.string.arb_open_about), false, false, () -> {
                    close.run();
                    touch.post(() -> touch.menu.open(ABOUT));
                });
                break;
        }
    }

    private void model() {
        select(MODEL, R.string.arb_character, models, models);
    }

    private void select(GameSettings key, int label, String[] optionsLabels, String... options) {
        String current = values.get(key);
        if (key == MODEL) current = current.split("/", 2)[0];
        if (key == ANISO && values.number(ANISO_ENABLED) == 0) current = "1";
        int selected = 0;
        for (int i = 0; i < options.length; i++)
            if (current.equalsIgnoreCase(options[i])) selected = i;
        pillGroup(content, text(label), optionsLabels, selected, index -> {
            values.put(key, options[index]);
            updateApply();
        });
    }

    private void flag(GameSettings key, int label) {
        toggleRow(content, text(label), values.number(key) != 0, on -> values.put(key, on ? "1" : "0"));
    }

    private void volume(GameSettings key, int label) {
        sliderRow(content, text(label), 0, 100, Math.round(values.number(key) * 100),
                v -> text(R.string.arb_percent, v), v -> values.put(key, Float.toString(v / 100f)));
    }

    private void percentSlider(LinearLayout parent, String name, int min, int max, float initial,
                               Consumer<Float> change) {
        sliderRow(parent, name, min, max, Math.round(initial * 100),
                v -> text(R.string.arb_percent, v), v -> change.accept(v / 100f));
    }

    private void controls(LinearLayout list) {
        LinearLayout editorRow = row();
        editorRow.setPadding(0, dp(4), 0, dp(10));
        list.addView(editorRow, MATCH_PARENT, WRAP_CONTENT);
        pillButton(editorRow, text(R.string.arb_open_editor), true, false, () -> {
            state.open(EDITOR);
            display();
        });
        divider(list);

        sectionLabel(list, text(R.string.arb_camera));
        percentSlider(list, text(R.string.arb_sensitivity_x), 10, 300, draft.sensitivityX, v -> draft.sensitivityX = v);
        percentSlider(list, text(R.string.arb_sensitivity_y), 10, 300, draft.sensitivityY, v -> draft.sensitivityY = v);
        toggleRow(list, text(R.string.arb_invert_y), draft.invertY, v -> draft.invertY = v);
        toggleRow(list, text(R.string.arb_accel), draft.acceleration, v -> draft.acceleration = v);
        percentSlider(list, text(R.string.arb_gain), 10, 300, draft.accelerationGain, v -> draft.accelerationGain = v);
        percentSlider(list, text(R.string.arb_zoom), 5, 100, draft.zoomSensitivityScale, v -> draft.zoomSensitivityScale = v);
        divider(list);

        sectionLabel(list, text(R.string.arb_movement));
        toggleRow(list, text(R.string.arb_floating), draft.joystickFloating, v -> draft.joystickFloating = v);
        percentSlider(list, text(R.string.arb_deadzone), 0, 40, draft.deadzone, v -> draft.deadzone = v);
        toggleRow(list, text(R.string.arb_left_fire), draft.leftFireEnabled, v -> draft.leftFireEnabled = v);
        divider(list);

        sectionLabel(list, text(R.string.arb_gyro));
        SensorManager sensors = getContext().getSystemService(SensorManager.class);
        if (sensors == null || sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) == null) {
            draft.gyroMode = OFF;
            mutedNote(list, text(R.string.arb_missing_gyro));
            return;
        }
        pillGroup(list, text(R.string.arb_gyro), labels(R.array.arb_gyro_modes), draft.gyroMode,
                mode -> draft.gyroMode = mode);
        percentSlider(list, text(R.string.arb_gyro_x), 10, 300, draft.gyroX, v -> draft.gyroX = v);
        percentSlider(list, text(R.string.arb_gyro_y), 10, 300, draft.gyroY, v -> draft.gyroY = v);
        toggleRow(list, text(R.string.arb_invert_gx), draft.gyroInvertX, v -> draft.gyroInvertX = v);
        toggleRow(list, text(R.string.arb_invert_gy), draft.gyroInvertY, v -> draft.gyroInvertY = v);
    }

    private void edit() {
        layout = new ControlConfig();
        layout.copyLayout(draft);
        setBackgroundColor(Color.TRANSPARENT);
        chrome.removeAllViews();
        editor = new HudEditor(getContext(), layout, this::refreshSelection);
        addView(editor, 0, new LayoutParams(MATCH_PARENT, MATCH_PARENT));

        LinearLayout tools = column();
        tools.setClickable(true);
        tools.setBackground(new GlassDrawable(8));
        tools.setPadding(dp(10), dp(6), dp(10), dp(6));
        LayoutParams lp = new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP);
        chrome.addView(tools, lp);

        LinearLayout top = row();
        tools.addView(top, MATCH_PARENT, WRAP_CONTENT);
        selection = pillButton(top, "", true, true, editor::next);
        pillButton(top, "↕", false, true, () -> {
            lp.gravity = lp.gravity == Gravity.TOP ? Gravity.BOTTOM : Gravity.TOP;
            tools.setLayoutParams(lp);
        }).setContentDescription(text(R.string.arb_toolbar));

        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        top.addView(scroll, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout templates = row();
        scroll.addView(templates, WRAP_CONTENT, WRAP_CONTENT);
        pillButton(templates, text(R.string.arb_standard), false, true, () -> preset(false));
        pillButton(templates, text(R.string.arb_claw), false, true, () -> preset(true));
        pillButton(templates, text(R.string.arb_defaults), false, true, () -> {
            layout.preset(false);
            editor.refresh();
        });

        pillButton(top, text(R.string.arb_cancel), false, true, this::back);
        pillButton(top, text(R.string.arb_save), true, true, () -> {
            draft.copyLayout(layout);
            draft.save(prefs);
            back();
        });

        LinearLayout sliders = row();
        tools.addView(sliders, MATCH_PARENT, WRAP_CONTENT);
        size = sliderRow(sliders, text(R.string.arb_size), 50, 200, 100,
                v -> text(R.string.arb_percent, v), v -> editor.resize(v / 100f));
        opacity = sliderRow(sliders, text(R.string.arb_opacity), 0, 100, 0,
                v -> text(R.string.arb_percent, v), v -> {
                    layout.slots[editor.selected()].opacity = 1 - v / 100f;
                    editor.invalidate();
                });
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            if (i == 0) slp.rightMargin = dp(10);
            sliders.getChildAt(i).setLayoutParams(slp);
        }
        refreshSelection();
    }

    private void preset(boolean claw) {
        layout.preset(claw);
        editor.refresh();
    }

    private void refreshSelection() {
        int index = editor.selected();
        selection.setText(names[index]);
        Slot slot = layout.slots[index];
        size.setProgress(Math.round(slot.scale * 100) - 50);
        opacity.setProgress(Math.round((1 - slot.opacity) * 100));
    }
}
