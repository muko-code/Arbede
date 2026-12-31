package com.mukocode.arbede;

/** Engine pages and requests mirror arbede_menu.h. Android owns only settings and dialogs. */
final class MenuState {
    static final int LOADING = 0, HOME = 1, PAUSE = 2, LEGACY = 3, GAME = 4, SETTINGS = 5;
    static final int SINGLE = 1, MULTI = 2, SYSTEM = 3, QUIT = 4, RESUME = 5, RESTART = 6,
            LEAVE = 7, OPTIONS = 8, CONTROLS = 9, EDITOR = 10, BACK = 11, ONLINE = 12;
    private static final int[] MAIN_ITEMS = {SINGLE, MULTI, OPTIONS, QUIT};
    private static final int[] PAUSE_ITEMS = {RESUME, CONTROLS, EDITOR, RESTART, LEAVE};
    private static final int[] SETTING_ITEMS = {CONTROLS, EDITOR, SYSTEM, BACK};

    int page = LOADING;
    boolean dialog;

    void sync(int engine, boolean playing) {
        int next = playing ? GAME : engine;
        if (next == HOME && page == SETTINGS) return;
        page = next;
    }

    int[] items() {
        switch (page) {
            case HOME: return MAIN_ITEMS;
            case PAUSE: return PAUSE_ITEMS;
            case SETTINGS: return SETTING_ITEMS;
            default: return null;
        }
    }

    void dialogClosed() { dialog = false; }

    int back() {
        if (dialog || page == SETTINGS) return BACK;
        if (page == HOME) return QUIT;
        if (page == PAUSE) return RESUME;
        return 0; // Gameplay and legacy submenus use SDL Escape.
    }

    int select(int action) {
        if (dialog) return 0;
        if (action == OPTIONS) page = SETTINGS;
        else if (action == BACK) page = HOME;
        else if (action == CONTROLS || action == EDITOR) dialog = true;
        else return action;
        return 0;
    }
}
