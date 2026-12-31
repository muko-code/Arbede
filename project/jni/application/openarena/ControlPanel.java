package com.mukocode.arbede;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.mukocode.arbede.ControlConfig.*;

/** A single draft spans settings and layout. Only Save changes the live configuration. */
final class ControlPanel extends FrameLayout {
    private static final int INK = 0xff10141a, CARD = 0xff1c232d, EDGE = 0xff37404b;
    private static final int TEXT = 0xfff2f4f6, AMBER = 0xffff8146;
    private static final String[] NAMES = {"Sağ ateş", "Zıplama", "Çömelme", "Yakınlaştırma",
            "Skor", "Önceki silah", "Sonraki silah", "Duraklatma", "Sol ateş", "Joystick", "Ayarlar"};
    private final HudInsets bounds = new HudInsets();
    private final SharedPreferences prefs;
    private final ControlConfig draft;
    private final Runnable close;
    private final FrameLayout chrome;
    private HudEditor editor;
    private Button selection;
    private SeekBar size, opacity;

    static Dialog show(Activity host, boolean editor, Runnable done) {
        Dialog dialog = new Dialog(host, R.style.ArbedeTheme);
        ControlPanel panel = new ControlPanel(host, dialog::dismiss);
        if (editor) panel.edit();
        dialog.setContentView(panel);
        dialog.setOnDismissListener(ignored -> done.run());
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dialog.show();
        window.setLayout(MATCH_PARENT, MATCH_PARENT);
        DimSystemStatusBar.dim(panel, window);
        return dialog;
    }

    ControlPanel(Activity host, Runnable close) {
        super(host);
        this.close = close;
        prefs = host.getSharedPreferences(PREFS, 0);
        draft = ControlConfig.load(prefs);
        chrome = new FrameLayout(host);
        addView(chrome, MATCH_PARENT, MATCH_PARENT);
        setClickable(true);
        settings();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        bounds.update(insets);
        chrome.setPadding(bounds.safe.left, bounds.safe.top, bounds.safe.right, bounds.safe.bottom);
        return insets;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable surface(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(7));
        shape.setStroke(dp(1), color == AMBER ? AMBER : EDGE);
        return shape;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private TextView title(LinearLayout parent, String text) {
        TextView label = new TextView(getContext());
        label.setText(text);
        label.setTextColor(AMBER);
        label.setTextSize(14);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(dp(10), dp(10), dp(10), dp(6));
        parent.addView(label);
        return label;
    }

    private RippleDrawable clickable(int color) {
        return new RippleDrawable(ColorStateList.valueOf(0x42ffffff), surface(color), null);
    }

    private Button button(LinearLayout parent, String name, Runnable action) {
        Button button = new Button(getContext());
        button.setText(name);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTextColor(TEXT);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(40));
        button.setMinimumHeight(dp(40));
        button.setPadding(dp(12), 0, dp(12), 0);
        button.setBackground(clickable(CARD));
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        parent.addView(button, lp);
        return button;
    }

