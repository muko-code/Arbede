// Minimal engine types for exercising the actual JNI buffer without Android.
#include <assert.h>
#include <math.h>
#include <stdio.h>
#include <string.h>

enum { PITCH, YAW, CA_ACTIVE, UI_SET_ACTIVE_MENU, UIMENU_INGAME };
enum { BUTTON_ATTACK = 1, BUTTON_WALKING = 16 };
typedef struct { signed char rightmove, forwardmove, upmove; int buttons; } usercmd_t;
static struct { int state, demoplaying; } clc;
static struct { float viewangles[2]; } cl;
static int catcher;
static int Key_GetCatcher(void) { return catcher; }
static int ClampChar(int n) { return n > 127 ? 127 : n < -127 ? -127 : n; }

static int cgvm = 1, uivm = 2, zoom, scores, weapons, menus;
static void Cmd_ExecuteString(const char *text) {
    if (!strcmp(text, "+zoom")) ++zoom;
    else if (!strcmp(text, "-zoom")) --zoom;
    else if (!strcmp(text, "+scores")) ++scores;
    else if (!strcmp(text, "-scores")) --scores;
    else if (!strcmp(text, "weapnext")) ++weapons;
    else if (!strcmp(text, "weapprev")) --weapons;
    else assert(0);
}

static void VM_Call(int vm, int op, int menu);
#include "../arbede_input.h"

static void VM_Call(int vm, int op, int menu) {
    assert(vm == uivm && op == UI_SET_ACTIVE_MENU && menu == UIMENU_INGAME);
    ++menus;
    catcher = 1;
    CL_UpdateTouchMode();
}

static int mode(void) {
    CL_UpdateTouchMode();
    return Java_com_mukocode_arbede_TouchOverlay_generation(NULL, NULL);
}

static void drag(int generation) {
    Java_com_mukocode_arbede_TouchOverlay_submit(NULL, NULL, generation, .6f, .8f, -8, 4, 0);
}

static usercmd_t frame(void) {
    CL_TouchActions();
    usercmd_t cmd = {0};
    CL_TouchMove(&cmd);
    return cmd;
}

static void stationary(void) {
    usercmd_t cmd = frame();
    assert(!cmd.forwardmove && !cmd.rightmove && !cmd.upmove && !cmd.buttons);
    assert(!zoom && !scores);
    assert(cl.viewangles[YAW] == -16 && cl.viewangles[PITCH] == 8);
}

static void press(int game, unsigned mask) {
    Java_com_mukocode_arbede_TouchOverlay_submit(NULL, NULL, game, 0, 0, 0, 0, mask);
}

static void actions(void) {
    int game = mode();
    unsigned held = TOUCH_FIRE | TOUCH_ZOOM | TOUCH_SCORES;
    press(game, held | TOUCH_JUMP | TOUCH_NEXT);
    usercmd_t cmd = frame();
    assert((cmd.buttons & BUTTON_ATTACK) && cmd.upmove == 127 && zoom == 1 && scores == 1);
    cmd = frame();
    assert(cmd.upmove == 127 && weapons == 1 && zoom == 1 && scores == 1);
    press(game, held | TOUCH_CROUCH | TOUCH_PREV);
    assert(frame().upmove == -127 && weapons == 0);
    press(game, TOUCH_LEFT_FIRE);
    assert((frame().buttons & BUTTON_ATTACK) && !zoom && !scores);
    press(game, 0);
    stationary();

    // A shot and a jump shorter than the command interval still get one frame.
    press(game, TOUCH_JUMP | TOUCH_FIRE);
    press(game, 0);
    cmd = frame();
    assert(cmd.upmove == 127 && (cmd.buttons & BUTTON_ATTACK));
    stationary();

    press(game, held | TOUCH_CROUCH);
    frame();
    Java_com_mukocode_arbede_TouchOverlay_clear(NULL, NULL);
    stationary();
    press(game, held | TOUCH_JUMP);
    frame();
    catcher = 1;
    assert(!(mode() & 1));
    stationary();
    catcher = 0;
    game = mode();
    press(game, held | TOUCH_JUMP);
    frame();
    press(game, TOUCH_PAUSE);
    stationary();
    assert(menus == 1 && !(mode() & 1));
    stationary();
    assert(menus == 1);
    catcher = 0;
}

