// GPL-2.0-or-later. Included only by the Android client's cl_input.c.
#include <jni.h>
#include <pthread.h>

typedef struct {
    float right, forward, yaw, pitch;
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
        JNIEnv *env, jclass type, jint generation, jfloat x, jfloat y, jfloat yaw, jfloat pitch) {
    pthread_mutex_lock(&touchLock);
    if ((touchGeneration & 1u) && touchGeneration == (unsigned)generation) {
        touch.right = x;
        touch.forward = y;
        touch.yaw += yaw;
        touch.pitch += pitch;
    }
    pthread_mutex_unlock(&touchLock);
}

JNIEXPORT void JNICALL Java_com_mukocode_arbede_TouchOverlay_clear(JNIEnv *env, jclass type) {
    pthread_mutex_lock(&touchLock);
    touch = (TouchSample){0};
    pthread_mutex_unlock(&touchLock);
}

static void CL_TouchMove(usercmd_t *cmd) {
    pthread_mutex_lock(&touchLock);
    TouchSample sample = touch;
    touch.yaw = touch.pitch = 0;
    pthread_mutex_unlock(&touchLock);

    // PM_CmdScale uses the largest axis for speed. Preserve radial strength on diagonals.
    float peak = fmaxf(fabsf(sample.right), fabsf(sample.forward));
    if (peak > 0) {
        float scale = 127.0f * fminf(1.0f, hypotf(sample.right, sample.forward)) / peak;
        cmd->rightmove = ClampChar(cmd->rightmove + lroundf(sample.right * scale));
        cmd->forwardmove = ClampChar(cmd->forwardmove + lroundf(sample.forward * scale));
        cmd->buttons &= ~BUTTON_WALKING;
    }
    cl.viewangles[YAW] += sample.yaw;
    cl.viewangles[PITCH] += sample.pitch;
}
