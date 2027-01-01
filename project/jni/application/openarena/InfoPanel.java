package com.mukocode.arbede;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.MenuState.*;

/** Scrollable TR/EN Career Card and About / Licenses panels sharing the anthracite-amber language. */
final class InfoPanel extends TacticalPanel {
    InfoPanel(MainActivity host, TouchOverlay touch, MenuState state, Runnable close) {
        super(host, touch, state, close);
    }

    @Override void display() {
        reloadLocale();
        if (state.panel == ABOUT) showAbout();
        else showCareer();
    }

    private void showCareer() {
        SharedPreferences prefs = getContext().getSharedPreferences(CareerStats.PREFS, 0);
        CareerStats stats = CareerStats.load(prefs);

        LinearLayout root = shell(R.string.arb_career_heading, extras -> {
            pillButton(extras, text(R.string.arb_about_heading), false, true, () -> {
                state.panel = ABOUT;
                display();
            });
            pillButton(extras, text(R.string.arb_career_reset), false, true, () -> confirmReset(prefs));
        }, topRight -> actionButton(topRight, text(R.string.arb_github_open), () -> openUrl(CareerStats.GITHUB_URL)));

        divider(root);

        ScrollView scroll = new ScrollView(getContext());
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout body = column();
        body.setPadding(dp(18), dp(12), dp(18), dp(18));
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);

        TextView subtitle = new TextView(getContext());
        subtitle.setText(text(R.string.arb_career_subtitle));
        subtitle.setTextColor(SILVER);
        subtitle.setTextSize(12.5f);
        subtitle.setPadding(dp(2), 0, dp(2), dp(10));
        body.addView(subtitle, MATCH_PARENT, WRAP_CONTENT);

        addMetricRow(body,
                text(R.string.arb_career_matches), Integer.toString(stats.matches),
                text(R.string.arb_career_wins), Integer.toString(stats.wins),
                text(R.string.arb_career_winrate), text(R.string.arb_percent, stats.winRatePercent()));

        addMetricRow(body,
                text(R.string.arb_career_score), Integer.toString(stats.score),
                text(R.string.arb_career_deaths), Integer.toString(stats.deaths),
                text(R.string.arb_career_kd), stats.kdText());

        addMetricRow(body,
                text(R.string.arb_career_best), Integer.toString(stats.bestScore),
                null, null, null, null);

        if (stats.matches == 0) {
            LinearLayout noteCard = column();
            noteCard.setBackground(new GlassDrawable(8));
            noteCard.setPadding(dp(14), dp(10), dp(14), dp(10));
            TextView note = new TextView(getContext());
            note.setText(text(R.string.arb_career_empty));
            note.setTextColor(MUTED);
            note.setTextSize(12.5f);
            noteCard.addView(note, MATCH_PARENT, WRAP_CONTENT);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            nlp.topMargin = dp(4);
            body.addView(noteCard, nlp);
        }
    }

    private void addMetricRow(LinearLayout parent,
                              String l1, String v1,
                              String l2, String v2,
                              String l3, String v3) {
        LinearLayout line = row();
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        rlp.bottomMargin = dp(8);
        parent.addView(line, rlp);

        addMetricCard(line, l1, v1, l2 != null);
        if (l2 != null) addMetricCard(line, l2, v2, l3 != null);
        if (l3 != null) addMetricCard(line, l3, v3, false);
    }

    private void addMetricCard(LinearLayout parent, String label, String value, boolean rightGap) {
        LinearLayout card = column();
        card.setBackground(new GlassDrawable(8));
        card.setPadding(dp(14), dp(10), dp(14), dp(10));

        TextView cap = new TextView(getContext());
        cap.setText(label);
        cap.setTextColor(MUTED);
        cap.setTextSize(11);
        cap.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setLetterSpacing(0.04f);
        card.addView(cap, MATCH_PARENT, WRAP_CONTENT);

        TextView val = new TextView(getContext());
        val.setText(value);
        val.setTextColor(AMBER);
        val.setTextSize(22);
        val.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        val.setPadding(0, dp(2), 0, 0);
        card.addView(val, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        if (rightGap) lp.rightMargin = dp(8);
        parent.addView(card, lp);
    }

    private void confirmReset(SharedPreferences prefs) {
        new AlertDialog.Builder(getContext())
                .setTitle(text(R.string.arb_career_reset))
                .setMessage(text(R.string.arb_career_reset_confirm))
                .setPositiveButton(text(R.string.arb_career_reset), (d, which) -> {
                    CareerStats.reset(prefs);
                    touch.menu.refreshStats();
                    message(R.string.arb_career_reset_done);
                    display();
                })
                .setNegativeButton(text(R.string.arb_cancel), null)
                .show();
    }

    private void showAbout() {
        LinearLayout root = shell(R.string.arb_about_heading, extras ->
                        pillButton(extras, text(R.string.arb_career_heading), false, true, () -> {
                            state.panel = CAREER;
                            display();
                        }),
                topRight -> actionButton(topRight, text(R.string.arb_github_open), () -> openUrl(CareerStats.GITHUB_URL)));

        divider(root);

        ScrollView scroll = new ScrollView(getContext());
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout body = column();
        body.setPadding(dp(18), dp(10), dp(18), dp(18));
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);

        addInfoCard(body, R.string.arb_about_notice_title, R.string.arb_about_notice_body, null);
        addInfoCard(body, R.string.arb_about_gpl_title, R.string.arb_about_gpl_body, null);
        addInfoCard(body, R.string.arb_about_libs_title, R.string.arb_about_libs_body, null);
        addInfoCard(body, R.string.arb_about_icon_title, R.string.arb_about_icon_body, null);
        addInfoCard(body, R.string.arb_about_source_title, R.string.arb_about_source_body,
                () -> openUrl(CareerStats.GITHUB_URL));
    }

    private void addInfoCard(LinearLayout parent, int titleRes, int bodyRes, Runnable onClick) {
        LinearLayout card = column();
        card.setBackground(new GlassDrawable(8));
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (onClick != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(v -> onClick.run());
        }

        LinearLayout header = row();
        TextView title = new TextView(getContext());
        title.setText(text(titleRes));
        title.setTextColor(AMBER);
        title.setTextSize(11.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.05f);
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        if (onClick != null) {
            TextView linkTag = new TextView(getContext());
            linkTag.setText("↗");
            linkTag.setTextColor(AMBER);
            linkTag.setTextSize(14);
            linkTag.setGravity(Gravity.END);
            header.addView(linkTag, WRAP_CONTENT, WRAP_CONTENT);
        }
        card.addView(header, MATCH_PARENT, WRAP_CONTENT);

        TextView textView = new TextView(getContext());
        textView.setText(text(bodyRes));
        textView.setTextColor(onClick != null ? TEXT : SILVER);
        textView.setTextSize(12.5f);
        textView.setLineSpacing(dp(2), 1.0f);
        textView.setPadding(0, dp(4), 0, 0);
        card.addView(textView, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        parent.addView(card, lp);
    }
}
