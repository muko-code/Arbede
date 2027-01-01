package com.mukocode.arbede;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.MenuState.*;

abstract class TacticalPanel extends FrameLayout {
    static final int TEXT = 0xfff2f4f6, AMBER = 0xffe88a2e, SILVER = 0xffc8cfd8,
            MUTED = 0xff8d96a2, GLASS = 0xd912151a, SCRIM = 0xe20d1015,
            DOCK_BG = 0xeb101318, DIVIDER = 0x38c8cfd8;
    private final HudInsets bounds = new HudInsets();
    final FrameLayout chrome;
    final TouchOverlay touch;
    final MenuState state;
    final Runnable close;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Resources localized;
    private int query;

    static Dialog show(MainActivity host, TouchOverlay touch, MenuState state, Runnable done) {
        Dialog dialog = new Dialog(host, R.style.ArbedeTheme);
        TacticalPanel panel = state.panel == SINGLE || state.panel == MULTI || state.panel == HOST
                ? new RoomPanel(host, touch, state, dialog::dismiss)
                : state.panel == CAREER || state.panel == ABOUT
                ? new InfoPanel(host, touch, state, dialog::dismiss)
                : new ControlPanel(host, touch, state, dialog::dismiss);
        dialog.setContentView(panel);
        dialog.setOnDismissListener(ignored -> done.run());
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnKeyListener((d, key, event) -> {
            if (key != KeyEvent.KEYCODE_ESCAPE && key != KeyEvent.KEYCODE_BUTTON_B
                    && key != KeyEvent.KEYCODE_BACK) return false;
            if (event.getAction() == KeyEvent.ACTION_UP) panel.back();
            return true;
        });
        Window window = dialog.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        dialog.show();
        if (Build.VERSION.SDK_INT >= 33)
            dialog.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_OVERLAY, panel::back);
        window.setLayout(MATCH_PARENT, MATCH_PARENT);
        DimSystemStatusBar.dim(panel, window);
        panel.display();
        return dialog;
    }

    TacticalPanel(Context context, TouchOverlay touch, MenuState state, Runnable close) {
        super(context);
        this.touch = touch;
        this.state = state;
        this.close = close;
        this.localized = ArbedeLocale.resources(context);
        chrome = new FrameLayout(context);
        addView(chrome, MATCH_PARENT, MATCH_PARENT);
        setClickable(true);
    }

    abstract void display();

    void reloadLocale() {
        localized = ArbedeLocale.resources(getContext());
    }

    void back() {
        state.back();
        if (state.panel == 0) close.run();
        else display();
    }

    void catalog(Consumer<ArenaCatalog> loaded) {
        File dir = new File(Globals.DataDir, "baseoa");
        worker.execute(() -> {
            ArenaCatalog catalog = ArenaCatalog.read(dir);
            post(() -> { if (isAttachedToWindow()) loaded.accept(catalog); });
        });
    }

    void request(int action, String keys, Consumer<String> result) {
        int ticket = touch.send(action, keys);
        query = ticket;
        postDelayed(new Runnable() {
            int remaining = 60;
            @Override public void run() {
                if (!isAttachedToWindow() || ticket != query) return;
                byte[] bytes = TouchOverlay.reply(ticket);
                if (bytes != null) result.accept(new String(bytes, StandardCharsets.UTF_8));
                else if (ticket != 0 && --remaining > 0) postDelayed(this, 50);
                else {
                    message(R.string.arb_engine_busy);
                    back();
                }
            }
        }, 50);
    }

    void cancelQueries() { query = -1; }

    @Override protected void onDetachedFromWindow() {
        worker.shutdownNow();
        super.onDetachedFromWindow();
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        bounds.update(insets);
        int bottom = bounds.safe.bottom;
        if (Build.VERSION.SDK_INT >= 30)
            bottom = Math.max(bottom, insets.getInsets(WindowInsets.Type.ime()).bottom);
        chrome.setPadding(bounds.safe.left, bounds.safe.top, bounds.safe.right, bottom);
        return insets;
    }

    String text(int id) { return localized.getString(id); }
    String text(int id, Object... args) { return localized.getString(id, args); }
    String[] labels(int id) { return localized.getStringArray(id); }
    int[] intArray(int id) { return localized.getIntArray(id); }
    Locale locale() { return ArbedeLocale.locale(getContext()); }
    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    void message(int id) { Toast.makeText(getContext(), text(id), Toast.LENGTH_SHORT).show(); }

    static void openUrl(Context context, String url, String errorText) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(context, errorText, Toast.LENGTH_SHORT).show();
        }
    }

    void openUrl(String url) {
        openUrl(getContext(), url, text(R.string.menu_browser_error));
    }

    final class PillDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private boolean active, down;

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] flags) {
            active = down = false;
            for (int f : flags) {
                if (f == android.R.attr.state_selected || f == android.R.attr.state_focused) active = true;
                if (f == android.R.attr.state_pressed) down = true;
            }
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float inset = dp(1);
            rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            float r = rect.height() * 0.5f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(down ? 0x66e88a2e : active ? 0x33e88a2e : 0xaa12151a);
            c.drawRoundRect(rect, r, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(active || down ? dp(1) * 1.4f : dp(1));
            paint.setColor(active || down ? AMBER : 0x66c8cfd8);
            c.drawRoundRect(rect, r, r, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    final class TabDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active;

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] flags) {
            active = false;
            for (int f : flags)
                if (f == android.R.attr.state_selected) active = true;
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas c) {
            if (!active) return;
            Rect b = getBounds();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(AMBER);
            c.drawRect(b.left, b.bottom - dp(3), b.right, b.bottom, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Chamfered top-left amber primary CTA matching the concept dock button. */
    final class ActionDrawable extends Drawable {
        private final Path path = new Path();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean down;

        @Override protected void onBoundsChange(Rect b) {
            float cut = dp(10);
            path.reset();
            path.moveTo(b.left + cut, b.top);
            path.lineTo(b.right - dp(3), b.top);
            path.lineTo(b.right, b.top + dp(3));
            path.lineTo(b.right, b.bottom - dp(3));
            path.lineTo(b.right - dp(3), b.bottom);
            path.lineTo(b.left + dp(3), b.bottom);
            path.lineTo(b.left, b.bottom - dp(3));
            path.lineTo(b.left, b.top + cut);
            path.close();
        }

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] flags) {
            down = false;
            for (int f : flags) if (f == android.R.attr.state_pressed) down = true;
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas c) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(down ? 0xffc86f1c : AMBER);
            c.drawPath(path, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    final class GlassDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final int radius;
        private boolean focused;

        GlassDrawable(int radiusDp) { this.radius = dp(radiusDp); }

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] flags) {
            focused = false;
            for (int f : flags)
                if (f == android.R.attr.state_focused || f == android.R.attr.state_pressed) focused = true;
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float inset = dp(1);
            rect.set(b.left + inset, b.top + inset, b.right - inset, b.bottom - inset);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(GLASS);
            c.drawRoundRect(rect, radius, radius, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1));
            paint.setColor(focused ? AMBER : 0x55c8cfd8);
            c.drawRoundRect(rect, radius, radius, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class Dock {
        final LinearLayout bar;
        final TextView summary;
        final Button action;

        Dock(LinearLayout bar, TextView summary, Button action) {
            this.bar = bar;
            this.summary = summary;
            this.action = action;
        }
    }

    LinearLayout row() {
        LinearLayout view = new LinearLayout(getContext());
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    LinearLayout column() {
        LinearLayout view = new LinearLayout(getContext());
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    LinearLayout.LayoutParams weight(float value) {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, value);
    }

    View divider(LinearLayout parent) {
        View line = new View(getContext());
        line.setBackgroundColor(DIVIDER);
        parent.addView(line, MATCH_PARENT, Math.max(1, dp(1)));
        return line;
    }

    /** Creates the modern full-screen dark glass shell with `< TITLE` top bar. */
    LinearLayout shell(int heading, Consumer<LinearLayout> topExtras) {
        return shell(heading, topExtras, null);
    }

    /** Creates the compact dark glass shell with optional middle controls and top-right CTA slot. */
    LinearLayout shell(int heading, Consumer<LinearLayout> topExtras, Consumer<LinearLayout> topRight) {
        cancelQueries();
        chrome.removeAllViews();
        setBackgroundColor(SCRIM);
        LinearLayout root = column();
        chrome.addView(root, MATCH_PARENT, MATCH_PARENT);

        LinearLayout header = row();
        header.setPadding(dp(10), dp(4), dp(12), dp(3));
        root.addView(header, MATCH_PARENT, WRAP_CONTENT);

        TextView backBtn = new TextView(getContext());
        backBtn.setText("‹");
        backBtn.setTextColor(SILVER);
        backBtn.setTextSize(23);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setMinWidth(dp(32));
        backBtn.setMinHeight(dp(32));
        backBtn.setPadding(dp(2), 0, dp(8), dp(2));
        backBtn.setContentDescription(text(R.string.menu_back));
        backBtn.setOnClickListener(v -> back());
        header.addView(backBtn, WRAP_CONTENT, WRAP_CONTENT);

        TextView titleView = new TextView(getContext());
        titleView.setText(text(heading));
        titleView.setTextColor(TEXT);
        titleView.setTextSize(15.5f);
        titleView.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        titleView.setLetterSpacing(0.04f);
        titleView.setPadding(0, 0, dp(14), 0);
        header.addView(titleView, WRAP_CONTENT, WRAP_CONTENT);

        HorizontalScrollView extrasScroll = new HorizontalScrollView(getContext());
        extrasScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout extras = row();
        extrasScroll.addView(extras, WRAP_CONTENT, WRAP_CONTENT);
        header.addView(extrasScroll, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        if (topExtras != null) topExtras.accept(extras);

        if (topRight != null) {
            LinearLayout rightSlot = row();
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            rlp.leftMargin = dp(8);
            header.addView(rightSlot, rlp);
            topRight.accept(rightSlot);
        }
        return root;
    }

    Button actionButton(LinearLayout parent, String label, Runnable onAction) {
        Button action = new Button(getContext());
        action.setText(label);
        action.setAllCaps(true);
        action.setTextColor(0xffffffff);
        action.setTextSize(12.5f);
        action.setTypeface(Typeface.DEFAULT_BOLD);
        action.setLetterSpacing(0.05f);
        action.setMinHeight(dp(34));
        action.setMinimumHeight(dp(34));
        action.setMinWidth(dp(118));
        action.setPadding(dp(16), dp(4), dp(16), dp(4));
        action.setBackground(new ActionDrawable());
        action.setOnClickListener(v -> onAction.run());
        parent.addView(action, WRAP_CONTENT, WRAP_CONTENT);
        return action;
    }

    /** Slim transparent bottom info strip that never covers or clips the map grid above it. */
    TextView addSummaryStrip(LinearLayout root, String summaryText) {
        TextView summary = new TextView(getContext());
        summary.setText(summaryText);
        summary.setTextColor(0xd0c8cfd8);
        summary.setTextSize(10.5f);
        summary.setLetterSpacing(0.04f);
        summary.setSingleLine(true);
        summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        summary.setBackgroundColor(Color.TRANSPARENT);
        summary.setPadding(dp(14), dp(2), dp(14), dp(3));
        root.addView(summary, MATCH_PARENT, WRAP_CONTENT);
        return summary;
    }

    Dock addDock(LinearLayout root, String summaryText, String actionLabel, Runnable onAction) {
        divider(root);
        LinearLayout bar = row();
        bar.setBackgroundColor(DOCK_BG);
        bar.setPadding(dp(18), dp(8), dp(18), dp(8));
        root.addView(bar, MATCH_PARENT, WRAP_CONTENT);

        TextView summary = new TextView(getContext());
        summary.setText(summaryText);
        summary.setTextColor(SILVER);
        summary.setTextSize(12);
        summary.setLetterSpacing(0.04f);
        summary.setSingleLine(true);
        summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(summary, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        Button action = actionButton(bar, actionLabel, onAction);
        action.setMinHeight(dp(38));
        action.setMinimumHeight(dp(38));
        action.setMinWidth(dp(140));
        ((LinearLayout.LayoutParams) action.getLayoutParams()).leftMargin = dp(14);
        return new Dock(bar, summary, action);
    }

    TextView tabButton(LinearLayout parent, String label, boolean selected, Runnable action) {
        TextView tab = new TextView(getContext());
        tab.setText(label);
        tab.setTextSize(12);
        tab.setTypeface(Typeface.DEFAULT_BOLD);
        tab.setLetterSpacing(0.04f);
        tab.setTextColor(selected ? TEXT : MUTED);
        tab.setSelected(selected);
        tab.setBackground(new TabDrawable());
        tab.setPadding(dp(3), dp(5), dp(3), dp(6));
        tab.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        lp.rightMargin = dp(16);
        parent.addView(tab, lp);
        return tab;
    }

    TextView pillButton(LinearLayout parent, String label, boolean selected, boolean compact, Runnable action) {
        TextView pill = new TextView(getContext());
        pill.setText(label);
        pill.setTextSize(compact ? 10.5f : 11.5f);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setTextColor(selected ? AMBER : SILVER);
        pill.setSelected(selected);
        pill.setGravity(Gravity.CENTER);
        pill.setBackground(new PillDrawable());
        pill.setPadding(dp(compact ? 10 : 12), dp(compact ? 3 : 4), dp(compact ? 10 : 12), dp(compact ? 3 : 4));
        pill.setMinHeight(dp(compact ? 25 : 29));
        pill.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        lp.rightMargin = dp(5);
        parent.addView(pill, lp);
        return pill;
    }

    void stylePill(TextView pill, boolean selected) {
        pill.setSelected(selected);
        pill.setTextColor(selected ? AMBER : SILVER);
    }

    void styleTab(TextView tab, boolean selected) {
        tab.setSelected(selected);
        tab.setTextColor(selected ? TEXT : MUTED);
    }

    TextView sectionLabel(LinearLayout parent, String label) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextColor(AMBER);
        view.setTextSize(11.5f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setLetterSpacing(0.06f);
        view.setPadding(dp(2), dp(12), dp(2), dp(6));
        parent.addView(view, MATCH_PARENT, WRAP_CONTENT);
        return view;
    }

    TextView mutedNote(LinearLayout parent, String label) {
        TextView view = new TextView(getContext());
        view.setText(label);
        view.setTextColor(MUTED);
        view.setTextSize(13);
        view.setPadding(dp(4), dp(12), dp(4), dp(8));
        parent.addView(view, MATCH_PARENT, WRAP_CONTENT);
        return view;
    }

    void pillGroup(LinearLayout parent, String label, String[] options, int selected, IntConsumer onSelect) {
        LinearLayout block = column();
        block.setPadding(0, dp(6), 0, dp(8));
        parent.addView(block, MATCH_PARENT, WRAP_CONTENT);

        TextView caption = new TextView(getContext());
        caption.setText(label);
        caption.setTextColor(SILVER);
        caption.setTextSize(12.5f);
        caption.setPadding(dp(2), 0, 0, dp(6));
        block.addView(caption, MATCH_PARENT, WRAP_CONTENT);

        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        block.addView(scroll, MATCH_PARENT, WRAP_CONTENT);
        LinearLayout strip = row();
        scroll.addView(strip, WRAP_CONTENT, WRAP_CONTENT);

        TextView[] items = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            int idx = i;
            items[i] = pillButton(strip, options[i], i == selected, false, () -> {
                for (int j = 0; j < items.length; j++) stylePill(items[j], j == idx);
                onSelect.accept(idx);
            });
        }
    }

    Switch toggleRow(LinearLayout parent, String label, boolean value, Consumer<Boolean> onChange) {
        Switch sw = new Switch(getContext());
        sw.setText(label);
        sw.setTextColor(TEXT);
        sw.setTextSize(13.5f);
        sw.setChecked(value);
        sw.setPadding(dp(2), dp(10), dp(2), dp(10));
        sw.setMinHeight(dp(44));
        ColorStateList thumb = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{AMBER, SILVER});
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{0x66e88a2e, 0x44c8cfd8});
        sw.setThumbTintList(thumb);
        sw.setTrackTintList(track);
        sw.setOnCheckedChangeListener((v, checked) -> onChange.accept(checked));
        parent.addView(sw, MATCH_PARENT, WRAP_CONTENT);
        return sw;
    }

    SeekBar sliderRow(LinearLayout parent, String label, int min, int max, int initial,
                      IntFunction<String> format, IntConsumer onChange) {
        LinearLayout block = column();
        block.setPadding(0, dp(6), 0, dp(6));
        parent.addView(block, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout top = row();
        block.addView(top, MATCH_PARENT, WRAP_CONTENT);

        TextView caption = new TextView(getContext());
        caption.setText(label);
        caption.setTextColor(SILVER);
        caption.setTextSize(12.5f);
        top.addView(caption, weight(1));

        TextView valueView = new TextView(getContext());
        valueView.setTextColor(AMBER);
        valueView.setTextSize(12.5f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setText(format.apply(initial));
        top.addView(valueView, WRAP_CONTENT, WRAP_CONTENT);

        SeekBar bar = new SeekBar(getContext());
        bar.setContentDescription(label);
        bar.setMax(max - min);
        bar.setProgress(Math.max(0, Math.min(max - min, initial - min)));
        bar.setProgressTintList(ColorStateList.valueOf(AMBER));
        bar.setThumbTintList(ColorStateList.valueOf(AMBER));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x44c8cfd8));
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
            @Override public void onProgressChanged(SeekBar s, int progress, boolean user) {
                int current = min + progress;
                valueView.setText(format.apply(current));
                if (user) onChange.accept(current);
            }
        });
        block.addView(bar, MATCH_PARENT, WRAP_CONTENT);
        return bar;
    }

    EditText field(LinearLayout parent, int label, String value) {
        TextView caption = new TextView(getContext());
        caption.setText(text(label));
        caption.setTextColor(SILVER);
        caption.setTextSize(12.5f);
        caption.setPadding(dp(2), dp(8), 0, dp(6));
        parent.addView(caption, MATCH_PARENT, WRAP_CONTENT);

        EditText edit = new EditText(getContext());
        edit.setSingleLine();
        edit.setTextColor(TEXT);
        edit.setHintTextColor(MUTED);
        edit.setTextSize(14);
        edit.setContentDescription(text(label));
        edit.setText(value);
        edit.setBackground(new GlassDrawable(8));
        edit.setPadding(dp(12), dp(8), dp(12), dp(8));
        parent.addView(edit, MATCH_PARENT, dp(44));
        return edit;
    }
}
