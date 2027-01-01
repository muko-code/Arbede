// Compile the real GLES 2/3 + VBO backend (tr_gles2.c) against a mock GLES state recorder, without a GPU.
#include <assert.h>
#include <math.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <string.h>

#define GLES2_TEST_MOCK 1
#define USE_GLES2 1

typedef unsigned int GLenum;
typedef unsigned char GLboolean;
typedef unsigned int GLbitfield;
typedef signed char GLbyte;
typedef short GLshort;
typedef int GLint;
typedef int GLsizei;
typedef unsigned char GLubyte;
typedef unsigned short GLushort;
typedef unsigned int GLuint;
typedef float GLfloat;
typedef float GLclampf;
typedef char GLchar;
typedef ptrdiff_t GLsizeiptr;
typedef void GLvoid;

enum {
	GL_FALSE = 0,
	GL_TRUE = 1,
	GL_TRIANGLES = 0x0004,
	GL_TRIANGLE_STRIP = 0x0005,
	GL_TRIANGLE_FAN = 0x0006,
	GL_LESS = 0x0201,
	GL_GREATER = 0x0204,
	GL_GEQUAL = 0x0206,
	GL_SHORT = 0x1402,
	GL_UNSIGNED_BYTE = 0x1401,
	GL_UNSIGNED_SHORT = 0x1403,
	GL_FLOAT = 0x1406,
	GL_TEXTURE_2D = 0x0DE1,
	GL_REPLACE = 0x1E01,
	GL_VERSION = 0x1F02,
	GL_TEXTURE0 = 0x84C0,
	GL_TEXTURE1 = 0x84C1,
	GL_ARRAY_BUFFER = 0x8892,
	GL_ELEMENT_ARRAY_BUFFER = 0x8893,
	GL_STREAM_DRAW = 0x88E0,
	GL_STATIC_DRAW = 0x88E4,
	GL_FRAGMENT_SHADER = 0x8B30,
	GL_VERTEX_SHADER = 0x8B31,
	GL_COMPILE_STATUS = 0x8B81,
	GL_LINK_STATUS = 0x8B82
};

typedef struct {
	const char *versionStr;
	int genBuffersCalls;
	int deleteBuffersCalls;
	int bufferDataStaticCalls;
	int bufferDataStreamCalls;
	int programsCreated;
	int programsDeleted;
	int drawElementsCalls;
	int drawArraysCalls;
	GLuint boundArrayBuffer;
	GLuint boundElementBuffer;
	GLuint activeProgram;
	int attribEnabled[8];
	const void *lastDrawElementsIndices;
	GLsizei lastDrawElementsCount;
	GLenum lastDrawArraysMode;
	GLsizei lastDrawArraysCount;
	GLfloat lastColorAttrib[4];
	int lastColorAttribSet;
	GLfloat lastMvp[16];
	GLfloat lastClipPlane[4];
	int lastClipUniformSet;
	char lastVertexSrc[1024];
	char lastFragmentSrc[1280];
	GLuint nextId;
} MockGL;

static MockGL mgl;

