// Exercise the actual JNI mailbox against the same state transitions as SCR_DrawScreenField.
#include <assert.h>
#include <string.h>
#include "../arbede_hud.h"

enum { CA_DISCONNECTED, CA_CONNECTING_NAT, CA_LOADING, CA_PRIMED, CA_ACTIVE, KEYCATCH_UI, UI_SET_ACTIVE_MENU, UIMENU_NONE };
typedef struct { int adr; char hostName[48], mapName[48]; } serverInfo_t;
static struct { int numlocalservers; serverInfo_t localServers[2]; } cls;
static struct { int state; } clc;
static struct { struct { int valid; struct { int pm_type; int persistant[16]; } ps; } snap; } cl;
static struct { int integer; } server, *com_sv_running = &server;
static int uivm = 1, catcher = KEYCATCH_UI, resumed, top, maxfps = -1, adpfFps = -1, quality = -1;
static int configSync = 0, legacyBloom = -1, cgShadows = -1, arbedeShadows = -1, arbedeContact = -1;
static int arbedeAniso = -1, arbedeDlight = -1, arbedeNormalSpec = -1, arbedeEnvReflect = -1;
static int arbedeParallax = -1, arbedeSoftPart = -1, arbedeSsao = -1, arbedeBloom = -1;
static int arbedeToneMap = -1, arbedeFxaa = -1;
static float adpfHz = 0.0f;
static char queued[4096];
static int Key_GetCatcher(void) { return catcher; }
static void Cbuf_AddText(const char *cmd) { strcpy(queued, cmd); }
static const char *NET_AdrToStringwPort(int adr) { return "192.168.1.9:27960"; }
static void Cvar_SetValue(const char *key, float value) {
    if (!strcmp(key, "arbede_hudTop")) top = (int)value;
    else if (!strcmp(key, "com_maxfps")) maxfps = (int)value;
    else if (!strcmp(key, "r_arbedeQuality")) quality = (int)value;
    else if (!strcmp(key, "r_arbedeConfigSync")) configSync = (int)value;
    else if (!strcmp(key, "r_bloom")) legacyBloom = (int)value;
    else if (!strcmp(key, "cg_shadows")) cgShadows = (int)value;
    else if (!strcmp(key, "r_arbedeShadows")) arbedeShadows = (int)value;
    else if (!strcmp(key, "r_arbedeContactShadow")) arbedeContact = (int)value;
    else if (!strcmp(key, "r_arbedeAniso")) arbedeAniso = (int)value;
    else if (!strcmp(key, "r_arbedePerPixelDlight")) arbedeDlight = (int)value;
    else if (!strcmp(key, "r_arbedeNormalSpec")) arbedeNormalSpec = (int)value;
    else if (!strcmp(key, "r_arbedeEnvReflect")) arbedeEnvReflect = (int)value;
    else if (!strcmp(key, "r_arbedeParallax")) arbedeParallax = (int)value;
    else if (!strcmp(key, "r_arbedeSoftParticles")) arbedeSoftPart = (int)value;
    else if (!strcmp(key, "r_arbedeSSAO")) arbedeSsao = (int)value;
    else if (!strcmp(key, "r_arbedeBloom")) arbedeBloom = (int)value;
    else if (!strcmp(key, "r_arbedeToneMap")) arbedeToneMap = (int)value;
    else if (!strcmp(key, "r_arbedeFXAA")) arbedeFxaa = (int)value;
    else assert(0 && "Unexpected Cvar_SetValue key");
}
static void Sys_ADPF_SetTargetFps(int fps, float hz) {
    adpfFps = fps;
    adpfHz = hz;
}
static const char *Cvar_VariableString(const char *key) { return !strcmp(key, "name") ? "Özgür" : "95"; }
static void VM_Call(int vm, int op, int arg) {
    assert(vm == uivm && op == UI_SET_ACTIVE_MENU && arg == UIMENU_NONE);
    resumed++;
}
#include "../arbede_menu.h"

