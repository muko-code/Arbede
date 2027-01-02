// Exercise the real Android ADPF bridge (sys_adpf.c) against mock PerformanceHintManager hooks.
#include <assert.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>

#define ADPF_TEST_MOCK 1

typedef struct APerformanceHintManager APerformanceHintManager;
typedef struct APerformanceHintSession APerformanceHintSession;

static int mockManagerMarker = 1;
static int mockSessionMarker = 2;

static int mockReturnNullManager = 0;
static int mockReturnNullSession = 0;
static int32_t mockCurrentTid = 4242;

static int mockCreateCalls = 0;
static int mockCloseCalls = 0;
static int mockUpdateTargetCalls = 0;
static int mockReportCalls = 0;

static int32_t mockLastTid = 0;
static size_t mockLastTidCount = 0;
static int64_t mockLastTargetNanos = 0;
static int64_t mockLastReportedNanos = 0;

static int32_t mock_adpf_gettid(void) {
    return mockCurrentTid;
}

static APerformanceHintManager *mock_APerformanceHint_getManager(void) {
    return mockReturnNullManager ? NULL : (APerformanceHintManager *)&mockManagerMarker;
}

static APerformanceHintSession *mock_APerformanceHint_createSession(
        APerformanceHintManager *manager, const int32_t *threadIds, size_t size, int64_t initialTargetWorkDurationNanos) {
    assert(manager == (APerformanceHintManager *)&mockManagerMarker);
    assert(threadIds != NULL && size == 1);
    mockCreateCalls++;
    mockLastTid = threadIds[0];
    mockLastTidCount = size;
    mockLastTargetNanos = initialTargetWorkDurationNanos;
    return mockReturnNullSession ? NULL : (APerformanceHintSession *)&mockSessionMarker;
}

static int mock_APerformanceHint_updateTargetWorkDuration(
        APerformanceHintSession *session, int64_t targetDurationNanos) {
    assert(session == (APerformanceHintSession *)&mockSessionMarker);
    mockUpdateTargetCalls++;
    mockLastTargetNanos = targetDurationNanos;
    return 0;
}

static int mock_APerformanceHint_reportActualWorkDuration(
        APerformanceHintSession *session, int64_t actualDurationNanos) {
    assert(session == (APerformanceHintSession *)&mockSessionMarker);
    mockReportCalls++;
    mockLastReportedNanos = actualDurationNanos;
    return 0;
}

static void mock_APerformanceHint_closeSession(APerformanceHintSession *session) {
    assert(session == (APerformanceHintSession *)&mockSessionMarker);
    mockCloseCalls++;
}

#include "sys_adpf.c"

static void reset_counters(void) {
    mockReturnNullManager = 0;
    mockReturnNullSession = 0;
    mockCurrentTid = 4242;
    mockCreateCalls = 0;
    mockCloseCalls = 0;
    mockUpdateTargetCalls = 0;
    mockReportCalls = 0;
    mockLastTid = 0;
    mockLastTidCount = 0;
    mockLastTargetNanos = 0;
    mockLastReportedNanos = 0;
}

