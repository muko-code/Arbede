package com.mukocode.arbede;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/** Kept above the SDL surface until the first usable UI or gameplay frame. */
final class StartupView extends LinearLayout {
    final TextView status;

    StartupView(MainActivity activity) {
        super(activity);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setClickable(true);
        setBackgroundColor(0xff121418);
        float dp = getResources().getDisplayMetrics().density;
        int side = Math.round(Math.min(146 * dp, getResources().getDisplayMetrics().heightPixels * .4f));
        ImageView logo = new ImageView(activity);
        logo.setImageResource(R.drawable.icon);
        addView(logo, side, side);
        ProgressBar progress = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setIndeterminateTintList(ColorStateList.valueOf(0xffe88a2e));
        LayoutParams line = new LayoutParams(Math.round(220 * dp), Math.round(8 * dp));
        line.topMargin = Math.round(20 * dp);
        addView(progress, line);
        status = new TextView(activity);
        status.setGravity(Gravity.CENTER);
        status.setTextColor(0xffc8cfd8);
        status.setTextSize(12);
        status.setMaxLines(2);
        status.setPadding(side / 2, Math.round(10 * dp), side / 2, 0);
        addView(status);
    }

    void afterCrashReport(Runnable start) {
        CrashReport report = CrashReport.install(getContext().getFilesDir());
        String trace = report.read();
        if (trace == null) {
            start.run();
            return;
        }
        android.content.res.Resources res = ArbedeLocale.resources(getContext());
        AlertDialog dialog = new AlertDialog.Builder(getContext())
                .setTitle(res.getString(R.string.menu_crash)).setMessage(trace).setCancelable(false)
                .setNeutralButton(res.getString(R.string.menu_copy), null)
                .setPositiveButton(res.getString(R.string.menu_continue), (d, which) -> {
                    report.clear();
                    start.run();
                }).show();
        TextView message = dialog.findViewById(android.R.id.message);
        if (message != null) message.setTextIsSelectable(true);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            int result = R.string.menu_copy_error;
            try {
                ClipboardManager clipboard = getContext().getSystemService(ClipboardManager.class);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText(res.getString(R.string.menu_brand), trace));
                    result = R.string.menu_copied;
                }
            } catch (SecurityException denied) {
                // The report remains selectable.
            }
            Toast.makeText(getContext(), res.getString(result), Toast.LENGTH_SHORT).show();
        });
    }
}