static void request(int page, int action) {
    Arbede_MenuFrame(page);
    assert(Java_com_mukocode_arbede_TouchOverlay_menuPage(NULL, NULL) == page);
    assert(Java_com_mukocode_arbede_TouchOverlay_choose(NULL, NULL, page, action, NULL));
}

int main(void) {
    Java_com_mukocode_arbede_TouchOverlay_safeTop(NULL, NULL, 88);
    assert(Java_com_mukocode_arbede_TouchOverlay_hasStats(NULL, NULL) == JNI_FALSE);
    Java_com_mukocode_arbede_TouchOverlay_setDisplayFps(NULL, NULL, 120, 120.0f);
    Java_com_mukocode_arbede_TouchOverlay_setGraphicsQuality(NULL, NULL, 0);
    Arbede_MenuFrame(MENU_HOME);
    assert(top == 88);
    assert(maxfps == 120 && adpfFps == 120 && adpfHz == 120.0f);
    assert(quality == 0 && configSync == 1 && legacyBloom == 0);
    Java_com_mukocode_arbede_TouchOverlay_setDisplayFps(NULL, NULL, 0, 144.0f);
    Java_com_mukocode_arbede_TouchOverlay_setGraphicsQuality(NULL, NULL, 3);
    Arbede_MenuFrame(MENU_HOME);
    assert(maxfps == 0 && adpfFps == 0 && adpfHz == 144.0f);
    assert(quality == 3 && configSync == 2);
    Java_com_mukocode_arbede_TouchOverlay_setDisplayFps(NULL, NULL, 77, 10.0f);
    Java_com_mukocode_arbede_TouchOverlay_setGraphicsQuality(NULL, NULL, 99);
    Arbede_MenuFrame(MENU_HOME);
    assert(maxfps == 60 && adpfFps == 60 && adpfHz == 60.0f);
    assert(quality == 1 && configSync == 3); // Invalid clamps to Standart (1)
    // Custom (4) with Shadows=0 must turn off contactShadow & cg_shadows and bump r_arbedeConfigSync
    Java_com_mukocode_arbede_TouchOverlay_setGraphicsConfig(NULL, NULL, 4, 8, 1, 1, 1, 0, 1, 0, 1, 1);
    Arbede_MenuFrame(MENU_HOME);
    assert(quality == 4 && configSync == 4 && legacyBloom == 0);
    assert(arbedeAniso == 8 && arbedeDlight == 1 && arbedeNormalSpec == 1 && arbedeEnvReflect == 1);
    assert(arbedeParallax == 1 && arbedeShadows == 0 && arbedeContact == 0 && cgShadows == 0);
    assert(arbedeSoftPart == 1 && arbedeSsao == 0 && arbedeBloom == 1 && arbedeToneMap == 1 && arbedeFxaa == 1);
    // Custom (4) with Shadows=2 must enable contactShadow & cg_shadows
    Java_com_mukocode_arbede_TouchOverlay_setGraphicsConfig(NULL, NULL, 4, 16, 0, 0, 2, 2, 0, 2, 0, 0);
    Arbede_MenuFrame(MENU_HOME);
    assert(quality == 4 && configSync == 5);
    assert(arbedeAniso == 16 && arbedeShadows == 2 && arbedeContact == 1 && cgShadows == 1 && arbedeSsao == 2);
    request(MENU_HOME, MENU_READ);
    assert(ARBEDE_STEP > ARBEDE_TEXT + 2);
    assert(top + ARBEDE_LINES * ARBEDE_STEP + 18 < ARBEDE_STATUS(top));
    assert(ARBEDE_CENTER(top) > ARBEDE_STATUS(top));
    strcpy(menuData, "name\ncg_fov\n");
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(menuReply, "Özgür\n95\n") && readySerial == menuSerial);
    request(MENU_HOME, MENU_APPLY);
    strcpy(menuData, "seta cg_fov 90\n");
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(queued, "seta cg_fov 90\n"));
    request(MENU_HOME, MENU_SCAN);
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(queued, "localservers\n"));
    cls.numlocalservers = 1;
    strcpy(cls.localServers[0].hostName, "Arbede\nOda");
    strcpy(cls.localServers[0].mapName, "oa_dm1");
    request(MENU_HOME, MENU_SERVERS);
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(menuReply, "192.168.1.9:27960\tArbede Oda\toa_dm1\n"));
    request(MENU_HOME, MENU_START);
    strcpy(menuData, "map oa_dm1\n");
    Arbede_MenuFrame(MENU_HOME);
    assert(!strcmp(queued, "map oa_dm1\n"));
    queued[0] = 0;
    request(MENU_HOME, MENU_QUIT);
    Arbede_MenuFrame(MENU_LEGACY);
    assert(!queued[0]);
    catcher = 0;
    clc.state = CA_CONNECTING_NAT;
    request(MENU_JOINING, MENU_LEAVE);
    Arbede_MenuFrame(0);
    assert(!strcmp(queued, "disconnect\n"));
    queued[0] = 0;
    clc.state = CA_PRIMED;
    Arbede_MenuFrame(0);
    assert(menuPage == MENU_LOADING);
    catcher = 0;
    clc.state = CA_ACTIVE;
    request(0, MENU_APPLY);
    strcpy(menuData, "god\nnoclip\ngive all\n");
    Arbede_MenuFrame(0);
    assert(!strcmp(queued, "god\nnoclip\ngive all\n"));
    queued[0] = 0;
    catcher = KEYCATCH_UI;
    request(MENU_PAUSE, MENU_APPLY);
    strcpy(menuData, "god\n");
    Arbede_MenuFrame(MENU_PAUSE);
    assert(!strcmp(queued, "god\n"));
    queued[0] = 0;
    request(MENU_PAUSE, MENU_RESUME);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(resumed == 1);
    request(MENU_PAUSE, MENU_RESTART);
    Arbede_MenuFrame(MENU_PAUSE);
    assert(!queued[0]);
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

    // Real match stat tracking: intermission win, no double-count, spectator ignore, mid-match disconnect.
    clc.state = CA_ACTIVE;
    cl.snap.valid = 1;
    cl.snap.ps.pm_type = 0;
    cl.snap.ps.persistant[ARB_PERS_TEAM] = ARB_TEAM_SPECTATOR;
    cl.snap.ps.persistant[ARB_PERS_SCORE] = 99;
    cl.snap.ps.persistant[ARB_PERS_KILLED] = 2;
    Arbede_MenuFrame(0);
    assert(!statLiveActive && Java_com_mukocode_arbede_TouchOverlay_hasStats(NULL, NULL) == JNI_FALSE);

    cl.snap.ps.persistant[ARB_PERS_TEAM] = 0;
    cl.snap.ps.persistant[ARB_PERS_SCORE] = 15;
    cl.snap.ps.persistant[ARB_PERS_KILLED] = 4;
    cl.snap.ps.persistant[ARB_PERS_RANK] = 0;
    Arbede_MenuFrame(0);
    assert(statLiveActive && !statLiveReported);
    cl.snap.ps.pm_type = ARB_PM_INTERMISSION;
    Arbede_MenuFrame(0);
    Arbede_MenuFrame(0); // repeated intermission frames must not double-count
    assert(Java_com_mukocode_arbede_TouchOverlay_hasStats(NULL, NULL) == JNI_TRUE);
    assert(statPendingMatches == 1 && statPendingWins == 1 && statPendingScore == 15
            && statPendingDeaths == 4 && statPendingBest == 15);

    // Next match starts (leaves intermission), then disconnects mid-match.
    cl.snap.ps.pm_type = 0;
    cl.snap.ps.persistant[ARB_PERS_SCORE] = 7;
    cl.snap.ps.persistant[ARB_PERS_KILLED] = 9;
    cl.snap.ps.persistant[ARB_PERS_RANK] = 2;
    Arbede_MenuFrame(0);
    assert(!statLiveReported);
    clc.state = CA_DISCONNECTED;
    cl.snap.valid = 0;
    Arbede_MenuFrame(0);
    assert(statPendingMatches == 2 && statPendingWins == 1 && statPendingScore == 22
            && statPendingDeaths == 13 && statPendingBest == 15 && !statLiveActive);
}
