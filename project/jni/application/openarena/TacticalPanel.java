package com.mukocode.arbede;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.MenuState.*;

abstract class TacticalPanel extends FrameLayout {
    static final int TEXT = 0xfff2f4f6, AMBER = 0xffe88a2e, SILVER = 0xffc8cfd8;
    private final HudInsets bounds = new HudInsets();
    final FrameLayout chrome;
    final TouchOverlay touch;
    final MenuState state;
    final Runnable close;
    final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int query;

    static Dialog show(MainActivity host, TouchOverlay touch, MenuState state, Runnable done) {
        Dialog dialog = new Dialog(host, R.style.ArbedeTheme);
        TacticalPanel panel = state.panel == SINGLE || state.panel == MULTI
                ? new RoomPanel(host, touch, state, dialog::dismiss)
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
        chrome = new FrameLayout(context);
        addView(chrome, MATCH_PARENT, MATCH_PARENT);
        setClickable(true);
    }

    abstract void display();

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

    String text(int id) { return getResources().getString(id); }
    String[] labels(int id) { return getResources().getStringArray(id); }
    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    void message(int id) { Toast.makeText(getContext(), id, Toast.LENGTH_SHORT).show(); }

    final class Bevel extends Drawable {
        private final Path path = new Path();
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean active, down;

        @Override protected void onBoundsChange(Rect b) {
            float k = dp(8), pad = dp(1);
            path.reset();
            path.moveTo(b.left + k, b.top + pad);
            path.lineTo(b.right - pad, b.top + pad);
            path.lineTo(b.right - pad, b.bottom - k);
            path.lineTo(b.right - k, b.bottom - pad);
            path.lineTo(b.left + pad, b.bottom - pad);
            path.lineTo(b.left + pad, b.top + k);
            path.close();
        }

        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] flags) {
            active = down = false;
            for (int flag : flags) {
                if (flag == android.R.attr.state_selected || flag == android.R.attr.state_focused) active = true;
                if (flag == android.R.attr.state_pressed) down = true;
            }
            invalidateSelf();
            return true;
        }

        @Override public void draw(Canvas canvas) {
            brush.setStyle(Paint.Style.FILL);
            brush.setColor(down ? 0xef96501b : active ? 0xe057341c : 0xcf14171c);
            canvas.drawPath(path, brush);
            brush.setStyle(Paint.Style.STROKE);
            brush.setStrokeWidth(dp(1));
            brush.setColor(active || down ? AMBER : SILVER);
            canvas.drawPath(path, brush);
            if (active) {
                Rect b = getBounds();
                brush.setStrokeWidth(dp(3));
                canvas.drawLine(b.left + dp(2), b.top + dp(8), b.left + dp(2), b.bottom - dp(1), brush);
            }
        }

        @Override public void setAlpha(int alpha) { brush.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { brush.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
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

    LinearLayout page(int heading) {
        query = -1;
        chrome.removeAllViews();
        setBackgroundColor(0xeb0c1016);
        LinearLayout body = column();
        body.setPadding(dp(12), dp(4), dp(12), dp(6));
        chrome.addView(body, MATCH_PARENT, MATCH_PARENT);
        LinearLayout top = row();
        body.addView(top, MATCH_PARENT, WRAP_CONTENT);
        title(top, text(heading)).setLayoutParams(weight(1));
        button(top, text(R.string.menu_back), this::back);
        return body;
    }

    LinearLayout.LayoutParams weight(float value) {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, value);
    }

    LinearLayout scroll(LinearLayout parent, float weight) {
        ScrollView scroll = new ScrollView(getContext());
        parent.addView(scroll, new LinearLayout.LayoutParams(0, MATCH_PARENT, weight));
        LinearLayout list = column();
        list.setPadding(dp(5), 0, dp(5), dp(12));
        scroll.addView(list);
        return list;
    }

    TextView title(LinearLayout parent, String text) {
        TextView label = new TextView(getContext());
        label.setText(text);
        label.setTextColor(AMBER);
        label.setTextSize(14);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setPadding(dp(8), dp(8), dp(8), dp(6));
        parent.addView(label);
        return label;
    }

    Button button(LinearLayout parent, String label, Runnable action) {
        Button button = new Button(getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(13);
        button.setTextColor(TEXT);
        button.setMinWidth(0);
        button.setMinimumWidth(dp(40));
        button.setMinHeight(dp(42));
        button.setMinimumHeight(dp(42));
        button.setPadding(dp(10), dp(3), dp(10), dp(3));
        button.setBackground(new Bevel());
        button.setOnClickListener(v -> action.run());
        int width = parent.getOrientation() == LinearLayout.VERTICAL ? MATCH_PARENT : WRAP_CONTENT;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, WRAP_CONTENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        parent.addView(button, lp);
        return button;
    }

    EditText field(LinearLayout parent, int label, String value) {
        title(parent, text(label));
        EditText edit = new EditText(getContext());
        edit.setSingleLine();
        edit.setTextColor(TEXT);
        edit.setHintTextColor(SILVER);
        edit.setContentDescription(text(label));
        edit.setText(value);
        edit.setBackground(new Bevel());
        edit.setPadding(dp(10), dp(6), dp(10), dp(6));
        parent.addView(edit, MATCH_PARENT, dp(44));
        return edit;
    }

    void choice(LinearLayout list, int label, String[] values, int selected, IntConsumer change) {
        LinearLayout line = row();
        list.addView(line, MATCH_PARENT, WRAP_CONTENT);
        TextView caption = title(line, text(label));
        caption.setLayoutParams(weight(1));
        caption.setTextColor(TEXT);
        TextView value = new TextView(getContext());
        value.setGravity(Gravity.CENTER);
        value.setTextColor(AMBER);
        value.setText(values[selected]);
        int[] index = {selected};
        IntConsumer move = step -> {
            int i = (index[0] + step + values.length) % values.length;
            index[0] = i;
            value.setText(values[i]);
            change.accept(i);
        };
        button(line, "‹", () -> move.accept(-1)).setContentDescription(text(R.string.arb_previous));
        line.addView(value, weight(1.12f));
        button(line, "›", () -> move.accept(1)).setContentDescription(text(R.string.arb_next));
    }
}
