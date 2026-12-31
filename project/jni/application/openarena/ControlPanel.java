package com.mukocode.arbede;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.ControlConfig.*;
import static com.mukocode.arbede.GameSettings.*;
import static com.mukocode.arbede.MenuState.*;

final class ControlPanel extends TacticalPanel {
    private final SharedPreferences prefs;
    private final ControlConfig draft;
    private final String[] names;
    private Draft values;
    private HudEditor editor;
    private ControlConfig layout;
    private Button selection, apply;
    private SeekBar size, opacity;
    private LinearLayout content;
    private EditText player;
    private String[] models;
    private int tab;

    ControlPanel(MainActivity host, TouchOverlay touch, MenuState state, Runnable close) {
        super(host, touch, state, close);
        prefs = host.getSharedPreferences(PREFS, 0);
        draft = ControlConfig.load(prefs);
        names = labels(R.array.arb_control_names);
        tab = state.panel == CONTROLS ? 2 : 0;
    }

    @Override void display() {
        if (state.panel == EDITOR) {
            edit();
            return;
        }
        if (editor != null) {
            removeView(editor);
            editor = null;
        }
        LinearLayout body = page(R.string.arb_center);
        if (values == null) {
            TextView busy = title(body, text(R.string.arb_reading_settings));
            request(READ, GameSettings.keys(), snapshot -> {
                values = new Draft(snapshot);
                body.removeView(busy);
                settings(body);
            });
        } else settings(body);
    }

    private void settings(LinearLayout body) {
        LinearLayout line = row();
        body.addView(line, MATCH_PARENT, MATCH_PARENT);
        LinearLayout tabs = scroll(line, 1);
        ScrollView scroll = new ScrollView(getContext());
        line.addView(scroll, new LinearLayout.LayoutParams(0, MATCH_PARENT, 2.8f));
        content = column();
        content.setPadding(dp(10), dp(4), dp(10), dp(16));
        scroll.addView(content);
        String[] headings = labels(R.array.arb_tabs);
        for (int i = 0; i < headings.length; i++) {
            int index = i;
            button(tabs, headings[i], () -> {
                tab = index;
                for (int j = 0; j < headings.length; j++) tabs.getChildAt(j).setSelected(j == tab);
                showTab();
                scroll.scrollTo(0, 0);
            }).setSelected(i == tab);
        }
        apply = button(tabs, text(R.string.arb_apply), this::save);
        apply.setTextColor(AMBER);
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
        apply.setText(values.restartNeeded() ? R.string.arb_restart_video : R.string.arb_apply);
    }

