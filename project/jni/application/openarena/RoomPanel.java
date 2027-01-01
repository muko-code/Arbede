package com.mukocode.arbede;

import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static android.view.ViewGroup.LayoutParams.*;
import static com.mukocode.arbede.MenuState.*;

final class RoomPanel extends TacticalPanel {
    private static final int[] FILTER_MODES = {-1, 0, 3, 4};

    private ArenaCatalog catalog;
    private ArenaCatalog.TierProgress progress;
    private ArenaCatalog.TierArena selectedTier;
    private final Room classicRoom = new Room();
    private final Room creativeRoom = new Room();
    private final Room hostRoom = new Room();
    private String hostName;
    private EditText addressField, hostNameField;
    private int scanId;

    private boolean creativeMode;
    private int normalTab;      // 0 = Turnuva (Aşamalar), 1 = Klasik Modlar
    private int classicSubTab;  // 0 = Harita Seçimi, 1 = Maç Ayarları
    private int creativeTab;    // 0 = Harita Seçimi, 1 = Yaratıcı Ayarlar
    private int multiTab;       // 0 = LAN, 1 = Doğrudan Bağlan, 2 = Oda Kur
    private int hostSubTab;     // 0 = Harita Seçimi, 1 = Oda Ayarları
    private int filterIndex;
    private int tierSkill = 2;

    RoomPanel(MainActivity host, TouchOverlay touch, MenuState state, Runnable close) {
        super(host, touch, state, close);
        creativeRoom.bots = 0;
        creativeRoom.score = 0;
        creativeRoom.minutes = 0;
        hostName = text(R.string.arb_default_room);
        if (state.panel == HOST) multiTab = 2;
    }

    @Override void display() {
        scanId++;
        if (state.panel == MULTI || state.panel == HOST) showMultiplayer();
        else showSinglePlayer();
    }