    private void actions(LinearLayout parent) {
        button(parent, "İptal", close);
        Button save = button(parent, "Kaydet", () -> {
            draft.save(prefs);
            close.run();
        });
        save.setTextColor(INK);
        save.setBackground(clickable(AMBER));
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
                number.setText(percent + "%");
                if (user) change.accept(percent / 100f);
            }
        });
        int percent = Math.round(initial * 100);
        bar.setProgress(percent - min);
        number.setText(percent + "%");
        parent.addView(line, MATCH_PARENT, WRAP_CONTENT);
        return bar;
    }

    private void settings() {
        setBackgroundColor(0xf510141a);
        LinearLayout body = new LinearLayout(getContext());
        body.setOrientation(LinearLayout.VERTICAL);
        chrome.addView(body, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        LinearLayout header = row();
        TextView heading = title(header, "KONTROL AYARLARI");
        heading.setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        actions(header);
        body.addView(header, MATCH_PARENT, WRAP_CONTENT);
        ScrollView scroll = new ScrollView(getContext());
        body.addView(scroll, MATCH_PARENT, MATCH_PARENT);
        LinearLayout list = new LinearLayout(getContext());
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(10), dp(4), dp(10), dp(16));
        scroll.addView(list);
        button(list, "HUD Düzenleyiciyi Aç   ›", this::edit).setTextColor(AMBER);
        title(list, "KAMERA");
        slider(list, "X hassasiyeti", 10, 300, draft.sensitivityX, v -> draft.sensitivityX = v);
        slider(list, "Y hassasiyeti", 10, 300, draft.sensitivityY, v -> draft.sensitivityY = v);
        toggle(list, "Y eksenini ters çevir", draft.invertY, v -> draft.invertY = v);
        toggle(list, "Hız ivmesi  ·  Kapalıyken sabit hız", draft.acceleration, v -> draft.acceleration = v);
        slider(list, "İvme çarpanı", 10, 300, draft.accelerationGain, v -> draft.accelerationGain = v);
        slider(list, "Zoom çarpanı", 5, 100, draft.zoomSensitivityScale, v -> draft.zoomSensitivityScale = v);
        title(list, "HAREKET VE ATEŞ");
        toggle(list, "Sınırlı hareketli joystick  ·  Kapalıyken sabit", draft.joystickFloating,
                v -> draft.joystickFloating = v);
        slider(list, "İç ölü bölge", 0, 40, draft.deadzone, v -> draft.deadzone = v);
        toggle(list, "Sol ateş düğmesi", draft.leftFireEnabled, v -> draft.leftFireEnabled = v);
        title(list, "JİROSKOP");
        SensorManager sensors = getContext().getSystemService(SensorManager.class);
        if (sensors == null || sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE) == null) {
            draft.gyroMode = OFF;
            title(list, "Bu cihazda jiroskop bulunamadı.").setTextColor(TEXT);
            return;
        }
        String[] modes = {"Kapalı", "Her zaman açık", "Sadece ateş veya zoom"};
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
        slider(list, "Jiroskop X", 10, 300, draft.gyroX, v -> draft.gyroX = v);
        slider(list, "Jiroskop Y", 10, 300, draft.gyroY, v -> draft.gyroY = v);
        toggle(list, "Jiroskop X ters", draft.gyroInvertX, v -> draft.gyroInvertX = v);
        toggle(list, "Jiroskop Y ters", draft.gyroInvertY, v -> draft.gyroInvertY = v);
    }

    private void edit() {
        setBackgroundColor(Color.TRANSPARENT);
        chrome.removeAllViews();
        editor = new HudEditor(getContext(), draft, this::refreshSelection);
        addView(editor, 0, new LayoutParams(MATCH_PARENT, MATCH_PARENT));
        LinearLayout tools = new LinearLayout(getContext());
        tools.setClickable(true);
        tools.setOrientation(LinearLayout.VERTICAL);
        tools.setBackground(surface(0xed10141a));
        LayoutParams lp = new LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.TOP);
        chrome.addView(tools, lp);
        LinearLayout top = row();
        tools.addView(top, MATCH_PARENT, WRAP_CONTENT);
        selection = button(top, "", editor::next);
        button(top, "↕", () -> {
            lp.gravity = lp.gravity == Gravity.TOP ? Gravity.BOTTOM : Gravity.TOP;
            tools.setLayoutParams(lp);
        }).setContentDescription("Araç çubuğunu taşı");
        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        top.addView(scroll, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        LinearLayout templates = row();
        scroll.addView(templates);
        button(templates, "2 Parmak · Standart", () -> preset(false));
        button(templates, "4 Parmak · Claw", () -> preset(true));
        button(templates, "Varsayılana Sıfırla", () -> {
            draft.reset();
            editor.refresh();
        });
        actions(top);
        LinearLayout sliders = row();
        tools.addView(sliders, MATCH_PARENT, WRAP_CONTENT);
        size = slider(sliders, "Boyut", 50, 200, 1, editor::resize);
        opacity = slider(sliders, "Şeffaflık", 0, 100, 0, v -> {
            draft.slots[editor.selected()].opacity = 1 - v;
            editor.invalidate();
        });
        for (int i = 0; i < 2; i++)
            sliders.getChildAt(i).setLayoutParams(new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        refreshSelection();
    }

    private void preset(boolean claw) {
        draft.preset(claw);
        editor.refresh();
    }

    private void refreshSelection() {
        int index = editor.selected();
        selection.setText(NAMES[index] + "  ›");
        Slot slot = draft.slots[index];
        size.setProgress(Math.round(slot.scale * 100) - 50);
        opacity.setProgress(Math.round((1 - slot.opacity) * 100));
    }
}
