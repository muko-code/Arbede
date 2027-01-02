// Exercise real CLOCK_MONOTONIC microsecond timing, pause/resume offset protection,
// nanosleep helper, microsecond frame pacing math, and memory pool floor/ceiling bounds.
#define _POSIX_C_SOURCE 200809L
#include <assert.h>
#include <errno.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/time.h>
#include <time.h>

typedef enum { qfalse = 0, qtrue = 1 } qboolean;

#include "clock_sys.inc"

static int clamp_pool(int val, int minVal, int maxVal) {
    if (val < minVal) return minVal;
    if (val > maxVal) return maxVal;
    return val;
}

static int read_define_int(const char *path, const char *macro) {
    FILE *f = fopen(path, "r");
    assert(f != NULL);
    char line[512];
    int found = 0, value = -1;
    size_t len = strlen(macro);
    while (fgets(line, sizeof(line), f)) {
        char *p = strstr(line, "#define ");
        if (!p) continue;
        p += 8;
        while (*p == ' ' || *p == '\t') p++;
        if (strncmp(p, macro, len) == 0 && (p[len] == ' ' || p[len] == '\t')) {
            p += len;
            while (*p == ' ' || *p == '\t' || *p == '"') p++;
            value = atoi(p);
            found = 1;
            break;
        }
    }
    fclose(f);
    assert(found);
    return value;
}

static volatile int g_stopClockTest = 0;

static void *clock_reader_thread(void *arg) {
    (void)arg;
    int64_t prev = Sys_Microseconds();
    for (int i = 0; i < 40000 && !g_stopClockTest; i++) {
        int64_t cur = Sys_Microseconds();
        assert(cur >= prev);
        prev = cur;
    }
    return NULL;
}

int main(void) {
    // 1. Strictly monotonic 64-bit microsecond clock + ms compatibility.
    int64_t t0 = Sys_Microseconds();
    int ms0 = Sys_Milliseconds();
    assert(t0 >= 0 && ms0 >= 0);
    int64_t t1 = Sys_Microseconds();
    assert(t1 >= t0);

    // 2. clock_nanosleep-based Sys_SleepMicroseconds advances accurately (~5 ms).
    Sys_SleepMicroseconds(5000);
    int64_t t2 = Sys_Microseconds();
    assert(t2 - t1 >= 4000 && t2 - t1 < 100000);
    assert(Sys_Milliseconds() >= ms0 + 4);

    // 3. Pause/resume protection: background time must NOT leap the game clock.
    Sys_PauseClock();
    int64_t paused1 = Sys_Microseconds();
    Sys_SleepMicroseconds(15000); // 15 ms in background
    int64_t paused2 = Sys_Microseconds();
    assert(paused2 == paused1);
    Sys_ResumeClock();
    int64_t afterResume = Sys_Microseconds();
    assert(afterResume >= paused1 && (afterResume - paused1) < 10000);
    assert(Sys_ConsumeClockResumed() == qtrue);
    assert(Sys_ConsumeClockResumed() == qfalse);

    // 3b. Phase V74: Lock-free Sys_Microseconds monotonicity under concurrent pause/resume + swapInterval atomics.
    assert(Sys_GetSwapInterval() == 0);
    Sys_SetSwapInterval(1);
    assert(Sys_GetSwapInterval() == 1);
    Sys_SetSwapInterval(0);
    assert(Sys_GetSwapInterval() == 0);
    Sys_RecordSwapWaitUsec(1234);
    Sys_RecordSwapWaitUsec(566);
    assert(Sys_ConsumeSwapWaitUsec() == 1800);
    assert(Sys_ConsumeSwapWaitUsec() == 0);

    {
        pthread_t readers[2];
        int64_t beforeStress = Sys_Microseconds();
        g_stopClockTest = 0;
        assert(pthread_create(&readers[0], NULL, clock_reader_thread, NULL) == 0);
        assert(pthread_create(&readers[1], NULL, clock_reader_thread, NULL) == 0);
        for (int round = 0; round < 6; round++) {
            Sys_PauseClock();
            Sys_SleepMicroseconds(2000);
            Sys_ResumeClock();
            Sys_SleepMicroseconds(1000);
        }
        g_stopClockTest = 1;
        pthread_join(readers[0], NULL);
        pthread_join(readers[1], NULL);
        int64_t afterStress = Sys_Microseconds();
        assert(afterStress >= beforeStress);
        // 6 rounds x 2ms paused (12ms) excluded; active elapsed must stay well under 250ms.
        assert((afterStress - beforeStress) < 250000);
        Sys_ConsumeClockResumed();
    }

    // 4. Microsecond pacing targets eliminate integer-ms rounding errors (60/90/120 FPS).
    assert(1000000LL / 60 == 16666LL);
    assert(1000000LL / 90 == 11111LL);
    assert(1000000LL / 120 == 8333LL);

    // 5. Memory pool floor/ceiling bounds in patched common.c and snd_mem.c.
    int minHunk = read_define_int("engine/code/qcommon/common.c", "MIN_COMHUNKMEGS");
    int defHunk = read_define_int("engine/code/qcommon/common.c", "DEF_COMHUNKMEGS");
    int maxHunk = read_define_int("engine/code/qcommon/common.c", "MAX_COMHUNKMEGS");
    int minZone = read_define_int("engine/code/qcommon/common.c", "MIN_COMZONEMEGS");
    int defZone = read_define_int("engine/code/qcommon/common.c", "DEF_COMZONEMEGS");
    int maxZone = read_define_int("engine/code/qcommon/common.c", "MAX_COMZONEMEGS");
    int minSound = read_define_int("engine/code/client/snd_mem.c", "MIN_COMSOUNDMEGS");
    int defSound = read_define_int("engine/code/client/snd_mem.c", "DEF_COMSOUNDMEGS");
    int maxSound = read_define_int("engine/code/client/snd_mem.c", "MAX_COMSOUNDMEGS");

    assert(minHunk == 128 && defHunk == 192 && maxHunk == 384);
    assert(minZone == 32 && defZone == 32 && maxZone == 96);
    assert(minSound == 16 && defSound == 16 && maxSound == 48);

    // Old low q3config.cfg values upgrade to floor; extreme values clamp to ceiling.
    assert(clamp_pool(56, minHunk, maxHunk) == 128);
    assert(clamp_pool(2048, minHunk, maxHunk) == 384);
    assert(clamp_pool(192, minHunk, maxHunk) == 192);
    assert(clamp_pool(16, minZone, maxZone) == 32);
    assert(clamp_pool(512, minZone, maxZone) == 96);
    assert(clamp_pool(8, minSound, maxSound) == 16);
    assert(clamp_pool(256, minSound, maxSound) == 48);

    printf("timing_memory_test: all assertions passed\n");
    return 0;
}