int main(void) {
    // 1. Target duration math for 60 / 90 / 120 / Unlimited across refresh rates (clamped to active display Hz).
    assert(Sys_ADPF_ComputeTargetNanos(60, 120.0f) == 16666666LL);
    assert(Sys_ADPF_ComputeTargetNanos(90, 120.0f) == 11111111LL);
    assert(Sys_ADPF_ComputeTargetNanos(120, 120.0f) == 8333333LL);
    assert(Sys_ADPF_ComputeTargetNanos(120, 60.0f) == 16666666LL);
    assert(Sys_ADPF_ComputeTargetNanos(90, 60.0f) == 16666666LL);
    assert(Sys_ADPF_ComputeTargetNanos(0, 120.0f) == 8333333LL);
    assert(Sys_ADPF_ComputeTargetNanos(0, 144.0f) == 6944444LL);
    assert(Sys_ADPF_ComputeTargetNanos(0, 0.0f) == 16666666LL);

    // 2. Graceful no-op when PerformanceHintManager is unavailable (API < 31 or unsupported vendor).
    reset_counters();
    mockReturnNullManager = 1;
    Sys_ADPF_Init();
    Sys_ADPF_ReportWorkDuration(5000000LL);
    assert(Sys_ADPF_IsActive() == 0);
    assert(mockCreateCalls == 0 && mockReportCalls == 0);
    Sys_ADPF_Shutdown();

    // 3. Real render thread TID binding, active work reporting, and live target updates.
    reset_counters();
    Sys_ADPF_Init();
    Sys_ADPF_SetTargetFps(90, 120.0f);
    Sys_ADPF_ReportWorkDuration(4200000LL);
    assert(Sys_ADPF_IsActive() == 1);
    assert(Sys_ADPF_SessionTid() == 4242);
    assert(mockCreateCalls == 1 && mockLastTid == 4242 && mockLastTidCount == 1);
    assert(mockLastTargetNanos == 11111111LL);
    assert(mockReportCalls == 1 && mockLastReportedNanos == 4200000LL);

    // Redundant target call does not spam binder IPC; actual change updates target immediately.
    Sys_ADPF_SetTargetFps(90, 120.0f);
    assert(mockUpdateTargetCalls == 0);
    Sys_ADPF_SetTargetFps(120, 120.0f);
    assert(mockUpdateTargetCalls == 1 && mockLastTargetNanos == 8333333LL);
    // Live display refresh drop (e.g., thermal 120 Hz -> 60 Hz) immediately relaxes ADPF target to 16.67 ms.
    Sys_ADPF_SetDisplayRefreshHz(60.0f);
    assert(mockUpdateTargetCalls == 2 && mockLastTargetNanos == 16666666LL);
    assert(Sys_ADPF_GetTargetNanos() == 16666666LL);
    Sys_ADPF_SetDisplayRefreshHz(120.0f);
    assert(mockUpdateTargetCalls == 3 && mockLastTargetNanos == 8333333LL);
    Sys_ADPF_SetTargetFps(0, 144.0f);
    assert(mockUpdateTargetCalls == 4 && mockLastTargetNanos == 6944444LL);
    // ReportWorkDuration2 falls back cleanly to reportActualWorkDuration when API 34+ hooks are absent.
    Sys_ADPF_ReportWorkDuration2(12500000LL, 6200000LL, 6300000LL);
    assert(mockReportCalls == 2 && mockLastReportedNanos == 12500000LL);

    // 4. Render thread TID change recreates session cleanly without leaking the old one.
    mockCurrentTid = 5150;
    Sys_ADPF_ReportWorkDuration(3100000LL);
    assert(mockCloseCalls == 1 && mockCreateCalls == 2);
    assert(Sys_ADPF_SessionTid() == 5150 && mockLastTid == 5150);

    // 5. Pause closes session and suppresses reports; Resume lazily re-binds on next frame.
    Sys_ADPF_Pause();
    assert(Sys_ADPF_IsActive() == 0 && mockCloseCalls == 2);
    Sys_ADPF_ReportWorkDuration(2000000LL);
    assert(mockCreateCalls == 2 && mockReportCalls == 3);
    Sys_ADPF_Resume();
    Sys_ADPF_ReportWorkDuration(2800000LL);
    assert(Sys_ADPF_IsActive() == 1 && mockCreateCalls == 3 && mockReportCalls == 4);
    assert(mockLastReportedNanos == 2800000LL);

    // 6. Shutdown closes active session cleanly.
    Sys_ADPF_Shutdown();
    assert(Sys_ADPF_IsActive() == 0 && mockCloseCalls == 3);

    printf("adpf_test: all assertions passed\n");
    return 0;
}
