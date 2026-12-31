// Exercise the patched first-person camera with the VM's real angle math.
#include <assert.h>
#include "../vm/code/cgame/cg_view.c"

cg_t cg;
cgs_t cgs;
vmCvar_t cg_runpitch, cg_runroll, cg_bobup, cg_bobpitch, cg_bobroll;
vmCvar_t r_stereoSeparation, r_stereoAngle;

void CG_Trace(trace_t *result, const vec3_t start, const vec3_t mins, const vec3_t maxs,
              const vec3_t end, int skipNumber, int mask) {
    assert(0 && "Unexpected stereo trace");
}

int main(void) {
    static snapshot_t snap;
    cg.snap = &snap;
    snap.ps.stats[STAT_HEALTH] = 100;
    cg.time = 1000;
    cg_runpitch.value = cg_bobpitch.value = cg_bobroll.value = .002f;
    cg_runroll.value = cg_bobup.value = .005f;
    cg.xyspeed = 320;
    cg.bobfracsin = 1;
    cg.refdefViewAngles[YAW] = 90;
    cg.predictedPlayerState.velocity[1] = 320;
    CG_OffsetFirstPersonView(STEREO_CENTER);
    assert(fabs(cg.refdefViewAngles[PITCH] - 1.28f) < .001f);
    assert(fabs(cg.refdefViewAngles[ROLL] - .64f) < .001f);
    assert(fabs(cg.refdef.vieworg[2] - 1.6f) < .001f);

    VectorClear(cg.predictedPlayerState.velocity);
    cg.xyspeed = cg.bobfracsin = 0;
    cg.damageTime = cg.time - DAMAGE_DEFLECT_TIME;
    cg.v_dmg_pitch = -5;
    cg.predictedPlayerEntity.muzzleFlashTime = cg.time;
    cg.refdefViewAngles[PITCH] = 10;
    CG_OffsetFirstPersonView(STEREO_CENTER);
    assert(cg.refdefViewAngles[PITCH] < 5 && cg.refdefViewAngles[YAW] == 90);
    cg.time += 1000;
    cg.refdefViewAngles[PITCH] = 10;
    CG_OffsetFirstPersonView(STEREO_CENTER);
    assert(cg.refdefViewAngles[PITCH] == 10);
    return 0;
}
