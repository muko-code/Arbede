// GPL-2.0-or-later. Included only by the Android client's cl_input.c.
#include <jni.h>
#include <math.h>
#include <pthread.h>

// Bit positions match ControlConfig. No Android pointer is turned into a key.
enum {
    TOUCH_FIRE = 1, TOUCH_JUMP = 2, TOUCH_CROUCH = 4, TOUCH_ZOOM = 8,
    TOUCH_SCORES = 16, TOUCH_PREV = 32, TOUCH_NEXT = 64, TOUCH_PAUSE = 128,
    TOUCH_LEFT_FIRE = 256
};

// Per-frame burst safety caps so resume/hitch accumulations never flip the camera.
#define GYRO_MAX_YAW_PER_FRAME   90.0f
#define GYRO_MAX_PITCH_PER_FRAME 45.0f

typedef struct {
    float right, forward, yaw, pitch;
    float gyroYaw, gyroPitch;
    unsigned held, tapped;
    int weaponSteps;
} TouchSample;

static pthread_mutex_t touchLock = PTHREAD_MUTEX_INITIALIZER;
static TouchSample touch;
// Odd generations accept input. A menu round trip invalidates stale UI events.
static unsigned touchGeneration;

void CL_UpdateTouchMode(void) {
    int active = clc.state == CA_ACTIVE && Key_GetCatcher() == 0 && !clc.demoplaying;
    pthread_mutex_lock(&touchLock);
    if ((touchGeneration & 1u) != (unsigned)active) {
        ++touchGeneration;
        touch = (TouchSample){0};
    }
    pthread_mutex_unlock(&touchLock);
}

JNIEXPORT jint JNICALL Java_com_mukocode_arbede_TouchOverlay_generation(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&touchLock);
    jint generation = (jint)touchGeneration;
    pthread_mutex_unlock(&touchLock);
    return generation;
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_submit(
        JNIEnv *env, jclass type, jint generation, jfloat x, jfloat y, jfloat yaw, jfloat pitch, jint buttons) {
    if (!isfinite(x) || !isfinite(y) || !isfinite(yaw) || !isfinite(pitch)) return;
    pthread_mutex_lock(&touchLock);
    if ((touchGeneration & 1u) && touchGeneration == (unsigned)generation) {
        unsigned pressed = (unsigned)buttons & ~touch.held;
        if (pressed & TOUCH_PAUSE) {
            touch = (TouchSample){ .held = TOUCH_PAUSE };
        } else if (!(touch.held & TOUCH_PAUSE)) {
            touch.held = buttons;
            // Preserve a complete down/up pair between two command frames.
            touch.tapped |= pressed & (TOUCH_FIRE | TOUCH_LEFT_FIRE | TOUCH_JUMP | TOUCH_CROUCH);
            if ((pressed & TOUCH_NEXT) && touch.weaponSteps < 16) ++touch.weaponSteps;
            if ((pressed & TOUCH_PREV) && touch.weaponSteps > -16) --touch.weaponSteps;
            touch.right = x;
            touch.forward = y;
            touch.yaw += yaw;
            touch.pitch += pitch;
        }
    }
    pthread_mutex_unlock(&touchLock);
}

// Dedicated Zero-GC float gyroscope accumulator. Runs on the 200 Hz sensor thread
// without touching virtual buttons, stick axes, or touch-look state.
JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_submitGyro(
        JNIEnv *env, jclass type, jint generation, jfloat yaw, jfloat pitch) {
    if (!isfinite(yaw) || !isfinite(pitch)) return;
    pthread_mutex_lock(&touchLock);
    if ((touchGeneration & 1u) && touchGeneration == (unsigned)generation
            && !(touch.held & TOUCH_PAUSE)) {
        touch.gyroYaw += yaw;
        touch.gyroPitch += pitch;
    }
    pthread_mutex_unlock(&touchLock);
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_clear(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&touchLock);
    touch = (TouchSample){0};
    pthread_mutex_unlock(&touchLock);
}

// Engine thread only, before CL_SendCmd's paused/disconnected early returns.
// Never enter a VM under the mutex: opening a menu calls Key_SetCatcher.
static void CL_TouchActions(void) {
    static unsigned delivered;
    pthread_mutex_lock(&touchLock);
    unsigned held = touch.held;
    int steps = touch.weaponSteps;
    touch.weaponSteps = 0;
    if (held & TOUCH_PAUSE) touch = (TouchSample){0};
    pthread_mutex_unlock(&touchLock);

    if (cgvm && clc.state == CA_ACTIVE) {
        unsigned changed = held ^ delivered;
        if (changed & TOUCH_ZOOM) Cmd_ExecuteString(held & TOUCH_ZOOM ? "+zoom" : "-zoom");
        if (changed & TOUCH_SCORES) Cmd_ExecuteString(held & TOUCH_SCORES ? "+scores" : "-scores");
        while (steps != 0) {
            Cmd_ExecuteString(steps > 0 ? "weapnext" : "weapprev");
            steps += steps > 0 ? -1 : 1;
        }
        delivered = held & (TOUCH_ZOOM | TOUCH_SCORES);
    } else {
        delivered = 0;
    }
    if ((held & TOUCH_PAUSE) && uivm)
        VM_Call(uivm, UI_SET_ACTIVE_MENU, UIMENU_INGAME);
}

static void CL_TouchMove(usercmd_t *cmd) {
    pthread_mutex_lock(&touchLock);
    TouchSample sample = touch;
    touch.yaw = touch.pitch = 0;
    touch.gyroYaw = touch.gyroPitch = 0;
    touch.tapped = 0;
    pthread_mutex_unlock(&touchLock);

    unsigned actions = sample.held | sample.tapped;
    if (actions & (TOUCH_FIRE | TOUCH_LEFT_FIRE)) cmd->buttons |= BUTTON_ATTACK;
    if (actions & TOUCH_JUMP) cmd->upmove = 127;
    else if (actions & TOUCH_CROUCH) cmd->upmove = -127;

    // PM_CmdScale uses the largest axis for speed. Preserve radial strength on diagonals.
    float peak = fmaxf(fabsf(sample.right), fabsf(sample.forward));
    if (peak > 0) {
        float scale = 127.0f * fminf(1.0f, hypotf(sample.right, sample.forward)) / peak;
        cmd->rightmove = ClampChar(cmd->rightmove + lroundf(sample.right * scale));
        cmd->forwardmove = ClampChar(cmd->forwardmove + lroundf(sample.forward * scale));
        cmd->buttons &= ~BUTTON_WALKING;
    }

    float gyroYaw = sample.gyroYaw;
    if (gyroYaw > GYRO_MAX_YAW_PER_FRAME) gyroYaw = GYRO_MAX_YAW_PER_FRAME;
    else if (gyroYaw < -GYRO_MAX_YAW_PER_FRAME) gyroYaw = -GYRO_MAX_YAW_PER_FRAME;
    float gyroPitch = sample.gyroPitch;
    if (gyroPitch > GYRO_MAX_PITCH_PER_FRAME) gyroPitch = GYRO_MAX_PITCH_PER_FRAME;
    else if (gyroPitch < -GYRO_MAX_PITCH_PER_FRAME) gyroPitch = -GYRO_MAX_PITCH_PER_FRAME;

    cl.viewangles[YAW] += sample.yaw + gyroYaw;
    cl.viewangles[PITCH] += sample.pitch + gyroPitch;
}
