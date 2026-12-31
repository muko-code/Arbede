package com.mukocode.arbede;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.net.Inet4Address;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.mukocode.arbede.GameOptions.*;

/** The only owner of launcher preferences. SDL receives a snapshot in its own process. */
public final class LauncherActivity extends Activity {
    private static final String[] PAGES = {"Hızlı Maç", "Özel Maç", "Kariyer", "Online & LAN", "Ayarlar & Profil"};
    private static final String[] TABS = {"Profil", "Görüntü", "Oynanış", "Sistem"};
    private static final String LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK";
    private static final int WHITE = 0xfff5f7fb, SILVER = 0xffbac2d0, EMBER = 0xffff804b;
    private SharedPreferences prefs;
    private ArenaCatalog catalog;
    private CrashReport report;
    private AlertDialog crashDialog;
    private final Button[] pages = new Button[PAGES.length];
    private LinearLayout nav, content;
    private TextView heading;
    private int page, tab, panel, scanId;
    private String query = "", pending;
    private TextView roomAddress;
    private boolean starting;
    private Object backCallback;

    @Override public void onCreate(Bundle state) {
        report = CrashReport.install(getFilesDir());
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33) {
            android.window.OnBackInvokedCallback callback = this::navigateBack;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback);
            backCallback = callback;
        }
        // Make the previous trace available even if the layout or catalog fails again.
        if (!showCrash()) initializeMenu();
    }

    private boolean showCrash() {
        if (crashDialog != null) return true;
        String trace = report.read();
        if (trace == null) return false;
        crashDialog = new AlertDialog.Builder(this)
                .setTitle("Arbede • Hata raporu")
                .setMessage(trace)
                .setCancelable(false)
                .setNeutralButton("Kopyala", null)
                .setPositiveButton("Devam et", (dialog, which) -> {
                    report.clear();
                    crashDialog = null;
                    if (content == null) {
                        initializeMenu();
                        scanCatalog();
                    }
                }).show();
        TextView message = crashDialog.findViewById(android.R.id.message);
        if (message != null) message.setTextIsSelectable(true);
        crashDialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            try {
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("Arbede", trace));
                    toast("Hata raporu kopyalandı.");
                    return;
                }
            } catch (SecurityException denied) {
                // The message remains selectable if clipboard access is restricted.
            }
            toast("Pano kullanılamıyor. Metni seçerek kopyalayabilirsiniz.");
        });
        return true;
    }

    private void initializeMenu() {
        catalog = ArenaCatalog.read();
        prefs = getSharedPreferences("arbede", MODE_PRIVATE);
        Map<String, ?> saved = prefs.getAll();
        page = savedIndex(saved.get("page"), PAGES.length);
        tab = savedIndex(saved.get("tab"), TABS.length);
        SharedPreferences.Editor repairs = prefs.edit();
        saved.forEach((key, value) -> {
            if (!validPreference(key, value))
                repairs.remove(key);
        });
        repairs.apply();
        setContentView(R.layout.arbede_launcher);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        nav = findViewById(R.id.nav);
        content = findViewById(R.id.content);
        heading = findViewById(R.id.heading);
        View root = findViewById(R.id.arbede_root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets safe = insets.getInsetsIgnoringVisibility(
                        WindowInsets.Type.displayCutout() | WindowInsets.Type.systemBars());
                int keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(safe.left, safe.top, safe.right, Math.max(safe.bottom, keyboard));
            } else if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                android.view.DisplayCutout safe = insets.getDisplayCutout();
                view.setPadding(safe.getSafeInsetLeft(), safe.getSafeInsetTop(),
                        safe.getSafeInsetRight(), safe.getSafeInsetBottom());
            }
            return insets;
        });
        content.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l > 0 && r - l != or - ol) render();
        });
        for (int i = 0; i < PAGES.length; i++) {
            final int index = i;
            Button button = button(nav, PAGES[i], () -> {
                InputMethodManager keyboard = getSystemService(InputMethodManager.class);
                if (keyboard != null) keyboard.hideSoftInputFromWindow(nav.getWindowToken(), 0);
                page = index;
                prefs.edit().putInt("page", page).apply();
                render();
            });
            pages[i] = button;
            button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        }
        nav.addView(new View(this), new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        button(nav, "Çıkış", this::finishAndRemoveTask).setTextColor(SILVER);
        resizeRail();
    }

    private void navigateBack() {
        if (crashDialog != null || content == null) return;
        if (page == 0) {
            finish();
            return;
        }
        page = 0;
        prefs.edit().putInt("page", page).apply();
        render();
    }

    @Override protected void onDestroy() {
        if (Build.VERSION.SDK_INT >= 33 && backCallback != null)
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(
                    (android.window.OnBackInvokedCallback) backCallback);
        if (crashDialog != null) crashDialog.dismiss();
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        if (content == null) return;
        resizeRail();
        render();
    }

    private void resizeRail() {
        View rail = findViewById(R.id.rail);
        rail.getLayoutParams().width = dp(Math.min(200, Math.max(148,
                getResources().getConfiguration().screenWidthDp / 5)));
        rail.requestLayout();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        Window window = getWindow();
        if (!focused || window == null) return;
        View decorView = window.getDecorView();
        if (decorView == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController controller = decorView.getWindowInsetsController();
            if (controller != null) {
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
            }
        } else {
            decorView.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        starting = false;
        if (showCrash()) return;
        if (roomAddress != null) roomAddress.setText(wifi());
        scanCatalog();
    }

    private void scanCatalog() {
        int generation = ++scanId;
        new Thread(() -> {
            List<File> paths = new ArrayList<>();
            addPaths(paths, getFilesDir());
            try {
                for (File dir : getExternalFilesDirs(null))
                    if (dir != null) addPaths(paths, dir);
            } catch (SecurityException unavailable) {
                // Internal data and the offline catalog are still usable.
            }
            ArenaCatalog found = ArenaCatalog.read(paths.toArray(new File[0]));
            runOnUiThread(() -> {
                if (generation != scanId || isDestroyed() || starting) return;
                boolean changed = !found.maps.equals(catalog.maps) || !found.models.equals(catalog.models);
                catalog = found;
                if (changed) {
                    normalizeSelection();
                    render();
                }
            });
        }, "Arbede catalog").start();
    }

    private static void addPaths(List<File> paths, File root) {
        paths.add(new File(root, "baseoa"));
        paths.add(new File(root, ".openarena/baseoa"));
    }

    private void start(String route) {
        if (starting || pending != null) return;
        if (JOIN.equals(route) && !address(get("ip").trim())) {
            toast("Geçerli bir IPv4 adresi girin. Örnek 192.168.1.5:27960");
            return;
        }
        if ((LAN.equals(route) || MATCH.equals(route)) && !selectMap()) {
            toast("Bu mod için harita bulunamadı. Tüm haritaları göstermeyi deneyin.");
            return;
        }
        boolean local = LAN.equals(route) || (JOIN.equals(route) && localAddress(get("ip").trim()));
        if (Build.VERSION.SDK_INT >= 37 && local
                && checkSelfPermission(LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
            pending = route;
            new AlertDialog.Builder(this)
                    .setTitle("Yerel ağ erişimi")
                    .setMessage("Aynı ağdaki oyunculara bağlanmak veya oda kurmak için yerel ağ izni gerekiyor.")
                    .setNegativeButton("Vazgeç", (dialog, button) -> pending = null)
                    .setOnCancelListener(dialog -> pending = null)
                    .setPositiveButton("Devam et", (dialog, button) -> {
                        try {
                            requestPermissions(new String[]{LOCAL_NETWORK}, 1);
                        } catch (SecurityException | IllegalArgumentException denied) {
                            pending = null;
                            toast("Yerel ağ izni istenemedi. Uygulama izinlerini kontrol edin.");
                        }
                    }).show();
            return;
        }
        launch(route);
    }

    private void launch(String route) {
        starting = true;
        Intent game = new Intent(this, MainActivity.class);
        Bundle options = new Bundle();
        prefs.getAll().forEach((key, value) -> {
            if (value instanceof String) options.putString(key, (String) value);
        });
        game.putExtra("route", route).putExtra("options", options);
        startActivity(game);
    }

    private static boolean localAddress(String ip) {
        return ip.startsWith("10.") || ip.startsWith("192.168.") || ip.startsWith("169.254.")
                || ip.matches("172[.](1[6-9]|2[0-9]|3[01])[.].*");
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != 1 || pending == null) return;
        String route = pending;
        pending = null;
        if (permissions.length > 0 && LOCAL_NETWORK.equals(permissions[0])
                && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) launch(route);
        else toast("LAN bağlantısı için yerel ağ izni gerekiyor.");
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private String get(String key) { return prefs.getString(key, initial(key)); }
    private int number(String key) { return Integer.parseInt(get(key)); }
    private void put(String key, String value) { prefs.edit().putString(key, value).apply(); }
    private int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }
    private int width() { return Math.max(1, Math.round(content.getWidth() / getResources().getDisplayMetrics().density)); }

    private void render() {
        if (content.getWidth() <= 0) return;
        roomAddress = null;
        content.removeAllViews();
        heading.setText(PAGES[page]);
        for (int i = 0; i < PAGES.length; i++) {
            Button item = pages[i];
            item.setSelected(i == page);
            item.setTextColor(i == page ? EMBER : WHITE);
        }
        switch (page) {
            case 0: lobby(scroll(content)); break;
            case 1: custom(); break;
            case 2: career(scroll(content)); break;
            case 3: online(scroll(content)); break;
            case 4: settings(); break;
        }
    }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private LinearLayout scroll(LinearLayout parent) {
        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(3), 0, dp(3), dp(14));
        LinearLayout box = column();
        scroll.addView(box, MATCH_PARENT, WRAP_CONTENT);
        parent.addView(scroll, parent.getOrientation() == LinearLayout.HORIZONTAL
                ? new LinearLayout.LayoutParams(0, MATCH_PARENT, 1)
                : new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        return box;
    }

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout card = column();
        card.setBackgroundResource(R.drawable.arbede_panel);
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        add(parent, card);
        label(card, title, 16, EMBER).setTypeface(Typeface.DEFAULT_BOLD);
        return card;
    }

    private void add(LinearLayout parent, View child) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.topMargin = dp(6);
        parent.addView(child, lp);
    }

    private TextView label(LinearLayout parent, String title, int size, int color) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(size);
        text.setTextColor(color);
        text.setPadding(0, dp(4), 0, dp(4));
        parent.addView(text, MATCH_PARENT, WRAP_CONTENT);
        return text;
    }

    private Button control(CharSequence title, Runnable action) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setTextSize(14);
        b.setTextColor(WHITE);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(44));
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setBackgroundResource(R.drawable.arbede_choice);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    private Button button(LinearLayout parent, CharSequence title, Runnable action) {
        Button b = control(title, action);
        add(parent, b);
        return b;
    }

    private void play(LinearLayout parent, String title, String route) {
        Button b = button(parent, title, () -> start(route));
        b.setTextColor(0xff15171b);
        b.setTextSize(17);
        b.setTypeface(Typeface.DEFAULT_BOLD, Typeface.BOLD_ITALIC);
        b.setLetterSpacing(0.05f);
        b.setMinHeight(dp(52));
        b.setBackgroundResource(R.drawable.arbede_action);
    }

    private void tabs(LinearLayout parent, String[] names, int active, Consumer<Integer> select) {
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Button b = control(names[i], () -> select.accept(index));
            b.setSelected(i == active);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
            lp.setMargins(dp(2), 0, dp(2), dp(4));
            row.addView(b, lp);
        }
        parent.addView(row, MATCH_PARENT, WRAP_CONTENT);
    }

    private Switch toggle(LinearLayout box, String title, String key) {
        Switch s = new Switch(this);
        s.setMinHeight(dp(48));
        s.setTextColor(WHITE);
        s.setTextSize(15);
        s.setText(title);
        boolean invert = key.equals("bot_nochat");
        s.setChecked((number(key) == 1) != invert);
        s.setOnCheckedChangeListener((v, checked) -> {
            put(key, checked != invert ? "1" : "0");
            if (key.equals("all")) {
                selectMap();
                render();
            }
        });
        box.addView(s, MATCH_PARENT, WRAP_CONTENT);
        return s;
    }

    private void slider(LinearLayout box, String title, String key, int min, int max, int scale) {
        TextView caption = label(box, "", 15, WHITE);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Math.round(Float.parseFloat(get(key)) * scale) - min);
        bar.setContentDescription(title);
        bar.setMinimumHeight(dp(44));
        caption.setText(title + "   /   " + get(key));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar view) {}
            public void onStopTrackingTouch(SeekBar view) {}
            public void onProgressChanged(SeekBar view, int progress, boolean user) {
                int n = min + progress;
                String value = scale == 1 ? Integer.toString(n) : Float.toString((float) n / scale);
                put(key, value);
                caption.setText(title + "   /   " + value);
            }
        });
        box.addView(bar, MATCH_PARENT, WRAP_CONTENT);
    }

    private void chips(LinearLayout box, String title, String key, String values, String labels) {
        label(box, title, 14, SILVER);
        String[] ids = values.split(" ");
        String[] names = labels == null ? ids : labels.split("[|]");
        GridLayout grid = new GridLayout(this);
        int available = page == 1 && wide() ? width() / 3 : width();
        int cell = labels == null ? 56 : 86;
        grid.setColumnCount(Math.min(ids.length, Math.max(1, (available - 34) / cell)));
        for (int i = 0; i < ids.length; i++) {
            String value = ids[i];
            Button b = control(names[i], () -> {
                put(key, value);
                for (int j = 0; j < ids.length; j++) grid.getChildAt(j).setSelected(ids[j].equals(value));
            });
            b.setSelected(value.equals(get(key)));
            if (key.startsWith("color")) {
                int[] colors = {0xff738aff, 0xff55e980, 0xff40ebf0, 0xffff6565, 0xffff65dd, 0xffffdd40, WHITE};
                b.setText("● " + value);
                b.setTextColor(colors[i]);
            }
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.width = 0;
            lp.setMargins(dp(2), dp(2), dp(2), dp(2));
            grid.addView(b, lp);
        }
        box.addView(grid, MATCH_PARENT, WRAP_CONTENT);
    }

    private void field(LinearLayout box, String title, String value, int limit, Consumer<String> change) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(title);
        input.setContentDescription(title);
        input.setTextColor(WHITE);
        input.setTextSize(16);
        input.setText(value);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            public void onTextChanged(CharSequence text, int start, int before, int count) {}
            public void afterTextChanged(Editable text) { change.accept(text.toString()); }
        });
        add(box, input);
    }

    private String matchTitle() {
        return MODES[number("g_gametype")] + "   /   " + get("map");
    }

    private void lobby(LinearLayout box) {
        FrameLayout hero = new FrameLayout(this);
        hero.setBackgroundResource(R.drawable.arbede_hero);
        ImageView stamp = new ImageView(this);
        stamp.setImageResource(R.drawable.icon);
        stamp.setAlpha(0.14f);
        stamp.setRotation(-12);
        hero.addView(stamp, new FrameLayout.LayoutParams(dp(168), dp(168), Gravity.END | Gravity.CENTER_VERTICAL));
        LinearLayout info = column();
        info.setPadding(dp(18), dp(12), dp(18), dp(12));
        label(info, "ARENA   /   " + get("map").toUpperCase(Locale.ROOT), 14, EMBER).setLetterSpacing(0.08f);
        label(info, MODES[number("g_gametype")], 27, WHITE).setTypeface(Typeface.DEFAULT_BOLD, Typeface.BOLD_ITALIC);
        label(info, get("bots") + " bot   •   " + SKILLS[number("g_spSkill") - 1]
                + "   •   " + (number("score") == 0 ? "Skor sınırsız" : get("score") + " puan")
                + "   •   " + (number("timelimit") == 0 ? "Süresiz" : get("timelimit") + " dk"), 15, WHITE);
        List<String> rules = new ArrayList<>();
        if (number("g_instantgib") == 1) rules.add("Tek mermi");
        if (number("g_rockets") == 1) rules.add("Sadece roket");
        if (!get("g_vampire").equals("0")) rules.add("Vampir × " + get("g_vampire"));
        if (number("g_regen") > 0) rules.add("Can +" + get("g_regen"));
        if (number("g_gravity") != 800) rules.add(number("g_gravity") < 800 ? "Ay çekimi" : "Yüksek yerçekimi");
        if (number("g_speed") == 440) rules.add("Hızlı oyun");
        if (number("g_friendlyFire") == 1) rules.add("Dost ateşi");
        if (number("bot_nochat") == 1) rules.add("Sessiz botlar");
        label(info, rules.isEmpty() ? "Standart kurallar" : android.text.TextUtils.join("   •   ", rules), 14, SILVER);
        hero.addView(info, MATCH_PARENT, WRAP_CONTENT);
        add(box, hero);
        play(box, "ARBEDEYE GİR", MATCH);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(width() >= 410 ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        add(box, row);
        button(row, "Klasik Menü", () -> start(CLASSIC));
        button(row, "Dokunmatik / SDL Ayarları", () -> start(SDL));
        if (row.getOrientation() == LinearLayout.HORIZONTAL) {
            for (int i = 0; i < 2; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, i + 2);
                lp.setMargins(dp(2), 0, dp(2), 0);
                row.getChildAt(i).setLayoutParams(lp);
            }
        }
        button(box, "Kontrol Ayarları / HUD Düzenleyici", () ->
                startActivity(new Intent(this, ControlActivity.class)));
        label(box, "İlk maçtan önce eksik oyun verileri otomatik indirilir.", 13, SILVER);
    }

    private boolean wide() { return width() >= 690; }

    private void custom() {
        LinearLayout surface = column();
        content.addView(surface, MATCH_PARENT, MATCH_PARENT);
        if (!wide()) {
            tabs(surface, new String[]{"Mod", "Harita", "Kurallar"}, panel, index -> {
                panel = index;
                render();
            });
        }
        LinearLayout columns = new LinearLayout(this);
        surface.addView(columns, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        Button launch = control("", () -> start(MATCH));
        launch.setBackgroundResource(R.drawable.arbede_action);
        launch.setTextColor(0xff111317);
        launch.setTypeface(Typeface.DEFAULT_BOLD);
        launch.setText("OYNA   /   " + matchTitle());
        add(surface, launch);
        if (wide() || panel == 0) {
            LinearLayout modes = scroll(columns);
            for (int i = 0; i < MODES.length; i++) {
                if (i == 2) continue;
                int mode = i;
                SpannableString summary = new SpannableString(MODES[i] + "\n" + DESCRIPTIONS[i]);
                int end = MODES[i].length();
                summary.setSpan(new StyleSpan(Typeface.BOLD), 0, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                summary.setSpan(new RelativeSizeSpan(0.9f), end, summary.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                summary.setSpan(new ForegroundColorSpan(SILVER), end, summary.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                Button b = button(modes, summary, () -> {
                    put("g_gametype", Integer.toString(mode));
                    if (mode == 1 && number("bots") > 1) put("bots", "1");
                    query = "";
                    selectMap();
                    panel = 1;
                    render();
                });
                b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                b.setSelected(mode == number("g_gametype"));
                if (b.isSelected()) b.setTextColor(EMBER);
            }
        }
        if (wide() || panel == 1) {
            LinearLayout maps = scroll(columns);
            LinearLayout results = column();
            field(maps, "Harita ara", query, 48, value -> {
                query = value;
                mapButtons(results, launch);
            });
            toggle(maps, "Tüm Haritaları Göster", "all");
            maps.addView(results, MATCH_PARENT, WRAP_CONTENT);
            mapButtons(results, launch);
        }
        if (wide() || panel == 2) rules(scroll(columns));
    }

    private boolean allowed(String id) {
        return number("all") == 1 || catalog.supports(id, number("g_gametype"));
    }

    private void normalizeSelection() {
        selectMap();
        if (!catalog.models.contains(get("model"))) put("model", catalog.models.iterator().next());
    }

    private boolean selectMap() {
        if (catalog.maps.containsKey(get("map")) && allowed(get("map"))) return true;
        for (String id : catalog.maps.keySet()) {
            if (allowed(id)) {
                put("map", id);
                return true;
            }
        }
        return false;
    }

    private void mapButtons(LinearLayout box, Button launch) {
        box.removeAllViews();
        for (String id : catalog.maps.keySet()) {
            if (!allowed(id) || !id.contains(query.trim().toLowerCase(Locale.ROOT))) continue;
            Button b = button(box, id, () -> {
                put("map", id);
                launch.setText("OYNA   /   " + matchTitle());
                for (int j = 0; j < box.getChildCount(); j++) {
                    TextView item = (TextView) box.getChildAt(j);
                    item.setSelected(id.contentEquals(item.getText()));
                }
            });
            b.setSelected(id.equals(get("map")));
        }
        if (box.getChildCount() == 0) label(box, "Eşleşen harita yok.", 14, SILVER);
    }

    private void skill(LinearLayout box) {
        chips(box, "Zorluk", "g_spSkill", "1 2 3 4 5", "Acemi|Normal|Sert|Usta|Kâbus");
    }

    private void rules(LinearLayout parent) {
        LinearLayout box = card(parent, "Maç ayarları");
        slider(box, "Bot sayısı", "bots", 0, number("g_gametype") == 1 ? 1 : 15, 1);
        skill(box);
        chips(box, "Skor / raunt limiti", "score", "10 15 25 50 0", "10|15|25|50|Sınırsız");
        chips(box, "Süre limiti (dk)", "timelimit", "5 10 15 20 0", "5|10|15|20|Sınırsız");
        box = card(parent, "Arena kuralları");
        // Both rules replace the entire weapon inventory in ClientSpawn.
        Switch rail = toggle(box, "Tek Mermi", "g_instantgib");
        Switch rocket = toggle(box, "Sadece Roket", "g_rockets");
        rail.setOnCheckedChangeListener((v, on) -> {
            put("g_instantgib", on ? "1" : "0");
            if (on) rocket.setChecked(false);
        });
        rocket.setOnCheckedChangeListener((v, on) -> {
            put("g_rockets", on ? "1" : "0");
            if (on) rail.setChecked(false);
        });
        chips(box, "Vampir modu", "g_vampire", "0 0.25 0.5 1.0", "Kapalı|Hafif|Orta|Tam");
        chips(box, "Can yenileme", "g_regen", "0 5 10", "Kapalı|Yavaş|Hızlı");
        chips(box, "Yerçekimi", "g_gravity", "800 350 1200", "Normal|Ay|Ağır");
        chips(box, "Oyun hızı", "g_speed", "320 440", "Normal|Hızlı");
        toggle(box, "Dost ateşi", "g_friendlyFire");
        toggle(box, "Bot sohbeti", "bot_nochat");
    }

    private void career(LinearLayout parent) {
        LinearLayout box = card(parent, "Tek oyunculu turnuva");
        label(box, "Kademeleri sırayla tamamla. Kazandığın maçlar yeni arenaların kilidini açar.", 16, WHITE);
        skill(box);
        play(box, "KARİYERE BAŞLA", CAREER);
    }

    private String wifi() {
        try {
            ConnectivityManager service = getSystemService(ConnectivityManager.class);
            if (service != null) return wifiAddress(service);
        } catch (SecurityException denied) {
            // Restoring the LAN page must also work without network access.
        }
        return "Yerel ağ bilgisine erişilemiyor";
    }

    private String wifiAddress(ConnectivityManager service) {
        for (Network network : service.getAllNetworks()) {
            NetworkCapabilities caps = service.getNetworkCapabilities(network);
            if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
            LinkProperties properties = service.getLinkProperties(network);
            if (properties == null) continue;
            for (LinkAddress link : properties.getLinkAddresses()) {
                if (link.getAddress() instanceof Inet4Address)
                    return link.getAddress().getHostAddress() + ":27960";
            }
        }
        return "Wi-Fi bağlantısı bulunamadı";
    }

    private void online(LinearLayout parent) {
        LinearLayout box = card(parent, "Aynı Wi-Fi’dan oda kur");
        roomAddress = label(box, wifi(), 20, WHITE);
        roomAddress.setTextIsSelectable(true);
        label(box, matchTitle() + "\nMod ve haritayı Özel Maç bölümünden değiştirebilirsin.", 14, SILVER);
        label(box, "Oda adı", 14, WHITE);
        field(box, "Oda adı", get("sv_hostname"), 30, s -> put("sv_hostname", s));
        slider(box, "Maksimum oyuncu", "sv_maxclients", 2, 16, 1);
        label(box, "Bir yer arkadaşın için boş kalır. Oyuncular katıldıkça bot sayısı azalır.", 14, SILVER);
        play(box, "ODA KUR", LAN);
        box = card(parent, "IP ile odaya katıl");
        field(box, "192.168.1.5:27960", get("ip"), 21, s -> put("ip", s));
        button(box, "Odaya Katıl", () -> start(JOIN));
        button(box, "Online Sunucular", () -> start(SERVERS));
        box = card(parent, "Ağ ayarları");
        toggle(box, "Sunucudan harita indir", "cl_allowDownload");
        toggle(box, "Ping dengeleme / Delag", "cg_delag");
    }

    private void settings() {
        LinearLayout surface = column();
        content.addView(surface, MATCH_PARENT, MATCH_PARENT);
        tabs(surface, TABS, tab, index -> {
            tab = index;
            prefs.edit().putInt("tab", tab).apply();
            render();
        });
        LinearLayout body = scroll(surface);
        switch (tab) {
            case 0:
                LinearLayout profile = card(body, "Profil & Karakter");
                label(profile, "Oyuncu adı", 14, WHITE);
                field(profile, "Oyuncu adı", get("name"), 20, s -> put("name", s));
                button(profile, "Karakter   /   " + get("model"), () -> {
                    String[] models = catalog.models.toArray(new String[0]);
                    new AlertDialog.Builder(this).setTitle("Karakter seç").setItems(models, (d, i) -> {
                        put("model", models[i]);
                        render();
                    }).show();
                });
                for (int i = 1; i <= 2; i++)
                    chips(profile, "Işın rengi " + i, "color" + i, "1 2 3 4 5 6 7", null);
                toggle(profile, "Tek tip düşman modeli", "cg_forcemodel");
                break;
            case 1:
                LinearLayout graphics = card(body, "Görüntü & Performans");
                chips(graphics, "Hedef FPS", "com_maxfps", "60 90 120", null);
                slider(graphics, "Görüş açısı", "cg_fov", 80, 120, 1);
                slider(graphics, "Parlaklık / Gama", "r_gamma", 10, 20, 10);
                chips(graphics, "Doku kalitesi", "r_picmip", "0 1 2", "Yüksek|Orta|Performans");
                toggle(graphics, "Dinamik ışıklar", "r_dynamiclight");
                toggle(graphics, "Hızlı gökyüzü", "r_fastsky");
                break;
            case 2:
                LinearLayout hud = card(body, "Oynanış & HUD");
                slider(hud, "Fare hassasiyeti", "sensitivity", 1, 200, 10);
                toggle(hud, "Otomatik silah değiştir", "cg_autoswitch");
                chips(hud, "Vuruş sesi", "cg_hitBeep", "0 1 2", "Kapalı|Sabit|Hasara göre");
                toggle(hud, "Silahı göster", "cg_drawGun");
                chips(hud, "Nişangâh şekli", "cg_drawCrosshair", "1 2 3 4 5 6 7 8 9 10", null);
                slider(hud, "Nişangâh boyutu", "cg_crosshairSize", 16, 40, 1);
                toggle(hud, "Nişangâh can rengi", "cg_crosshairHealth");
                toggle(hud, "FPS sayacı", "cg_drawFPS");
                toggle(hud, "Maç süresi", "cg_drawTimer");
                toggle(hud, "Hız sayacı", "cg_drawSpeed");
                toggle(hud, "Basit 2D eşyalar", "cg_simpleItems");
                toggle(hud, "Kan ve efektler", "cg_blood");
                break;
            case 3:
                LinearLayout audio = card(body, "Ses & Sistem");
                slider(audio, "Efekt sesi", "s_volume", 0, 10, 10);
                slider(audio, "Müzik sesi", "s_musicvolume", 0, 10, 10);
                button(audio, "Dokunmatik / SDL Ayarlarını Aç", () -> start(SDL));
                button(audio, "Varsayılan Ayarlara Sıfırla", () -> new AlertDialog.Builder(this)
                        .setMessage("Başlatıcıdaki profil, maç ve diğer tercihler sıfırlansın mı?")
                        .setNegativeButton("İptal", null).setPositiveButton("Sıfırla", (dialog, which) -> {
                            prefs.edit().clear().apply();
                            query = "";
                            page = tab = panel = 0;
                            normalizeSelection();
                            render();
                        }).show());
                LinearLayout about = card(body, "Hakkında & Lisans");
                label(about, "Arbede " + version() + "   /   OpenArena 0.8.8", 17, WHITE);
                label(about, "Oyun kodu GNU GPLv2 açık kaynak lisansı kapsamındadır.\n"
                        + "Emeği geçenler\nid Software, ioquake3, OpenArena, Sergii Pylypenko / pelya", 14, SILVER);
                break;
        }
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }
}
