// GPL-2.0-or-later. Only the engine thread may read client state or mutate CVars.
#include <jni.h>
#include <pthread.h>
#include <string.h>

enum { MENU_HOME = 1, MENU_PAUSE, MENU_LEGACY, MENU_GAME, MENU_JOINING, MENU_LOADING };
enum { MENU_QUIT = 4, MENU_RESUME, MENU_RESTART, MENU_LEAVE,
       MENU_START, MENU_SCAN, MENU_SERVERS, MENU_READ, MENU_APPLY };
enum {
    ARB_PM_INTERMISSION = 5, ARB_PM_SPINTERMISSION = 6,
    ARB_PERS_SCORE = 0, ARB_PERS_RANK = 2, ARB_PERS_TEAM = 3, ARB_PERS_KILLED = 8,
    ARB_TEAM_SPECTATOR = 3, ARB_RANK_TIED = 0x4000
};

static pthread_mutex_t menuLock = PTHREAD_MUTEX_INITIALIZER;
static int menuPage, menuRequest, menuSerial, readySerial, hudTop = 84;
static char menuData[4096], menuReply[32768];
static int statPendingMatches, statPendingWins, statPendingScore, statPendingDeaths, statPendingBest;
static int statLiveActive, statLiveReported, statLiveScore, statLiveDeaths, statLiveRank;
static int pendingFps = 60, pendingFpsDirty = 0;
static float pendingDisplayHz = 60.0f;
static int pendingQuality = 1, pendingQualityDirty = 0;
static int pendingGfxDirty = 0;
static int pendingGfxQuality = 1, pendingGfxAniso = 4, pendingGfxDlight = 1;
static int pendingGfxSurface = 1, pendingGfxParallax = 0, pendingGfxShadows = 1;
static int pendingGfxSoftPart = 1, pendingGfxSsao = 0, pendingGfxBloomTone = 1, pendingGfxFxaa = 1;
static int arbedeGfxSyncCounter = 0;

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

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_setDisplayFps(
        JNIEnv *env, jclass type, jint maxFps, jfloat maxDisplayHz) {
    int normalized = (maxFps == 0 || maxFps == 60 || maxFps == 90 || maxFps == 120) ? maxFps : 60;
    float hz = (maxDisplayHz >= 30.0f && maxDisplayHz <= 360.0f) ? maxDisplayHz : 60.0f;
    pthread_mutex_lock(&menuLock);
    pendingFps = normalized;
    pendingDisplayHz = hz;
    pendingFpsDirty = 1;
    pthread_mutex_unlock(&menuLock);
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_setGraphicsQuality(
        JNIEnv *env, jclass type, jint level) {
    int normalized = (level >= 0 && level <= 4) ? level : 1;
    pthread_mutex_lock(&menuLock);
    pendingQuality = normalized;
    pendingQualityDirty = 1;
    pendingGfxDirty = 0;
    pthread_mutex_unlock(&menuLock);
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_setGraphicsConfig(
        JNIEnv *env, jclass type,
        jint quality, jint aniso, jint dlight, jint surfaceDetail, jint parallax,
        jint shadows, jint softParticles, jint ssao, jint bloomTone, jint fxaa) {
    int q = (quality >= 0 && quality <= 4) ? quality : 1;
    int a = (aniso == 2 || aniso == 4 || aniso == 8 || aniso == 16) ? aniso : 4;
    int dl = dlight ? 1 : 0;
    int sd = surfaceDetail ? 1 : 0;
    int px = (parallax < 0) ? 0 : (parallax > 2 ? 2 : parallax);
    int sh = (shadows < 0) ? 0 : (shadows > 3 ? 3 : shadows);
    int sp = softParticles ? 1 : 0;
    int ao = (ssao < 0) ? 0 : (ssao > 2 ? 2 : ssao);
    int bt = bloomTone ? 1 : 0;
    int fx = fxaa ? 1 : 0;
    pthread_mutex_lock(&menuLock);
    pendingGfxQuality = q;
    pendingGfxAniso = a;
    pendingGfxDlight = dl;
    pendingGfxSurface = sd;
    pendingGfxParallax = px;
    pendingGfxShadows = sh;
    pendingGfxSoftPart = sp;
    pendingGfxSsao = ao;
    pendingGfxBloomTone = bt;
    pendingGfxFxaa = fx;
    pendingGfxDirty = 1;
    pendingQualityDirty = 0;
    pthread_mutex_unlock(&menuLock);
}

JNIEXPORT jboolean JNICALL Java_com_mukocode_arbede_TouchOverlay_hasStats(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&menuLock);
    int pending = statPendingMatches | statPendingWins | statPendingScore | statPendingDeaths | statPendingBest;
    pthread_mutex_unlock(&menuLock);
    return pending != 0 ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jintArray JNICALL Java_com_mukocode_arbede_TouchOverlay_drainStats(JNIEnv *env, jclass type) {
    jint out[5];
    pthread_mutex_lock(&menuLock);
    out[0] = statPendingMatches;
    out[1] = statPendingWins;
    out[2] = statPendingScore;
    out[3] = statPendingDeaths;
    out[4] = statPendingBest;
    statPendingMatches = statPendingWins = statPendingScore = statPendingDeaths = statPendingBest = 0;
    pthread_mutex_unlock(&menuLock);
    if (!out[0] && !out[1] && !out[2] && !out[3] && !out[4]) return NULL;
    jintArray result = (*env)->NewIntArray(env, 5);
    if (result) (*env)->SetIntArrayRegion(env, result, 0, 5, out);
    return result;
}

JNIEXPORT jboolean JNICALL Java_com_mukocode_arbede_TouchOverlay_drainStatsInto(JNIEnv *env, jclass type, jintArray dst) {
    jint out[5];
    if (!dst || (*env)->GetArrayLength(env, dst) < 5) return JNI_FALSE;
    pthread_mutex_lock(&menuLock);
    out[0] = statPendingMatches;
    out[1] = statPendingWins;
    out[2] = statPendingScore;
    out[3] = statPendingDeaths;
    out[4] = statPendingBest;
    statPendingMatches = statPendingWins = statPendingScore = statPendingDeaths = statPendingBest = 0;
    pthread_mutex_unlock(&menuLock);
    if (!out[0] && !out[1] && !out[2] && !out[3] && !out[4]) return JNI_FALSE;
    (*env)->SetIntArrayRegion(env, dst, 0, 5, out);
    return JNI_TRUE;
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

static void Menu_CommitSession(int won) {
    int s = statLiveScore > 0 ? statLiveScore : 0;
    int d = statLiveDeaths > 0 ? statLiveDeaths : 0;
    statPendingMatches += 1;
    if (won) statPendingWins += 1;
    statPendingScore += s;
    statPendingDeaths += d;
    if (s > statPendingBest) statPendingBest = s;
}

static void Menu_TrackStatsLocked(void) {
    if (clc.state == CA_ACTIVE && cl.snap.valid) {
        if (cl.snap.ps.persistant[ARB_PERS_TEAM] != ARB_TEAM_SPECTATOR) {
            int pm = cl.snap.ps.pm_type;
            statLiveScore = cl.snap.ps.persistant[ARB_PERS_SCORE];
            statLiveDeaths = cl.snap.ps.persistant[ARB_PERS_KILLED];
            statLiveRank = cl.snap.ps.persistant[ARB_PERS_RANK];
            statLiveActive = 1;
            if ((pm == ARB_PM_INTERMISSION || pm == ARB_PM_SPINTERMISSION) && !statLiveReported) {
                int won = ((statLiveRank & ~ARB_RANK_TIED) == 0 && statLiveScore > 0);
                Menu_CommitSession(won);
                statLiveReported = 1;
            } else if (pm != ARB_PM_INTERMISSION && pm != ARB_PM_SPINTERMISSION && statLiveReported) {
                statLiveReported = 0;
            }
        }
    } else if (clc.state == CA_DISCONNECTED && statLiveActive) {
        if (!statLiveReported && (statLiveScore > 0 || statLiveDeaths > 0)) {
            Menu_CommitSession(0);
        }
        statLiveActive = statLiveReported = statLiveScore = statLiveDeaths = statLiveRank = 0;
    }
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
    Menu_TrackStatsLocked();
    int top = hudTop;
    int applyFps = pendingFpsDirty;
    int fpsVal = pendingFps;
    float hzVal = pendingDisplayHz;
    pendingFpsDirty = 0;
    int applyQuality = pendingQualityDirty;
    int qualityVal = pendingQuality;
    pendingQualityDirty = 0;
    int applyGfx = pendingGfxDirty;
    int gfxQuality = pendingGfxQuality;
    int gfxAniso = pendingGfxAniso;
    int gfxDlight = pendingGfxDlight;
    int gfxSurface = pendingGfxSurface;
    int gfxParallax = pendingGfxParallax;
    int gfxShadows = pendingGfxShadows;
    int gfxSoftPart = pendingGfxSoftPart;
    int gfxSsao = pendingGfxSsao;
    int gfxBloomTone = pendingGfxBloomTone;
    int gfxFxaa = pendingGfxFxaa;
    pendingGfxDirty = 0;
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
    if (applyFps) {
        Cvar_SetValue("com_maxfps", fpsVal);
        Sys_ADPF_SetTargetFps(fpsVal, hzVal);
    }
    if (applyGfx) {
        Cvar_SetValue("r_bloom", 0);
        if (gfxQuality == 4) {
            int wantContact = gfxShadows > 0 ? 1 : 0;
            Cvar_SetValue("r_arbedeAniso", gfxAniso);
            Cvar_SetValue("r_arbedePerPixelDlight", gfxDlight);
            Cvar_SetValue("r_arbedeNormalSpec", gfxSurface);
            Cvar_SetValue("r_arbedeEnvReflect", gfxSurface);
            Cvar_SetValue("r_arbedeParallax", gfxParallax);
            Cvar_SetValue("r_arbedeShadows", gfxShadows);
            Cvar_SetValue("r_arbedeContactShadow", wantContact);
            Cvar_SetValue("cg_shadows", wantContact);
            Cvar_SetValue("r_arbedeSoftParticles", gfxSoftPart);
            Cvar_SetValue("r_arbedeSSAO", gfxSsao);
            Cvar_SetValue("r_arbedeBloom", gfxBloomTone);
            Cvar_SetValue("r_arbedeToneMap", gfxBloomTone);
            Cvar_SetValue("r_arbedeFXAA", gfxFxaa);
        }
        Cvar_SetValue("r_arbedeQuality", gfxQuality);
        arbedeGfxSyncCounter++;
        Cvar_SetValue("r_arbedeConfigSync", arbedeGfxSyncCounter);
    } else if (applyQuality) {
        Cvar_SetValue("r_bloom", 0);
        Cvar_SetValue("r_arbedeQuality", qualityVal);
        arbedeGfxSyncCounter++;
        Cvar_SetValue("r_arbedeConfigSync", arbedeGfxSyncCounter);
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
