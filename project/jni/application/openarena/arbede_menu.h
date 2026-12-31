// GPL-2.0-or-later. Included by cl_scrn.c. Only the engine thread may enter the UI VM.
#include <jni.h>
#include <pthread.h>

enum { MENU_HOME = 1, MENU_PAUSE, MENU_LEGACY };
enum { MENU_SINGLE = 1, MENU_MULTI, MENU_SYSTEM, MENU_QUIT, MENU_RESUME, MENU_RESTART, MENU_LEAVE };
enum { MENU_ONLINE = 12 };
static pthread_mutex_t menuLock = PTHREAD_MUTEX_INITIALIZER;
static int menuPage, menuRequest;

JNIEXPORT jint JNICALL Java_com_mukocode_arbede_TouchOverlay_menuPage(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&menuLock);
    int page = menuPage;
    pthread_mutex_unlock(&menuLock);
    return page;
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_choose(JNIEnv *env, jclass type,
                                                                   jint page, jint action) {
    pthread_mutex_lock(&menuLock);
    if (page == menuPage && !menuRequest) menuRequest = action;
    pthread_mutex_unlock(&menuLock);
}

// UI_REFRESH identifies the actual menu on top of the VM stack, including error dialogs.
static void Arbede_MenuFrame(int page) {
    if (Key_GetCatcher() != KEYCATCH_UI || !uivm) page = 0;
    if (page == MENU_HOME && clc.state != CA_DISCONNECTED) page = 0;
    if (page == MENU_PAUSE && clc.state != CA_ACTIVE) page = 0;
    pthread_mutex_lock(&menuLock);
    int action = page == menuPage ? menuRequest : 0;
    menuRequest = 0;
    menuPage = page;
    pthread_mutex_unlock(&menuLock);

    if (page == MENU_HOME) {
        if (action == MENU_ONLINE) {
            Cvar_Set("ui_browserMaster", "4");
            action = MENU_MULTI;
        }
        if (action >= MENU_SINGLE && action <= MENU_SYSTEM)
            VM_Call(uivm, 100, action);
        else if (action == MENU_QUIT)
            Cbuf_AddText("quit\n");
    } else if (page == MENU_PAUSE && action >= MENU_RESUME && action <= MENU_LEAVE) {
        VM_Call(uivm, UI_SET_ACTIVE_MENU, UIMENU_NONE);
        if (action == MENU_RESTART && com_sv_running->integer) Cbuf_AddText("map_restart 0\n");
        if (action == MENU_LEAVE) Cbuf_AddText("disconnect\n");
    }
}