    private void showTab() {
        if (player != null) values.put(PLAYER, player.getText().toString());
        player = null;
        content.removeAllViews();
        updateApply();
        switch (tab) {
            case 0:
                select(LIGHT, R.string.arb_lighting, labels(R.array.arb_lighting), "0", "1");
                flag(BLOOM, R.string.arb_bloom);
                flag(FLARES, R.string.arb_flares);
                flag(FPS, R.string.arb_fps);
                select(DETAIL, R.string.arb_geometry, labels(R.array.arb_detail), "0", "1", "2");
                select(TEXTURES, R.string.arb_texture, labels(R.array.arb_detail), "0", "1", "2");
                select(FILTER, R.string.arb_texture_filter, labels(R.array.arb_texture_filter),
                        "GL_LINEAR_MIPMAP_NEAREST", "GL_LINEAR_MIPMAP_LINEAR");
                select(ANISO, R.string.arb_aniso, labels(R.array.arb_aniso), "1", "2", "4", "8", "16");
                slider(content, text(R.string.arb_fov), 80, 120, values.number(FOV) / 100,
                        v -> values.put(FOV, Integer.toString(Math.round(v * 100))), true);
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
                    TextView busy = title(content, text(R.string.arb_reading_models));
                    catalog(c -> {
                        models = c.models.toArray(new String[0]);
                        if (tab == 3 && busy.getParent() == content) {
                            content.removeView(busy);
                            model();
                        }
                    });
                } else model();
                select(RATE, R.string.arb_rate, labels(R.array.arb_rates), "10000", "25000", "50000");
                flag(DOWNLOAD, R.string.arb_download);
                flag(DELAG, R.string.arb_delag);
                break;
        }
    }

    private void model() {
        select(MODEL, R.string.arb_character, models, models);
    }

    private void select(GameSettings key, int label, String[] names, String... options) {
        String current = values.get(key);
        if (key == MODEL) current = current.split("/", 2)[0];
        if (key == ANISO && values.number(ANISO_ENABLED) == 0) current = "1";
        int selected = 0;
        for (int i = 0; i < options.length; i++)
            if (current.equalsIgnoreCase(options[i])) selected = i;
        choice(content, label, names, selected, index -> {
            values.put(key, options[index]);
            updateApply();
        });
    }

    private void flag(GameSettings key, int label) {
        toggle(content, text(label), values.number(key) != 0, on -> values.put(key, on ? "1" : "0"));
    }

    private void volume(GameSettings key, int label) {
        slider(content, text(label), 0, 100, values.number(key), v -> values.put(key, Float.toString(v)));
    }

    private void actions(LinearLayout parent) {
        button(parent, text(R.string.arb_cancel), this::back);
        button(parent, text(R.string.arb_save), () -> {
            draft.copyLayout(layout);
            draft.save(prefs);
            back();
        }).setSelected(true);
    }

    private void toggle(LinearLayout parent, String text, boolean value, Consumer<Boolean> change) {
        Switch option = new Switch(getContext());
        option.setText(text);
        option.setTextColor(TEXT);
        option.setChecked(value);
        option.setPadding(dp(12), dp(6), dp(12), dp(6));
        option.setMinHeight(dp(46));
        option.setOnCheckedChangeListener((view, checked) -> change.accept(checked));
        parent.addView(option, MATCH_PARENT, WRAP_CONTENT);
    }

    private SeekBar slider(LinearLayout parent, String name, int min, int max, float initial,
                           Consumer<Float> change) {
        return slider(parent, name, min, max, initial, change, false);
    }

    private SeekBar slider(LinearLayout parent, String name, int min, int max, float initial,
                           Consumer<Float> change, boolean degrees) {
        LinearLayout line = row();
        TextView label = title(line, name);
        label.setTextColor(TEXT);
        label.setTypeface(Typeface.DEFAULT);
        label.setMinWidth(dp(editor == null ? 120 : 80));
        SeekBar bar = new SeekBar(getContext());
        bar.setContentDescription(name);
        bar.setMax(max - min);
        bar.setMinimumHeight(dp(42));
        line.addView(bar, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        TextView number = title(line, "");
        number.setMinWidth(dp(58));
        number.setGravity(Gravity.END);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar b) {}
            @Override public void onStopTrackingTouch(SeekBar b) {}
            @Override public void onProgressChanged(SeekBar b, int progress, boolean user) {
                int percent = min + progress;
                number.setText(getResources().getString(degrees ? R.string.arb_degrees : R.string.arb_percent, percent));
                if (user) change.accept(percent / 100f);
            }
        });
        int percent = Math.round(initial * 100);
        bar.setProgress(percent - min);
        number.setText(getResources().getString(degrees ? R.string.arb_degrees : R.string.arb_percent, percent));
        parent.addView(line, MATCH_PARENT, WRAP_CONTENT);
        return bar;
    }

    private void controls(LinearLayout list) {
        button(list, text(R.string.arb_open_editor), () -> {
            state.open(EDITOR);
            display();
        }).setTextColor(AMBER);
        title(list, text(R.string.arb_camera));
        slider(list, text(R.string.arb_sensitivity_x), 10, 300, draft.sensitivityX, v -> draft.sensitivityX = v);
        slider(list, text(R.string.arb_sensitivity_y), 10, 300, draft.sensitivityY, v -> draft.sensitivityY = v);
        toggle(list, text(R.string.arb_invert_y), draft.invertY, v -> draft.invertY = v);
        toggle(list, text(R.string.arb_accel), draft.acceleration, v -> draft.acceleration = v);
        slider(list, text(R.string.arb_gain), 10, 300, draft.accelerationGain, v -> draft.accelerationGain = v);
        slider(list, text(R.string.arb_zoom), 5, 100, draft.zoomSensitivityScale, v -> draft.zoomSensitivityScale = v);
        title(list, text(R.string.arb_movement));
        toggle(list, text(R.string.arb_floating), draft.joystickFloating,
                v -> draft.joystickFloating = v);
        slider(list, text(R.string.arb_deadzone), 0, 40, draft.deadzone, v -> draft.deadzone = v);
        toggle(list, text(R.string.arb_left_fire), draft.leftFireEnabled, v -> draft.leftFireEnabled = v);
        title(list, text(R.string.arb_gyro));
        SensorManager sensors = getContext().getSystemService(SensorManager.class);
        if (sensors == null || sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) == null) {
            draft.gyroMode = OFF;
            title(list, text(R.string.arb_missing_gyro)).setTextColor(TEXT);
            return;
        }
        String[] modes = labels(R.array.arb_gyro_modes);
        HorizontalScrollView modesScroll = new HorizontalScrollView(getContext());
        list.addView(modesScroll);
        LinearLayout choices = row();
        modesScroll.addView(choices);
        for (int i = 0; i < modes.length; i++) {
            int mode = i;
            button(choices, modes[i], () -> {
                draft.gyroMode = mode;
                for (int j = 0; j < choices.getChildCount(); j++)
                    ((Button)choices.getChildAt(j)).setTextColor(j == mode ? AMBER : TEXT);
            }).setTextColor(i == draft.gyroMode ? AMBER : TEXT);
        }
        slider(list, text(R.string.arb_gyro_x), 10, 300, draft.gyroX, v -> draft.gyroX = v);
        slider(list, text(R.string.arb_gyro_y), 10, 300, draft.gyroY, v -> draft.gyroY = v);
        toggle(list, text(R.string.arb_invert_gx), draft.gyroInvertX, v -> draft.gyroInvertX = v);
        toggle(list, text(R.string.arb_invert_gy), draft.gyroInvertY, v -> draft.gyroInvertY = v);
    }

    private void edit() {
        layout = new ControlConfig();
        layout.copyLayout(draft);
        setBackgroundColor(Color.TRANSPARENT);
        chrome.removeAllViews();
        editor = new HudEditor(getContext(), layout, this::refreshSelection);
        addView(editor, 0, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        LinearLayout tools = new LinearLayout(getContext());
        tools.setClickable(true);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setBackground(new Bevel());
        LayoutParams lp = new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP);
        chrome.addView(tools, lp);
        LinearLayout top = row();
        tools.addView(top, MATCH_PARENT, WRAP_CONTENT);
        selection = button(top, "", editor::next);
        button(top, "↕", () -> {
            lp.gravity = lp.gravity == Gravity.TOP ? Gravity.BOTTOM : Gravity.TOP;
            tools.setLayoutParams(lp);
        }).setContentDescription(text(R.string.arb_toolbar));
        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        top.addView(scroll, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout templates = row();
        scroll.addView(templates);
        button(templates, text(R.string.arb_standard), () -> preset(false));
        button(templates, text(R.string.arb_claw), () -> preset(true));
        button(templates, text(R.string.arb_defaults), () -> {
            layout.preset(false);
            editor.refresh();
        });
        actions(top);
        LinearLayout sliders = row();
        tools.addView(sliders, MATCH_PARENT, WRAP_CONTENT);
        size = slider(sliders, text(R.string.arb_size), 50, 200, 1, editor::resize);
        opacity = slider(sliders, text(R.string.arb_opacity), 0, 100, 0, v -> {
            layout.slots[editor.selected()].opacity = 1 - v;
            editor.invalidate();
        });
        for (int i = 0; i < 2; i++)
            sliders.getChildAt(i).setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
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
