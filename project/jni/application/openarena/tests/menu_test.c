// Run the actual JNI mailbox against a minimal client and UI VM.
#include <assert.h>
#include <string.h>

enum { CA_DISCONNECTED, CA_ACTIVE, KEYCATCH_UI, UI_SET_ACTIVE_MENU, UIMENU_NONE };
static struct { int state; } clc;
static struct { int integer; } server, *com_sv_running = &server;
static int uivm = 1, catcher = KEYCATCH_UI, opened, resumed, online;
static const char *queued;
static int Key_GetCatcher(void) { return catcher; }
static void Cbuf_AddText(const char *cmd) { queued = cmd; }
static void Cvar_Set(const char *key, const char *value) {
    assert(!strcmp(key, "ui_browserMaster") && !strcmp(value, "4"));
    online++;
}
static void VM_Call(int vm, int op, int arg) {
    assert(vm == uivm);
    if (op == 100) opened = arg;
    else {
        assert(op == UI_SET_ACTIVE_MENU && arg == UIMENU_NONE);
        resumed++;
    }
}
#include "../arbede_menu.h"

static void request(int page, int action) {
    Arbede_MenuFrame(page);
    assert(Java_com_mukocode_arbede_TouchOverlay_menuPage(NULL, NULL) == page);
    Java_com_mukocode_arbede_TouchOverlay_choose(NULL, NULL, page, action);
}

int main(void) {
    request(MENU_HOME, MENU_SINGLE);
    Arbede_MenuFrame(MENU_HOME);
    assert(opened == MENU_SINGLE);
    request(MENU_HOME, MENU_ONLINE);
    Arbede_MenuFrame(MENU_HOME);
    assert(online == 1 && opened == MENU_MULTI);
    request(MENU_HOME, MENU_QUIT);
    Arbede_MenuFrame(MENU_LEGACY);
    assert(!queued);
    clc.state = CA_ACTIVE;
    request(MENU_PAUSE, MENU_RESUME);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(resumed == 1);
    request(MENU_PAUSE, MENU_RESTART);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(!queued);
    server.integer = 1;
    request(MENU_PAUSE, MENU_RESTART);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(!strcmp(queued, "map_restart 0\n"));
    request(MENU_PAUSE, MENU_LEAVE);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(!strcmp(queued, "disconnect\n"));
    clc.state = CA_DISCONNECTED;
    request(MENU_HOME, MENU_QUIT);
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(queued, "quit\n"));
    catcher = 0;
    Arbede_MenuFrame(MENU_HOME);
    assert(!Java_com_mukocode_arbede_TouchOverlay_menuPage(NULL, NULL));
}