static const GLubyte *glGetString(GLenum name) {
	if (name == GL_VERSION) return (const GLubyte *)mgl.versionStr;
	return (const GLubyte *)"";
}
static void glEnable(GLenum cap) { (void)cap; }
static void glDisable(GLenum cap) { (void)cap; }
static void glActiveTexture(GLenum tex) { (void)tex; }
static void glGetFloatv(GLenum pname, GLfloat *params) { (void)pname; if (params) *params = 0.0f; }
static void glGenBuffers(GLsizei n, GLuint *bufs) {
	mgl.genBuffersCalls += n;
	for (GLsizei i = 0; i < n; i++) bufs[i] = ++mgl.nextId;
}
static void glDeleteBuffers(GLsizei n, const GLuint *bufs) {
	mgl.deleteBuffersCalls += n;
	(void)bufs;
}
static void glBindBuffer(GLenum target, GLuint buf) {
	if (target == GL_ARRAY_BUFFER) mgl.boundArrayBuffer = buf;
	else if (target == GL_ELEMENT_ARRAY_BUFFER) mgl.boundElementBuffer = buf;
}
static void glBufferData(GLenum target, GLsizeiptr size, const void *data, GLenum usage) {
	(void)target; (void)size; (void)data;
	if (usage == GL_STATIC_DRAW) mgl.bufferDataStaticCalls++;
	else if (usage == GL_STREAM_DRAW) mgl.bufferDataStreamCalls++;
}
static GLuint glCreateShader(GLenum type) { (void)type; return ++mgl.nextId; }
static void glShaderSource(GLuint shader, GLsizei count, const GLchar *const *str, const GLint *len) {
	(void)shader; (void)count; (void)len;
	if (strstr(str[0], "gl_Position")) {
		strncpy(mgl.lastVertexSrc, str[0], sizeof(mgl.lastVertexSrc) - 1);
	} else {
		strncpy(mgl.lastFragmentSrc, str[0], sizeof(mgl.lastFragmentSrc) - 1);
	}
}
static void glCompileShader(GLuint s) { (void)s; }
static void glGetShaderiv(GLuint s, GLenum pname, GLint *params) { (void)s; (void)pname; *params = GL_TRUE; }
static void glGetShaderInfoLog(GLuint s, GLsizei maxLen, GLsizei *len, GLchar *log) {
	(void)s; (void)maxLen; if (len) *len = 0; if (log) log[0] = '\0';
}
static void glDeleteShader(GLuint s) { (void)s; }
static GLuint glCreateProgram(void) { mgl.programsCreated++; return ++mgl.nextId; }
static void glAttachShader(GLuint p, GLuint s) { (void)p; (void)s; }
static void glBindAttribLocation(GLuint p, GLuint idx, const GLchar *name) { (void)p; (void)idx; (void)name; }
static void glLinkProgram(GLuint p) { (void)p; }
static void glGetProgramiv(GLuint p, GLenum pname, GLint *params) { (void)p; (void)pname; *params = GL_TRUE; }
static void glGetProgramInfoLog(GLuint p, GLsizei maxLen, GLsizei *len, GLchar *log) {
	(void)p; (void)maxLen; if (len) *len = 0; if (log) log[0] = '\0';
}
static void glDeleteProgram(GLuint p) { (void)p; mgl.programsDeleted++; }
static void glUseProgram(GLuint p) { mgl.activeProgram = p; }
static GLint glGetUniformLocation(GLuint p, const GLchar *name) {
	(void)p;
	if (strcmp(name, "u_MVP") == 0) return 1;
	if (strcmp(name, "u_MV") == 0) return 2;
	if (strcmp(name, "u_ClipPlane") == 0) return 3;
	if (strcmp(name, "u_Tex0") == 0) return 4;
	if (strcmp(name, "u_Tex1") == 0) return 5;
	return -1;
}
static void glUniform1i(GLint loc, GLint v) { (void)loc; (void)v; }
static void glUniform4fv(GLint loc, GLsizei count, const GLfloat *v) {
	(void)count;
	if (loc == 3) {
		memcpy(mgl.lastClipPlane, v, 4 * sizeof(GLfloat));
		mgl.lastClipUniformSet = 1;
	}
}
static void glUniformMatrix4fv(GLint loc, GLsizei count, GLboolean transpose, const GLfloat *v) {
	(void)count; (void)transpose;
	if (loc == 1) memcpy(mgl.lastMvp, v, 16 * sizeof(GLfloat));
}
static void glEnableVertexAttribArray(GLuint idx) { mgl.attribEnabled[idx] = 1; }
static void glDisableVertexAttribArray(GLuint idx) { mgl.attribEnabled[idx] = 0; }
static void glVertexAttribPointer(GLuint idx, GLint size, GLenum type, GLboolean norm, GLsizei stride, const void *ptr) {
	(void)idx; (void)size; (void)type; (void)norm; (void)stride;
	// Verify every vertex attribute is sourced from a GPU VBO (non-zero bound VBO, offset < struct size).
	assert(mgl.boundArrayBuffer != 0);
	assert((uintptr_t)ptr < 64);
}
static void glVertexAttrib4fv(GLuint idx, const GLfloat *v) {
	if (idx == 1) {
		memcpy(mgl.lastColorAttrib, v, 4 * sizeof(GLfloat));
		mgl.lastColorAttribSet = 1;
	}
}
static void glDrawElements(GLenum mode, GLsizei count, GLenum type, const void *indices) {
	assert(mode == GL_TRIANGLES);
	assert(type == GL_UNSIGNED_SHORT);
	assert(mgl.activeProgram != 0);
	assert(mgl.boundArrayBuffer != 0);
	assert(mgl.boundElementBuffer != 0);
	mgl.drawElementsCalls++;
	mgl.lastDrawElementsCount = count;
	mgl.lastDrawElementsIndices = indices;
}
static void glDrawArrays(GLenum mode, GLint first, GLsizei count) {
	(void)first;
	assert(mgl.activeProgram != 0);
	assert(mgl.boundArrayBuffer != 0);
	assert(mgl.boundElementBuffer == 0);
	mgl.drawArraysCalls++;
	mgl.lastDrawArraysMode = mode;
	mgl.lastDrawArraysCount = count;
}

