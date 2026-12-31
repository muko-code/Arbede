package com.mukocode.arbede;

import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.MenuState.*;

final class RoomPanel extends TacticalPanel {
    private ArenaCatalog catalog;
    private final Room room = new Room();
    private int scanId;

    RoomPanel(MainActivity host, TouchOverlay touch, MenuState state, Runnable close) {
        super(host, touch, state, close);
    }

    @Override void display() {
        scanId++;
        if (state.panel == MULTI) network();
        else {
            boolean lan = state.panel == HOST;
            LinearLayout body = page(lan ? R.string.arb_host : R.string.arb_room);
            if (catalog != null) setup(body, lan);
            else {
                TextView wait = title(body, text(R.string.arb_reading_maps));
                catalog(result -> {
                    catalog = result;
                    if (body.getParent() != chrome) return;
                    body.removeView(wait);
                    setup(body, lan);
                });
            }
        }
    }

    private void setup(LinearLayout body, boolean lan) {
        LinearLayout content = row();
        body.addView(content, MATCH_PARENT, MATCH_PARENT);
        LinearLayout main = column();
        content.addView(main, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1.7f));
        MapShelf shelf = new MapShelf(this, catalog, room);
        GridView grid = new GridView(getContext());
        grid.setNumColumns(ArenaCatalog.COLUMNS);
        grid.setHorizontalSpacing(dp(5));
        grid.setVerticalSpacing(dp(5));
        grid.setAdapter(shelf);
        grid.setOnItemClickListener((p, v, index, id) -> {
            room.map = shelf.getItem(index);
            shelf.notifyDataSetChanged();
        });
        choice(main, R.string.arb_filter, labels(R.array.arb_filters), 0, i -> {
            shelf.filter(i == 0 ? -1 : Room.MODES[i - 1]);
            grid.setSelection(0);
        });
        TextView empty = title(main, text(R.string.arb_no_maps));
        grid.setEmptyView(empty);
        main.addView(grid, MATCH_PARENT, MATCH_PARENT);
        LinearLayout side = column();
        content.addView(side, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
        ScrollView scroll = new ScrollView(getContext());
        side.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout rules = column();
        scroll.addView(rules);
        EditText name = lan ? field(rules, R.string.arb_hostname, text(R.string.arb_default_room)) : null;
        int mode = 0;
        while (Room.MODES[mode] != room.mode) mode++;
        choice(rules, R.string.arb_mode, labels(R.array.arb_modes), mode, i -> room.mode = Room.MODES[i]);
        String[] counts = new String[13];
        for (int i = 0; i < counts.length; i++) counts[i] = Integer.toString(i);
        choice(rules, R.string.arb_bots, counts, room.bots, i -> room.bots = i);
        choice(rules, R.string.arb_skill, labels(R.array.arb_skills), room.skill - 1, i -> room.skill = i + 1);
        int[] limits = getResources().getIntArray(R.array.arb_limits);
        String[] options = new String[limits.length];
        options[0] = text(R.string.arb_unlimited);
        for (int i = 1; i < limits.length; i++) options[i] = Integer.toString(limits[i]);
        choice(rules, R.string.arb_score, options, index(limits, room.score), i -> room.score = limits[i]);
        choice(rules, R.string.arb_minutes, options, index(limits, room.minutes), i -> room.minutes = limits[i]);
        button(side, text(R.string.arb_start_match), () -> {
            if (room.map == null) { message(R.string.arb_no_maps); return; }
            if (lan && !allowed()) { message(R.string.arb_no_permission); return; }
            try {
                launch(room.start(name == null ? null : name.getText().toString()));
            } catch (IllegalArgumentException invalid) {
                message(R.string.arb_invalid_name);
            }
        }).setSelected(true);
    }

    private static int index(int[] values, int selected) {
        for (int i = 0; i < values.length; i++) if (values[i] == selected) return i;
        return 0;
    }

    private boolean allowed() {
        return Build.VERSION.SDK_INT < 37 ||
                getContext().checkSelfPermission(ArenaMenu.LAN) == PackageManager.PERMISSION_GRANTED;
    }

    private void launch(String cmd) {
        if (touch.send(START, cmd) != 0) close.run();
        else message(R.string.arb_engine_busy);
    }

    private void join(String target) {
        try {
            launch(Room.connect(target, allowed()));
        } catch (SecurityException denied) {
            message(R.string.arb_no_permission);
        } catch (IllegalArgumentException invalid) {
            message(R.string.arb_invalid_ip);
        }
    }

    private void network() {
        LinearLayout content = row();
        page(R.string.menu_multi).addView(content, MATCH_PARENT, MATCH_PARENT);
        LinearLayout left = scroll(content, 1.3f);
        LinearLayout right = scroll(content, 1);
        title(left, text(R.string.arb_lan));
        LinearLayout rooms = column();
        if (allowed()) {
            button(left, text(R.string.arb_refresh), () -> scan(rooms));
            left.addView(rooms, MATCH_PARENT, WRAP_CONTENT);
            scan(rooms);
        } else title(left, text(R.string.arb_no_permission));
        EditText address = field(right, R.string.arb_address, "");
        address.setHint(R.string.arb_address_hint);
        button(right, text(R.string.arb_connect), () -> join(address.getText().toString()));
        if (allowed()) button(right, text(R.string.arb_host), () -> {
            state.open(HOST);
            display();
        }).setSelected(true);
    }

    private void scan(LinearLayout rooms) {
        if (!allowed()) { message(R.string.arb_no_permission); return; }
        int id = ++scanId;
        rooms.removeAllViews();
        title(rooms, text(R.string.arb_scanning));
        if (touch.send(SCAN, null) == 0) { message(R.string.arb_engine_busy); return; }
        postDelayed(() -> {
            if (id != scanId || !isAttachedToWindow() || !allowed()) return;
            request(SERVERS, null, servers -> {
                if (id != scanId) return;
                rooms.removeAllViews();
                for (String entry : servers.split("\n")) {
                    String[] parts = entry.split("\t", -1);
                    if (parts.length != 3) continue;
                    String label = parts[1].replaceAll("\\^[0-9]", "") + "  ·  " + parts[2];
                    button(rooms, label + "\n" + parts[0] + "   " + text(R.string.arb_join), () -> join(parts[0]));
                }
                if (rooms.getChildCount() == 0) title(rooms, text(R.string.arb_no_servers));
            });
        }, 1600);
    }
}
