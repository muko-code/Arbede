// Minimal engine types for exercising the actual JNI buffer without Android.
#include <assert.h>
#include <math.h>
#include <stdio.h>

enum { PITCH, YAW, CA_ACTIVE, BUTTON_WALKING = 16 };
typedef struct { signed char rightmove, forwardmove; int buttons; } usercmd_t;
static struct { int state, demoplaying; } clc;
static struct { float viewangles[2]; } cl;
static int catcher;
static int Key_GetCatcher(void) { return catcher; }
static int ClampChar(int n) { return n > 127 ? 127 : n < -127 ? -127 : n; }

#include "../arbede_input.h"

static int mode(void) {
    CL_UpdateTouchMode();
    return Java_com_mukocode_arbede_TouchOverlay_generation(NULL, NULL);
}

static void drag(int generation) {
    Java_com_mukocode_arbede_TouchOverlay_submit(NULL, NULL, generation, .6f, .8f, -8, 4);
}

static usercmd_t frame(void) {
    usercmd_t cmd = {0};
    CL_TouchMove(&cmd);
    return cmd;
}

static void stationary(void) {
    usercmd_t cmd = frame();
    assert(!cmd.forwardmove && !cmd.rightmove);
    assert(cl.viewangles[YAW] == -16 && cl.viewangles[PITCH] == 8);
}

int main(void) {
    assert(!(mode() & 1));
    clc.state = CA_ACTIVE;
    int game = mode();
    assert(game & 1);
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
    puts("Native touch bridge passed");
}