#include "tr_gles2.c"

static void reset_mock(const char *ver) {
	memset(&mgl, 0, sizeof(mgl));
	mgl.versionStr = ver;
}

int main(void) {
	// 1. GLES 3.0 detection, shader precision qualifiers, and streaming VBO ring creation.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 1);
	assert(strstr(GLES2_PipelineInfo(), "GLES 3.0") != NULL);
	assert(mgl.programsCreated == 3);
	assert(strstr(mgl.lastVertexSrc, "precision highp float;") != NULL);
	assert(strstr(mgl.lastFragmentSrc, "GL_FRAGMENT_PRECISION_HIGH") != NULL);
	assert(strstr(mgl.lastFragmentSrc, "precision mediump float;") != NULL);

	// 2. Matrix stack (Ortho + Push/Pop + Translatef) and eye-space portal clip plane.
	GLES2_MatrixMode(GL_PROJECTION);
	GLES2_LoadIdentity();
	GLES2_Ortho(0.0f, 640.0f, 480.0f, 0.0f, 0.0f, 1.0f);
	GLES2_MatrixMode(GL_MODELVIEW);
	GLES2_LoadIdentity();
	GLES2_PushMatrix();
	GLES2_Translatef(10.0f, 20.0f, 30.0f);
	GLfloat projRead[16], mvRead[16];
	GLES2_GetFloatv(GL_PROJECTION_MATRIX, projRead);
	GLES2_GetFloatv(GL_MODELVIEW_MATRIX, mvRead);
	assert(fabsf(projRead[0] - (2.0f / 640.0f)) < 1e-5f);
	assert(fabsf(mvRead[12] - 10.0f) < 1e-5f && fabsf(mvRead[14] - 30.0f) < 1e-5f);
	const GLfloat planeEq[4] = { 0.0f, 0.0f, 1.0f, 5.0f };
	GLES2_ClipPlane(GL_CLIP_PLANE0, planeEq);
	GLES2_Enable(GL_CLIP_PLANE0);

	// 3. Dynamic streaming VBO+IBO draw with constant color (skybox hotfix preservation) and clip plane.
	const GLfloat verts[12] = { 0,0,0, 10,0,0, 10,10,0, 0,10,0 };
	const GLfloat uvs[8] = { 0,0, 1,0, 1,1, 0,1 };
	const unsigned int idx[6] = { 0,1,2, 0,2,3 };
	GLES2_Color3f(0.5f, 0.6f, 0.7f);
	GLES2_DisableClientState(GL_COLOR_ARRAY);
	GLES2_EnableClientState(GL_VERTEX_ARRAY);
	GLES2_ClientActiveTexture(GL_TEXTURE0);
	GLES2_EnableClientState(GL_TEXTURE_COORD_ARRAY);
	GLES2_VertexPointer(3, GL_FLOAT, 0, verts);
	GLES2_TexCoordPointer(2, GL_FLOAT, 0, uvs);
	GLES2_DrawElements(6, idx, 4);
	assert(mgl.drawElementsCalls == 1);
	assert(mgl.lastDrawElementsCount == 6);
	assert(mgl.lastColorAttribSet == 1);
	assert(fabsf(mgl.lastColorAttrib[0] - 0.5f) < 1e-4f);
	assert(mgl.lastClipUniformSet == 1);
	assert(fabsf(mgl.lastClipPlane[3] - (5.0f - 30.0f)) < 1e-4f);
	assert(strstr(mgl.lastFragmentSrc, "v_ClipDist") != NULL);

	GLES2_Disable(GL_CLIP_PLANE0);
	GLES2_PopMatrix();

	// 4. GL_SHORT vertex draw path (used by renderer_oa/tr_bloom.c) via streaming VBO.
	const GLshort quadVerts[8] = { 0, 0, 0, 480, 640, 480, 640, 0 };
	GLES2_VertexPointer(2, GL_SHORT, 0, quadVerts);
	GLES2_DrawArrays(GL_TRIANGLE_FAN, 0, 4);
	assert(mgl.drawArraysCalls == 1);
	assert(mgl.lastDrawArraysMode == GL_TRIANGLE_FAN);
	assert(mgl.lastDrawArraysCount == 4);

	// 5. Static world BSP VBO/IBO upload (GL_STATIC_DRAW) & direct static IBO + batched draw.
	gles2Vert_t bspVerts[4];
	memset(bspVerts, 0, sizeof(bspVerts));
	for (int i = 0; i < 4; i++) {
		bspVerts[i].xyz[0] = (GLfloat)i;
		bspVerts[i].rgba[0] = bspVerts[i].rgba[1] = bspVerts[i].rgba[2] = bspVerts[i].rgba[3] = 255;
	}
	const int bspIdx[6] = { 0, 1, 2, 0, 2, 3 };
	int chunk = -1, firstVert = -1, firstIndex = -1;
	assert(GLES2_WorldVBO_BeginBuild() == 1);
	assert(GLES2_WorldVBO_AddSurface(bspVerts, 4, bspIdx, 6, &chunk, &firstVert, &firstIndex) == 1);
	assert(chunk == 0 && firstVert == 0 && firstIndex == 0);
	GLES2_WorldVBO_EndBuild();
	assert(GLES2_WorldVBO_ChunkCount() == 1);
	assert(mgl.bufferDataStaticCalls == 2); // 1 VBO + 1 IBO
	assert(GLES2_WorldVBO_GetStaticIndices(0, 0) != NULL);

	GLES2_ActiveTexture(GL_TEXTURE1);
	GLES2_Enable(GL_TEXTURE_2D);
	GLES2_TexEnvf(GL_TEXTURE_ENV, GL_TEXTURE_ENV_MODE, GL_MODULATE);
	GLES2_WorldVBO_DrawIndices(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0, 0);
	assert(mgl.drawElementsCalls == 2);
	assert(mgl.lastDrawElementsIndices == (const void *)0);
	GLES2_Disable(GL_TEXTURE_2D);
	GLES2_ActiveTexture(GL_TEXTURE0);

	// 6. Lifecycle shutdown & GLES 2.0 fallback re-init (pause/resume context loss recovery).
	int createdBeforeShutdown = mgl.programsCreated;
	GLES2_Shutdown();
	assert(mgl.programsDeleted == createdBeforeShutdown);
	assert(GLES2_WorldVBO_ChunkCount() == 0);

	reset_mock("OpenGL ES 2.0 Mali-400 MP");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 0);
	assert(strstr(GLES2_PipelineInfo(), "GLES 2.0") != NULL);
	GLES2_Shutdown();

	printf("gles2_test: all assertions passed\n");
	return 0;
}
