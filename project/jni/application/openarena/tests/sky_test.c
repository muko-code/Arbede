// Compile the real sky stage against a GLES state recorder, without a GPU.
#include <assert.h>
#define GL_VERSION_ES_CM_1_0 1
enum { GL_COLOR_ARRAY, qtrue = 1 };
static struct { int integer; } fast, show, *r_fastsky = &fast, *r_showsky = &show;
static struct { int defaultImage; float identityLight; } tr;
static struct material { struct { int outerbox[6]; } sky; } shader;
static struct { struct material *shader; } tess;
static struct { int skyRenderedThisView; } backEnd;
static int colors, draws, clouds;
#define RB_ClipSkyPolygons(input) ((void)0)
#define qglDepthRange(a,b) ((void)0)
#define qglColor3f(r,g,b) ((void)0)
#define qglPushMatrix() ((void)0)
#define GL_State(state) ((void)0)
#define qglTranslatef(x,y,z) ((void)0)
#define qglPopMatrix() ((void)0)
#define R_BuildCloudData(input) ((void)0)
#define RB_StageIteratorGeneric() (clouds++)
#define qglDisableClientState(array) (assert((array) == GL_COLOR_ARRAY), colors = 0)
#define DrawSkyBox(material) (assert(!colors), draws++)

#include "sky_stage.inc"

int main(void) {
    tess.shader = &shader;
    shader.sky.outerbox[0] = 1;
    colors = 1; // A preceding lit surface left its vertex colors enabled.
    RB_StageIteratorSky();
    assert(draws == 1 && clouds == 1 && backEnd.skyRenderedThisView);
    fast.integer = 1;
    RB_StageIteratorSky();
    assert(draws == 1 && clouds == 1);
}
