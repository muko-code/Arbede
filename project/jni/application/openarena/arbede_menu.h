// GPL-2.0-or-later. Only the engine thread may read client state or mutate CVars.
#include <jni.h>
#include <pthread.h>
#include <string.h>

enum { MENU_HOME = 1, MENU_PAUSE, MENU_LEGACY, MENU_GAME, MENU_JOINING, MENU_LOADING };
enum { MENU_QUIT = 4, MENU_RESUME, MENU_RESTART, MENU_LEAVE,
       MENU_START, MENU_SCAN, MENU_SERVERS, MENU_READ, MENU_APPLY };
static pthread_mutex_t menuLock = PTHREAD_MUTEX_INITIALIZER;
static int menuPage, menuRequest, menuSerial, readySerial, hudTop = 84;
static char menuData[4096], menuReply[32768];

JNIEXPORT jint JNICALL Java_com_mukocode_arbede_TouchOverlay_menuPage(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&menuLock);
    int page = menuPage;
    pthread_mutex_unlock(&menuLock);
    return page;
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_safeTop(JNIEnv *env, jclass type, jint top) {
    pthread_mutex_lock(&menuLock);
    hudTop = top;
    pthread_mutex_unlock(&menuLock);
}

JNIEXPORT jint JNICALL Java_com_mukocode_arbede_TouchOverlay_choose(JNIEnv *env, jclass type,
        jint page, jint action, jbyteArray data) {
    int serial = 0;
    jsize length = data ? (*env)->GetArrayLength(env, data) : 0;
    if (length >= sizeof(menuData)) return 0;
    pthread_mutex_lock(&menuLock);
    if (page == menuPage && (!menuRequest || menuRequest == MENU_SERVERS || menuRequest == MENU_READ)) {
        if (length) (*env)->GetByteArrayRegion(env, data, 0, length, (jbyte *)menuData);
        menuData[length] = 0;
        menuRequest = action;
        serial = ++menuSerial;
    }
    pthread_mutex_unlock(&menuLock);
    return serial;
}

JNIEXPORT jbyteArray JNICALL Java_com_mukocode_arbede_TouchOverlay_reply(JNIEnv *env, jclass type, jint serial) {
    jbyteArray bytes = NULL;
    pthread_mutex_lock(&menuLock);
    if (serial && readySerial == serial) {
        jsize length = strlen(menuReply);
        bytes = (*env)->NewByteArray(env, length);
        if (bytes) (*env)->SetByteArrayRegion(env, bytes, 0, length, (jbyte *)menuReply);
    }
    pthread_mutex_unlock(&menuLock);
    return bytes;
}

// Keep untrusted server names and cvar values inside one field of the UTF-8 reply.
static void Menu_Field(size_t *offset, const char *value, char delimiter) {
    while (*value && *offset + 2 < sizeof(menuReply)) {
        unsigned char c = *value++;
        menuReply[(*offset)++] = c < 32 ? ' ' : c;
    }
    if (*offset + 1 < sizeof(menuReply)) menuReply[(*offset)++] = delimiter;
}

static void Menu_Snapshot(int action) {
    size_t offset = 0;
    if (action == MENU_READ) {
        char *key = menuData;
        while (*key) {
            char *end = strchr(key, '\n');
            if (end) *end = 0;
            Menu_Field(&offset, Cvar_VariableString(key), '\n');
            if (!end) break;
            key = end + 1;
        }
    } else {
        for (int i = 0; i < cls.numlocalservers; ++i) {
            serverInfo_t *server = &cls.localServers[i];
            Menu_Field(&offset, NET_AdrToStringwPort(server->adr), '\t');
            Menu_Field(&offset, server->hostName, '\t');
            Menu_Field(&offset, server->mapName, '\n');
        }
    }
    menuReply[offset] = 0;
    readySerial = menuSerial;
}

static void Arbede_MenuFrame(int page) {
    static int previousTop;
    char command[sizeof(menuData)];
    if (Key_GetCatcher() != KEYCATCH_UI || !uivm) page = 0;
    if (page == MENU_HOME && clc.state != CA_DISCONNECTED) page = 0;
    if (page == MENU_PAUSE && clc.state != CA_ACTIVE) page = 0;
    if (!Key_GetCatcher() && clc.state >= CA_CONNECTING_NAT && clc.state <= CA_PRIMED)
        page = clc.state < CA_LOADING ? MENU_JOINING : MENU_LOADING;
    pthread_mutex_lock(&menuLock);
    int top = hudTop;
    int action = page == menuPage ? menuRequest : 0;
    if (action == MENU_READ || (action == MENU_SERVERS && page == MENU_HOME))
        Menu_Snapshot(action);
    if (action == MENU_START || action == MENU_APPLY)
        memcpy(command, menuData, sizeof(command));
    menuRequest = 0;
    menuPage = page;
    pthread_mutex_unlock(&menuLock);

    if (previousTop != top) {
        Cvar_SetValue("arbede_hudTop", top);
        previousTop = top;
    }
    if (action == MENU_APPLY && (page == MENU_HOME || page == MENU_PAUSE || clc.state == CA_ACTIVE)) {
        Cbuf_AddText(command);
    } else if ((page == MENU_JOINING || page == MENU_LOADING) && action == MENU_LEAVE) {
        Cbuf_AddText("disconnect\n");
    } else if (page == MENU_HOME) {
        if (action == MENU_START) Cbuf_AddText(command);
        if (action == MENU_SCAN) Cbuf_AddText("localservers\n");
        if (action == MENU_QUIT) Cbuf_AddText("quit\n");
    } else if (page == MENU_PAUSE && action >= MENU_RESUME && action <= MENU_LEAVE) {
        VM_Call(uivm, UI_SET_ACTIVE_MENU, UIMENU_NONE);
        if (action == MENU_RESTART && com_sv_running->integer) Cbuf_AddText("map_restart 0\n");
        if (action == MENU_LEAVE) Cbuf_AddText("disconnect\n");
    }
}