    private void showSinglePlayer() {
        LinearLayout root = shell(R.string.menu_single, extras -> {
            pillButton(extras, text(R.string.arb_normal_mode), !creativeMode, false, () -> {
                if (!creativeMode) return;
                creativeMode = false;
                display();
            });
            pillButton(extras, text(R.string.arb_room), creativeMode, false, () -> {
                if (creativeMode) return;
                creativeMode = true;
                display();
            });
        });

        LinearLayout tabBar = row();
        tabBar.setPadding(dp(16), dp(2), dp(16), 0);
        root.addView(tabBar, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout leftTabs = row();
        tabBar.addView(leftTabs, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        LinearLayout rightControls = row();
        tabBar.addView(rightControls, WRAP_CONTENT, WRAP_CONTENT);

        if (creativeMode) {
            tabButton(leftTabs, text(R.string.arb_tab_maps), creativeTab == 0, () -> {
                if (creativeTab == 0) return;
                creativeTab = 0;
                display();
            });
            tabButton(leftTabs, text(R.string.arb_tab_creative_settings), creativeTab == 1, () -> {
                if (creativeTab == 1) return;
                creativeTab = 1;
                display();
            });
        } else {
            tabButton(leftTabs, text(R.string.arb_tab_tiers), normalTab == 0, () -> {
                if (normalTab == 0) return;
                normalTab = 0;
                display();
            });
            tabButton(leftTabs, text(R.string.arb_tab_classic), normalTab == 1, () -> {
                if (normalTab == 1) return;
                normalTab = 1;
                display();
            });
            if (normalTab == 0) {
                String[] skills = labels(R.array.arb_skills);
                pillButton(rightControls, skills[tierSkill - 1], true, true, () -> {
                    tierSkill = (tierSkill % 5) + 1;
                    display();
                });
                pillButton(rightControls, text(R.string.arb_reset_progress), false, true, this::confirmReset);
            } else {
                pillButton(rightControls, text(R.string.arb_tab_maps), classicSubTab == 0, true, () -> {
                    if (classicSubTab == 0) return;
                    classicSubTab = 0;
                    display();
                });
                pillButton(rightControls, text(R.string.arb_tab_match_settings), classicSubTab == 1, true, () -> {
                    if (classicSubTab == 1) return;
                    classicSubTab = 1;
                    display();
                });
            }
        }
        divider(root);

        LinearLayout content = column();
        root.addView(content, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        Dock dock = addDock(root, "", text(R.string.arb_start_match), this::startSinglePlayer);

        if (catalog == null) {
            mutedNote(content, text(R.string.arb_reading_maps)).setPadding(dp(18), dp(20), dp(18), dp(12));
            catalog(result -> {
                catalog = result;
                if (root.getParent() == chrome) display();
            });
            return;
        }

        if (creativeMode) {
            if (creativeTab == 0) {
                addFilterPills(rightControls, mode -> {
                    creativeRoom.map = null;
                    display();
                });
                addMapGrid(content, creativeRoom, dock);
            } else {
                addCreativeSettings(content, dock);
            }
            dock.summary.setText(creativeSummary());
        } else if (normalTab == 0) {
            if (progress == null) {
                mutedNote(content, text(R.string.arb_reading_settings)).setPadding(dp(18), dp(20), dp(18), dp(12));
                request(READ, ArenaCatalog.TierProgress.SCORE_KEYS, snapshot -> {
                    progress = new ArenaCatalog.TierProgress(snapshot);
                    tierSkill = progress.skill;
                    if (root.getParent() == chrome) display();
                });
            } else {
                addTierGrid(content, dock);
                dock.summary.setText(tierSummary());
            }
        } else {
            if (classicSubTab == 0) {
                LinearLayout filterRow = row();
                filterRow.setPadding(dp(16), dp(8), dp(16), dp(2));
                content.addView(filterRow, MATCH_PARENT, WRAP_CONTENT);
                addFilterPills(filterRow, mode -> {
                    classicRoom.map = null;
                    display();
                });
                addMapGrid(content, classicRoom, dock);
            } else {
                addClassicSettings(content, classicRoom, false, dock);
            }
            dock.summary.setText(classicSummary(classicRoom, false));
        }
    }

    private void showMultiplayer() {
        LinearLayout root = shell(R.string.menu_multi, null);

        LinearLayout tabBar = row();
        tabBar.setPadding(dp(16), dp(2), dp(16), 0);
        root.addView(tabBar, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout leftTabs = row();
        tabBar.addView(leftTabs, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        LinearLayout rightControls = row();
        tabBar.addView(rightControls, WRAP_CONTENT, WRAP_CONTENT);

        Runnable captureHostName = () -> {
            if (hostNameField != null) hostName = hostNameField.getText().toString();
        };

        tabButton(leftTabs, text(R.string.arb_tab_lan), multiTab == 0, () -> {
            if (multiTab == 0) return;
            captureHostName.run();
            multiTab = 0;
            display();
        });
        tabButton(leftTabs, text(R.string.arb_tab_direct), multiTab == 1, () -> {
            if (multiTab == 1) return;
            captureHostName.run();
            multiTab = 1;
            display();
        });
        tabButton(leftTabs, text(R.string.arb_tab_host), multiTab == 2, () -> {
            if (multiTab == 2) return;
            captureHostName.run();
            multiTab = 2;
            display();
        });
        divider(root);

        LinearLayout content = column();
        root.addView(content, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

        if (multiTab == 0) {
            LinearLayout list = scrollBody(content);
            if (allowed()) {
                LinearLayout rooms = column();
                pillButton(rightControls, text(R.string.arb_refresh), false, true, () -> scan(rooms));
                list.addView(rooms, MATCH_PARENT, WRAP_CONTENT);
                scan(rooms);
            } else {
                mutedNote(list, text(R.string.arb_no_permission));
            }
        } else if (multiTab == 1) {
            LinearLayout form = scrollBody(content);
            form.setPadding(dp(20), dp(16), dp(20), dp(16));
            addressField = field(form, R.string.arb_address,
                    addressField == null ? "" : addressField.getText().toString());
            addressField.setHint(R.string.arb_address_hint);
            if (!allowed()) mutedNote(form, text(R.string.arb_no_permission));
            addDock(root, text(R.string.arb_address_hint), text(R.string.arb_connect),
                    () -> join(addressField.getText().toString()));
        } else {
            pillButton(rightControls, text(R.string.arb_tab_maps), hostSubTab == 0, true, () -> {
                if (hostSubTab == 0) return;
                captureHostName.run();
                hostSubTab = 0;
                display();
            });
            pillButton(rightControls, text(R.string.arb_tab_room_settings), hostSubTab == 1, true, () -> {
                if (hostSubTab == 1) return;
                captureHostName.run();
                hostSubTab = 1;
                display();
            });
            Dock dock = addDock(root, "", text(R.string.arb_start_host), this::startHost);
            if (!allowed()) {
                mutedNote(content, text(R.string.arb_no_permission)).setPadding(dp(18), dp(20), dp(18), dp(12));
                dock.action.setEnabled(false);
                dock.action.setAlpha(0.45f);
                return;
            }
            if (catalog == null) {
                mutedNote(content, text(R.string.arb_reading_maps)).setPadding(dp(18), dp(20), dp(18), dp(12));
                catalog(result -> {
                    catalog = result;
                    if (root.getParent() == chrome) display();
                });
                return;
            }
            if (hostSubTab == 0) {
                LinearLayout filterRow = row();
                filterRow.setPadding(dp(16), dp(8), dp(16), dp(2));
                content.addView(filterRow, MATCH_PARENT, WRAP_CONTENT);
                addFilterPills(filterRow, mode -> {
                    hostRoom.map = null;
                    display();
                });
                addMapGrid(content, hostRoom, dock);
            } else {
                addClassicSettings(content, hostRoom, true, dock);
            }
            dock.summary.setText(classicSummary(hostRoom, true));
        }
    }

    private void addFilterPills(LinearLayout container, java.util.function.IntConsumer onPick) {
        String[] filters = labels(R.array.arb_filters);
        HorizontalScrollView scroll = new HorizontalScrollView(getContext());
        scroll.setHorizontalScrollBarEnabled(false);
        container.addView(scroll, WRAP_CONTENT, WRAP_CONTENT);
        LinearLayout strip = row();
        scroll.addView(strip, WRAP_CONTENT, WRAP_CONTENT);
        for (int i = 0; i < filters.length; i++) {
            int idx = i;
            pillButton(strip, filters[i], idx == filterIndex, true, () -> {
                if (filterIndex == idx) return;
                filterIndex = idx;
                onPick.accept(FILTER_MODES[idx]);
            });
        }
    }

    private GridView createGrid(LinearLayout parent) {
        GridView grid = new GridView(getContext());
        grid.setNumColumns(ArenaCatalog.COLUMNS);
        grid.setHorizontalSpacing(dp(12));
        grid.setVerticalSpacing(dp(12));
        grid.setPadding(dp(16), dp(12), dp(16), dp(12));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        TextView empty = mutedNote(parent, text(R.string.arb_no_maps));
        empty.setGravity(Gravity.CENTER);
        grid.setEmptyView(empty);
        parent.addView(grid, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        return grid;
    }

    private void addMapGrid(LinearLayout parent, Room target, Dock dock) {
        MapShelf shelf = new MapShelf(this, catalog);
        target.map = shelf.filter(FILTER_MODES[filterIndex], target.map);
        GridView grid = createGrid(parent);
        grid.setAdapter(shelf);
        grid.setOnItemClickListener((p, v, index, id) -> {
            target.map = shelf.getItem(index).map;
            shelf.select(target.map);
            if (target == creativeRoom) dock.summary.setText(creativeSummary());
            else dock.summary.setText(classicSummary(target, target == hostRoom));
        });
    }

    private void addTierGrid(LinearLayout parent, Dock dock) {
        MapShelf shelf = new MapShelf(this, catalog);
        selectedTier = shelf.loadTiers(progress, selectedTier == null ? null : selectedTier.map);
        GridView grid = createGrid(parent);
        grid.setAdapter(shelf);
        grid.setOnItemClickListener((p, v, index, id) -> {
            MapShelf.Item item = shelf.getItem(index);
            if (item.locked) {
                message(R.string.arb_tier_locked_msg);
                return;
            }
            selectedTier = item.tier;
            shelf.select(item.map);
            dock.summary.setText(tierSummary());
        });
    }

    private LinearLayout scrollBody(LinearLayout parent) {
        ScrollView scroll = new ScrollView(getContext());
        parent.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout body = column();
        body.setPadding(dp(16), dp(10), dp(16), dp(16));
        scroll.addView(body, MATCH_PARENT, WRAP_CONTENT);
        return body;
    }

    private LinearLayout[] twoColumnScroll(LinearLayout parent) {
        ScrollView scroll = new ScrollView(getContext());
        parent.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));
        LinearLayout grid = row();
        grid.setGravity(Gravity.TOP);
        grid.setPadding(dp(18), dp(10), dp(18), dp(18));
        scroll.addView(grid, MATCH_PARENT, WRAP_CONTENT);

        LinearLayout left = column();
        LinearLayout right = column();
        LinearLayout.LayoutParams lpLeft = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        lpLeft.rightMargin = dp(16);
        LinearLayout.LayoutParams lpRight = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        lpRight.leftMargin = dp(16);
        grid.addView(left, lpLeft);
        grid.addView(right, lpRight);
        return new LinearLayout[]{left, right};
    }

    private void addClassicSettings(LinearLayout parent, Room target, boolean isHost, Dock dock) {
        LinearLayout[] cols = twoColumnScroll(parent);
        LinearLayout left = cols[0], right = cols[1];
        Runnable update = () -> dock.summary.setText(classicSummary(target, isHost));

        if (isHost) {
            hostNameField = field(left, R.string.arb_hostname, hostName);
        }
        pillGroup(left, text(R.string.arb_mode), labels(isHost ? R.array.arb_modes : R.array.arb_classic_modes),
                indexOf(Room.MODES, target.mode), i -> {
                    target.mode = Room.MODES[i];
                    update.run();
                });
        sliderRow(left, text(R.string.arb_bots), 0, 12, target.bots,
                n -> n == 0 ? text(R.string.arb_bots_solo) : Integer.toString(n), n -> {
                    target.bots = n;
                    update.run();
                });
        pillGroup(left, text(R.string.arb_skill), labels(R.array.arb_skills), target.skill - 1, i -> {
            target.skill = i + 1;
            update.run();
        });

        int[] scoreLimits = getResources().getIntArray(R.array.arb_score_limits);
        pillGroup(right, text(R.string.arb_score), formatLimits(scoreLimits, false),
                indexOf(scoreLimits, target.score), i -> {
                    target.score = scoreLimits[i];
                    update.run();
                });
        int[] timeLimits = getResources().getIntArray(R.array.arb_time_limits);
        pillGroup(right, text(R.string.arb_minutes), formatLimits(timeLimits, true),
                indexOf(timeLimits, target.minutes), i -> {
                    target.minutes = timeLimits[i];
                    update.run();
                });
    }

    private void addCreativeSettings(LinearLayout parent, Dock dock) {
        LinearLayout[] cols = twoColumnScroll(parent);
        LinearLayout left = cols[0], right = cols[1];
        Runnable update = () -> dock.summary.setText(creativeSummary());

        pillGroup(left, text(R.string.arb_mode), labels(R.array.arb_modes),
                indexOf(Room.MODES, creativeRoom.mode), i -> {
                    creativeRoom.mode = Room.MODES[i];
                    update.run();
                });
        sliderRow(left, text(R.string.arb_bots), 0, 12, creativeRoom.bots,
                n -> n == 0 ? text(R.string.arb_bots_solo) : Integer.toString(n), n -> {
                    creativeRoom.bots = n;
                    update.run();
                });
        pillGroup(left, text(R.string.arb_skill), labels(R.array.arb_skills), creativeRoom.skill - 1, i -> {
            creativeRoom.skill = i + 1;
            update.run();
        });
        int[] scoreLimits = getResources().getIntArray(R.array.arb_score_limits);
        pillGroup(left, text(R.string.arb_score), formatLimits(scoreLimits, false),
                indexOf(scoreLimits, creativeRoom.score), i -> {
                    creativeRoom.score = scoreLimits[i];
                    update.run();
                });
        int[] timeLimits = getResources().getIntArray(R.array.arb_time_limits);
        pillGroup(left, text(R.string.arb_minutes), formatLimits(timeLimits, true),
                indexOf(timeLimits, creativeRoom.minutes), i -> {
                    creativeRoom.minutes = timeLimits[i];
                    update.run();
                });

        sectionLabel(right, text(R.string.arb_sandbox_title));
        toggleRow(right, text(R.string.arb_creative_god), creativeRoom.god, on -> {
            creativeRoom.god = on;
            update.run();
        });
        toggleRow(right, text(R.string.arb_creative_noclip_full), creativeRoom.noclip, on -> {
            creativeRoom.noclip = on;
            update.run();
        });
        toggleRow(right, text(R.string.arb_creative_weapons_full), creativeRoom.giveAll, on -> {
            creativeRoom.giveAll = on;
            update.run();
        });
        pillGroup(right, text(R.string.arb_gravity), labels(R.array.arb_gravities),
                indexOf(Room.GRAVITIES, creativeRoom.gravity), i -> {
                    creativeRoom.gravity = Room.GRAVITIES[i];
                    update.run();
                });
        pillGroup(right, text(R.string.arb_speed), labels(R.array.arb_speeds),
                indexOf(Room.SPEEDS, creativeRoom.speed), i -> {
                    creativeRoom.speed = Room.SPEEDS[i];
                    update.run();
                });
    }

    private String[] formatLimits(int[] values, boolean minutes) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = values[i] == 0 ? text(R.string.arb_unlimited)
                    : minutes ? text(R.string.arb_minutes_short, values[i])
                    : Integer.toString(values[i]);
        }
        return out;
    }

    private String tierSummary() {
        if (selectedTier == null) return text(R.string.arb_no_maps);
        String tierName = "training".equals(selectedTier.special) ? text(R.string.arb_tier_training)
                : "final".equals(selectedTier.special) ? text(R.string.arb_tier_final)
                : text(R.string.arb_tier_label, selectedTier.tier + 1);
        String skill = labels(R.array.arb_skills)[tierSkill - 1].toUpperCase(Locale.ROOT);
        return tierName + "  •  " + selectedTier.title + "  •  " + skill;
    }

    private String classicSummary(Room target, boolean isHost) {
        List<String> parts = new ArrayList<>();
        if (isHost) parts.add(text(R.string.arb_tab_host));
        parts.add(labels(R.array.arb_modes)[indexOf(Room.MODES, target.mode)].toUpperCase(Locale.ROOT));
        parts.add(text(R.string.arb_bots_short, target.bots));
        parts.add(labels(R.array.arb_skills)[target.skill - 1].toUpperCase(Locale.ROOT));
        parts.add(target.score == 0 ? text(R.string.arb_unlimited).toUpperCase(Locale.ROOT)
                : text(R.string.arb_score_short, target.score));
        parts.add(target.minutes == 0 ? text(R.string.arb_unlimited).toUpperCase(Locale.ROOT)
                : text(R.string.arb_minutes_short, target.minutes));
        return String.join("  •  ", parts);
    }

    private String creativeSummary() {
        List<String> parts = new ArrayList<>();
        parts.add(text(R.string.arb_room));
        parts.add(text(R.string.arb_bots_short, creativeRoom.bots));
        if (creativeRoom.god) parts.add(text(R.string.arb_creative_god).toUpperCase(Locale.ROOT));
        if (creativeRoom.noclip) parts.add(text(R.string.arb_creative_noclip).toUpperCase(Locale.ROOT));
        if (creativeRoom.giveAll) parts.add(text(R.string.arb_creative_weapons).toUpperCase(Locale.ROOT));
        if (creativeRoom.gravity == Room.GRAVITY_LOW) parts.add(text(R.string.arb_gravity_low_tag));
        else if (creativeRoom.gravity == Room.GRAVITY_HIGH) parts.add(text(R.string.arb_gravity_high_tag));
        if (creativeRoom.speed == Room.SPEED_FAST) parts.add(text(R.string.arb_speed_fast_tag));
        else if (creativeRoom.speed == Room.SPEED_SUPER) parts.add(text(R.string.arb_speed_super_tag));
        if (parts.size() == 2)
            parts.add(labels(R.array.arb_modes)[indexOf(Room.MODES, creativeRoom.mode)].toUpperCase(Locale.ROOT));
        return String.join("  •  ", parts);
    }

    private void confirmReset() {
        new AlertDialog.Builder(getContext())
                .setTitle(R.string.arb_reset_progress)
                .setMessage(R.string.arb_reset_confirm)
                .setPositiveButton(R.string.arb_reset_progress, (d, which) -> {
                    if (touch.send(APPLY, Room.resetProgress()) == 0) {
                        message(R.string.arb_engine_busy);
                        return;
                    }
                    progress = null;
                    selectedTier = null;
                    message(R.string.arb_reset_done);
                    postDelayed(this::display, 120);
                })
                .setNegativeButton(R.string.arb_cancel, null)
                .show();
    }

    private void startSinglePlayer() {
        if (creativeMode) {
            if (creativeRoom.map == null) { message(R.string.arb_no_maps); return; }
            state.beginMatch(true, creativeRoom.god, creativeRoom.noclip, creativeRoom.giveAll,
                    creativeRoom.creativeEntryCommands());
            launch(creativeRoom.startCreative());
        } else if (normalTab == 0) {
            if (selectedTier == null) { message(R.string.arb_no_maps); return; }
            state.beginMatch(false, false, false, false, null);
            launch(Room.startTier(selectedTier.map, tierSkill));
        } else {
            if (classicRoom.map == null) { message(R.string.arb_no_maps); return; }
            state.beginMatch(false, false, false, false, null);
            launch(classicRoom.start(null));
        }
    }

    private void startHost() {
        if (hostRoom.map == null) { message(R.string.arb_no_maps); return; }
        if (!allowed()) { message(R.string.arb_no_permission); return; }
        if (hostNameField != null) hostName = hostNameField.getText().toString();
        try {
            state.beginMatch(false, false, false, false, null);
            launch(hostRoom.start(hostName));
        } catch (IllegalArgumentException invalid) {
            message(R.string.arb_invalid_name);
        }
    }

    private static int indexOf(int[] values, int selected) {
        for (int i = 0; i < values.length; i++) if (values[i] == selected) return i;
        return 0;
    }

    private boolean allowed() {
        return Build.VERSION.SDK_INT < 37 ||
                getContext().checkSelfPermission(ArenaMenu.LAN) == PackageManager.PERMISSION_GRANTED;
    }

    private void launch(String cmd) {
        if (touch.send(START, cmd) != 0) close.run();
        else {
            state.clearCreative();
            message(R.string.arb_engine_busy);
        }
    }

    private void join(String target) {
        try {
            state.beginMatch(false, false, false, false, null);
            launch(Room.connect(target, allowed()));
        } catch (SecurityException denied) {
            message(R.string.arb_no_permission);
        } catch (IllegalArgumentException invalid) {
            message(R.string.arb_invalid_ip);
        }
    }

    private void scan(LinearLayout rooms) {
        if (!allowed()) { message(R.string.arb_no_permission); return; }
        int id = ++scanId;
        rooms.removeAllViews();
        mutedNote(rooms, text(R.string.arb_scanning));
        if (touch.send(SCAN, null) == 0) { message(R.string.arb_engine_busy); return; }
        postDelayed(() -> {
            if (id != scanId || !isAttachedToWindow() || !allowed()) return;
            request(SERVERS, null, servers -> {
                if (id != scanId) return;
                rooms.removeAllViews();
                for (String entry : servers.split("\n")) {
                    String[] parts = entry.split("\t", -1);
                    if (parts.length != 3) continue;
                    addServerRow(rooms, parts[1].replaceAll("\\^[0-9]", ""), parts[2], parts[0]);
                }
                if (rooms.getChildCount() == 0) mutedNote(rooms, text(R.string.arb_no_servers));
            });
        }, 1600);
    }

    private void addServerRow(LinearLayout parent, String name, String map, String address) {
        LinearLayout card = row();
        card.setBackground(new GlassDrawable(8));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setOnClickListener(v -> join(address));

        LinearLayout info = column();
        TextView title = new TextView(getContext());
        title.setText(name + "  ·  " + map.toUpperCase(Locale.ROOT));
        title.setTextColor(TEXT);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        info.addView(title, MATCH_PARENT, WRAP_CONTENT);

        TextView sub = new TextView(getContext());
        sub.setText(address);
        sub.setTextColor(MUTED);
        sub.setTextSize(12);
        info.addView(sub, MATCH_PARENT, WRAP_CONTENT);

        card.addView(info, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));

        TextView joinLabel = new TextView(getContext());
        joinLabel.setText(text(R.string.arb_join).toUpperCase(Locale.ROOT));
        joinLabel.setTextColor(AMBER);
        joinLabel.setTextSize(12.5f);
        joinLabel.setTypeface(Typeface.DEFAULT_BOLD);
        joinLabel.setPadding(dp(12), dp(6), dp(4), dp(6));
        card.addView(joinLabel, WRAP_CONTENT, WRAP_CONTENT);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        parent.addView(card, lp);
    }
}