static void gyroscope(void) {
    clc.state = CA_ACTIVE;
    catcher = 0;
    int game = mode();
    assert(game & 1);
    float baseYaw = cl.viewangles[YAW];
    float basePitch = cl.viewangles[PITCH];

    // Sub-degree 200 Hz samples accumulate losslessly in float without touching stick/buttons.
    Java_com_mukocode_arbede_TouchOverlay_submit(NULL, NULL, game, 0.5f, 0.0f, -1.25f, 0.75f, TOUCH_FIRE);
    for (int i = 0; i < 4; i++) {
        Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game, 0.0625f, -0.03125f);
    }
    // Non-finite samples must be ignored without corrupting accumulation.
    Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game, NAN, INFINITY);
    usercmd_t cmd = frame();
    assert((cmd.buttons & BUTTON_ATTACK) && cmd.rightmove == 64);
    assert(fabsf(cl.viewangles[YAW] - (baseYaw - 1.25f + 0.25f)) < 0.0001f);
    assert(fabsf(cl.viewangles[PITCH] - (basePitch + 0.75f - 0.125f)) < 0.0001f);

    // Consumed gyro deltas do not repeat on the next frame.
    float afterYaw = cl.viewangles[YAW], afterPitch = cl.viewangles[PITCH];
    frame();
    assert(cl.viewangles[YAW] == afterYaw && cl.viewangles[PITCH] == afterPitch);

    // Per-frame burst safety clamps prevent extreme stall jumps from flipping the camera.
    Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game, 240.0f, -180.0f);
    frame();
    assert(fabsf(cl.viewangles[YAW] - (afterYaw + GYRO_MAX_YAW_PER_FRAME)) < 0.0001f);
    assert(fabsf(cl.viewangles[PITCH] - (afterPitch - GYRO_MAX_PITCH_PER_FRAME)) < 0.0001f);

    // clear() (pause) and stale generations drop pending gyro deltas cleanly.
    afterYaw = cl.viewangles[YAW];
    afterPitch = cl.viewangles[PITCH];
    Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game, 10.0f, 5.0f);
    Java_com_mukocode_arbede_TouchOverlay_clear(NULL, NULL);
    frame();
    assert(cl.viewangles[YAW] == afterYaw && cl.viewangles[PITCH] == afterPitch);

    Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game + 2, 10.0f, 5.0f);
    frame();
    assert(cl.viewangles[YAW] == afterYaw && cl.viewangles[PITCH] == afterPitch);

    // TOUCH_PAUSE drops gyro input until resume.
    press(game, TOUCH_PAUSE);
    Java_com_mukocode_arbede_TouchOverlay_submitGyro(NULL, NULL, game, 15.0f, 8.0f);
    frame();
    assert(cl.viewangles[YAW] == afterYaw && cl.viewangles[PITCH] == afterPitch);
    catcher = 0;
}

int main(void) {
    assert(!(mode() & 1));
    clc.state = CA_ACTIVE;
    int game = mode();
    assert(game & 1);
    for (int axis = 0; axis < 2; axis++) {
        usercmd_t run = { .buttons = BUTTON_WALKING };
        Java_com_mukocode_arbede_TouchOverlay_submit(NULL, NULL, game, axis, 1 - axis, 0, 0, 0);
        CL_TouchMove(&run);
        assert(run.rightmove == axis * 127 && run.forwardmove == (1 - axis) * 127);
        assert(!(run.buttons & BUTTON_WALKING));
    }
    drag(game);
    drag(game);
    usercmd_t cmd = frame();
    assert(cmd.rightmove == 95 && cmd.forwardmove == 127);
    assert(frame().forwardmove == 127);
    assert(cl.viewangles[YAW] == -16 && cl.viewangles[PITCH] == 8);

    drag(game);
    Java_com_mukocode_arbede_TouchOverlay_clear(NULL, NULL);
    stationary();
    drag(game);
    catcher = 1;
    assert(!(mode() & 1));
    stationary();
    catcher = 0;
    int resumed = mode();
    assert((resumed & 1) && resumed != game);
    drag(game); // Late submit from the previous menu generation.
    stationary();
    drag(resumed);
    clc.state = 0;
    assert(!(mode() & 1));
    stationary();
    clc.state = CA_ACTIVE;
    actions();
    gyroscope();
    puts("Native touch bridge, float gyro accumulator, and HUD actions passed");
}
