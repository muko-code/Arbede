package com.mukocode.arbede;

/** Only the JNI requests and engine pages are shared with arbede_menu.h. */
final class MenuState {
    static final int LOADING = 0, HOME = 1, PAUSE = 2, LEGACY = 3, GAME = 4, JOINING = 5, MAP_LOADING = 6;
    static final int SINGLE = 1, MULTI = 2, OPTIONS = 3, QUIT = 4, RESUME = 5, RESTART = 6,
            LEAVE = 7, START = 8, SCAN = 9, SERVERS = 10, READ = 11, APPLY = 12,
            EDITOR = 13, HOST = 14, CONTROLS = 15, CAREER = 16, ABOUT = 17;
    private static final int[] CANCEL_ITEMS = {LEAVE};
    private static final int[] MAIN_ITEMS = {SINGLE, MULTI, OPTIONS, QUIT};
    private static final int[] PAUSE_ITEMS = {RESUME, OPTIONS, EDITOR, RESTART, LEAVE};
    int page = LOADING;
    int panel;
    boolean creativeMatch;
    boolean creativeGod, creativeNoclip, creativeGiveAll;
    private String pendingCreativeCmd;
    private int parent;

    void sync(int engine, boolean playing) {
        int next = playing ? GAME : engine;
        if (page != next) close();
        if (next == HOME) clearCreative();
        page = next;
    }

    void beginMatch(boolean creative, boolean god, boolean noclip, boolean giveAll, String entryCmd) {
        creativeMatch = creative;
        creativeGod = creative && god;
        creativeNoclip = creative && noclip;
        creativeGiveAll = creative && giveAll;
        pendingCreativeCmd = creative && entryCmd != null && !entryCmd.isEmpty() ? entryCmd : null;
    }

    void onRestart() {
        if (!creativeMatch) return;
        StringBuilder cmd = new StringBuilder();
        if (creativeGod) cmd.append("god\n");
        if (creativeNoclip) cmd.append("noclip\n");
        if (creativeGiveAll) cmd.append("give all\n");
        pendingCreativeCmd = cmd.length() > 0 ? cmd.toString() : null;
    }

    void clearCreative() {
        creativeMatch = false;
        creativeGod = false;
        creativeNoclip = false;
        creativeGiveAll = false;
        pendingCreativeCmd = null;
    }

    String consumeCreativeEntry() {
        String cmd = pendingCreativeCmd;
        pendingCreativeCmd = null;
        return cmd;
    }

    boolean showCreativeTools() {
        return page == PAUSE && creativeMatch;
    }

    boolean toggleGod() {
        if (!creativeMatch) return false;
        creativeGod = !creativeGod;
        return creativeGod;
    }

    boolean toggleNoclip() {
        if (!creativeMatch) return false;
        creativeNoclip = !creativeNoclip;
        return creativeNoclip;
    }

    int[] items() {
        if (page == JOINING || page == MAP_LOADING) return CANCEL_ITEMS;
        return page == HOME ? MAIN_ITEMS : page == PAUSE ? PAUSE_ITEMS : null;
    }

    void open(int target) {
        parent = panel;
        panel = target;
    }

    void close() { panel = parent = 0; }

    int back() {
        if (panel != 0) {
            panel = parent;
            parent = 0;
            return 0;
        }
        if (page == JOINING || page == MAP_LOADING) return LEAVE;
        if (page == HOME) return QUIT;
        if (page == PAUSE) return RESUME;
        return 0; // SDL Escape in gameplay and non-root VM screens.
    }
}
