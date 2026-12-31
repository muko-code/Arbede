package com.mukocode.arbede;

/** Only the JNI requests and engine pages are shared with arbede_menu.h. */
final class MenuState {
    static final int LOADING = 0, HOME = 1, PAUSE = 2, LEGACY = 3, GAME = 4, JOINING = 5, MAP_LOADING = 6;
    static final int SINGLE = 1, MULTI = 2, OPTIONS = 3, QUIT = 4, RESUME = 5, RESTART = 6,
            LEAVE = 7, START = 8, SCAN = 9, SERVERS = 10, READ = 11, APPLY = 12,
            EDITOR = 13, HOST = 14, CONTROLS = 15;
    private static final int[] CANCEL_ITEMS = {LEAVE};
    private static final int[] MAIN_ITEMS = {SINGLE, MULTI, OPTIONS, QUIT};
    private static final int[] PAUSE_ITEMS = {RESUME, OPTIONS, EDITOR, RESTART, LEAVE};
    int page = LOADING;
    int panel;
    private int parent;

    void sync(int engine, boolean playing) {
        int next = playing ? GAME : engine;
        if (page != next) close();
        page = next;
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
