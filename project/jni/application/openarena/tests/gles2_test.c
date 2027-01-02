// Compile the real GLES 2/3 + VBO backend (tr_gles2.c) against a mock GLES state recorder, without a GPU.
#include <assert.h>
#include <math.h>
#include <stddef.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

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
typedef ptrdiff_t GLintptr;
typedef ptrdiff_t GLsizeiptr;
typedef void GLvoid;

enum {
	GL_FALSE = 0,
	GL_TRUE = 1,
	GL_NO_ERROR = 0,
	GL_TRIANGLES = 0x0004,
	GL_TRIANGLE_STRIP = 0x0005,
	GL_TRIANGLE_FAN = 0x0006,
	GL_LESS = 0x0201,
	GL_GREATER = 0x0204,
	GL_GEQUAL = 0x0206,
	GL_ONE = 1,
	GL_SRC_ALPHA = 0x0302,
	GL_ONE_MINUS_SRC_ALPHA = 0x0303,
	GL_CULL_FACE = 0x0B44,
	GL_DEPTH_TEST = 0x0B71,
	GL_DEPTH_WRITEMASK = 0x0B72,
	GL_BLEND = 0x0BE2,
	GL_SCISSOR_BOX = 0x0C10,
	GL_SCISSOR_TEST = 0x0C11,
	GL_COLOR_WRITEMASK = 0x0C23,
	GL_BYTE = 0x1400,
	GL_UNSIGNED_BYTE = 0x1401,
	GL_SHORT = 0x1402,
	GL_UNSIGNED_SHORT = 0x1403,
	GL_FLOAT = 0x1406,
	GL_TEXTURE_2D = 0x0DE1,
	GL_RGBA = 0x1908,
	GL_REPLACE = 0x1E01,
	GL_VENDOR = 0x1F00,
	GL_RENDERER = 0x1F01,
	GL_VERSION = 0x1F02,
	GL_EXTENSIONS = 0x1F03,
	GL_NEAREST = 0x2600,
	GL_LINEAR = 0x2601,
	GL_LINEAR_MIPMAP_LINEAR = 0x2703,
	GL_TEXTURE_MAG_FILTER = 0x2800,
	GL_TEXTURE_MIN_FILTER = 0x2801,
	GL_TEXTURE_WRAP_S = 0x2802,
	GL_TEXTURE_WRAP_T = 0x2803,
	GL_CLAMP_TO_EDGE = 0x812F,
	GL_TEXTURE0 = 0x84C0,
	GL_TEXTURE1 = 0x84C1,
	GL_TEXTURE2 = 0x84C2,
	GL_TEXTURE3 = 0x84C3,
	GL_TEXTURE4 = 0x84C4,
	GL_TEXTURE_CUBE_MAP = 0x8513,
	GL_TEXTURE_CUBE_MAP_POSITIVE_X = 0x8515,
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
	const char *vendorStr;
	const char *rendererStr;
	const char *versionStr;
	const char *extensionsStr;
	int numBinaryFormats;
	int rejectNextProgramBinary;
	int genBuffersCalls;
	int deleteBuffersCalls;
	int genTexturesCalls;
	int deleteTexturesCalls;
	int texImage2DCalls;
	int cubeFacesUploaded;
	int generateMipmapCalls;
	int bufferDataStaticCalls;
	int bufferDataStreamCalls;
	int bufferOrphanCalls;
	int bufferSubDataVertCalls;
	int bufferSubDataIdxCalls;
	GLintptr lastVertSubDataOffset;
	GLintptr lastIdxSubDataOffset;
	int programsCreated;
	int programsDeleted;
	int programBinaryLoads;
	int programBinarySaves;
	int drawElementsCalls;
	int drawArraysCalls;
	GLuint boundArrayBuffer;
	GLuint boundElementBuffer;
	GLuint activeProgram;
	GLenum activeTexUnit;
	GLuint boundTex[5];
	int attribEnabled[8];
	GLboolean colorMask[4];
	GLboolean depthMask;
	GLboolean scissorEnabled;
	GLboolean blendEnabled;
	GLboolean depthEnabled;
	GLboolean cullEnabled;
	GLint scissorBox[4];
	GLenum blendSrc;
	GLenum blendDst;
	const void *lastDrawElementsIndices;
	GLsizei lastDrawElementsCount;
	GLenum lastDrawArraysMode;
	GLsizei lastDrawArraysCount;
	GLfloat lastColorAttrib[4];
	int lastColorAttribSet;
	GLfloat lastMvp[16];
	GLfloat lastClipPlane[4];
	int lastClipUniformSet;
	GLfloat lastBacklerp;
	GLfloat lastAmbient[3];
	GLfloat lastLightmapScale;
	GLfloat lastIdentityLight;
	GLfloat lastFogEyeT;
	GLint lastNumDlights;
	GLfloat lastDlightPosRad[32];
	GLfloat lastDlightColor[32];
	GLfloat lastViewOrigin[3];
	GLfloat lastModelOrigin[3];
	GLfloat lastModelAxis[9];
	GLfloat lastSurfaceParams[4];
	char lastVertexSrc[2560];
	char lastFragmentSrc[12288];
	char lastWorldFragmentSrc[12288];
	char lastMd3FragmentSrc[12288];
	GLuint nextId;
} MockGL;

static MockGL mgl;

static GLenum glGetError(void) { return GL_NO_ERROR; }
static const GLubyte *glGetString(GLenum name) {
	if (name == GL_VENDOR) return (const GLubyte *)(mgl.vendorStr ? mgl.vendorStr : "MockGPU");
	if (name == GL_RENDERER) return (const GLubyte *)(mgl.rendererStr ? mgl.rendererStr : "Adreno 740");
	if (name == GL_VERSION) return (const GLubyte *)mgl.versionStr;
	if (name == GL_EXTENSIONS) return (const GLubyte *)(mgl.extensionsStr ? mgl.extensionsStr : "");
	return (const GLubyte *)"";
}
static void glEnable(GLenum cap) {
	if (cap == GL_SCISSOR_TEST) mgl.scissorEnabled = GL_TRUE;
	else if (cap == GL_BLEND) mgl.blendEnabled = GL_TRUE;
	else if (cap == GL_DEPTH_TEST) mgl.depthEnabled = GL_TRUE;
	else if (cap == GL_CULL_FACE) mgl.cullEnabled = GL_TRUE;
}
static void glDisable(GLenum cap) {
	if (cap == GL_SCISSOR_TEST) mgl.scissorEnabled = GL_FALSE;
	else if (cap == GL_BLEND) mgl.blendEnabled = GL_FALSE;
	else if (cap == GL_DEPTH_TEST) mgl.depthEnabled = GL_FALSE;
	else if (cap == GL_CULL_FACE) mgl.cullEnabled = GL_FALSE;
}
static GLboolean glIsEnabled(GLenum cap) {
	if (cap == GL_SCISSOR_TEST) return mgl.scissorEnabled;
	if (cap == GL_BLEND) return mgl.blendEnabled;
	if (cap == GL_DEPTH_TEST) return mgl.depthEnabled;
	if (cap == GL_CULL_FACE) return mgl.cullEnabled;
	return GL_FALSE;
}
static void glGetBooleanv(GLenum pname, GLboolean *params) {
	if (pname == GL_COLOR_WRITEMASK) {
		memcpy(params, mgl.colorMask, 4);
	} else if (pname == GL_DEPTH_WRITEMASK) {
		*params = mgl.depthMask;
	}
}
static void glGetIntegerv(GLenum pname, GLint *params) {
	if (pname == 0x87FE /* GL_NUM_PROGRAM_BINARY_FORMATS */) {
		*params = mgl.numBinaryFormats;
	} else if (pname == GL_SCISSOR_BOX) {
		memcpy(params, mgl.scissorBox, sizeof(mgl.scissorBox));
	} else {
		*params = 0;
	}
}
static void glScissor(GLint x, GLint y, GLsizei w, GLsizei h) {
	mgl.scissorBox[0] = x; mgl.scissorBox[1] = y; mgl.scissorBox[2] = w; mgl.scissorBox[3] = h;
}
static void glColorMask(GLboolean r, GLboolean g, GLboolean b, GLboolean a) {
	mgl.colorMask[0] = r; mgl.colorMask[1] = g; mgl.colorMask[2] = b; mgl.colorMask[3] = a;
}
static void glDepthMask(GLboolean flag) { mgl.depthMask = flag; }
static void glBlendFunc(GLenum s, GLenum d) { mgl.blendSrc = s; mgl.blendDst = d; }
static void glActiveTexture(GLenum tex) { mgl.activeTexUnit = tex; }
static void glBindTexture(GLenum target, GLuint tex) {
	(void)target;
	if (mgl.activeTexUnit >= GL_TEXTURE0 && mgl.activeTexUnit < GL_TEXTURE0 + 5) {
		mgl.boundTex[mgl.activeTexUnit - GL_TEXTURE0] = tex;
	}
}
static void glGenTextures(GLsizei n, GLuint *texs) {
	mgl.genTexturesCalls += n;
	for (GLsizei i = 0; i < n; i++) texs[i] = ++mgl.nextId;
}
static void glDeleteTextures(GLsizei n, const GLuint *texs) {
	mgl.deleteTexturesCalls += n;
	(void)texs;
}
static void glTexImage2D(GLenum target, GLint level, GLint internalformat,
                         GLsizei width, GLsizei height, GLint border,
                         GLenum format, GLenum type, const void *pixels) {
	(void)level; (void)internalformat; (void)width; (void)height; (void)border; (void)format; (void)type;
	assert(pixels != NULL);
	mgl.texImage2DCalls++;
	if (target >= GL_TEXTURE_CUBE_MAP_POSITIVE_X && target < GL_TEXTURE_CUBE_MAP_POSITIVE_X + 6) {
		mgl.cubeFacesUploaded++;
	}
}
static void glTexParameteri(GLenum target, GLenum pname, GLint param) {
	(void)target; (void)pname; (void)param;
}
static void glGenerateMipmap(GLenum target) {
	(void)target;
	mgl.generateMipmapCalls++;
}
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
	(void)target; (void)size;
	if (usage == GL_STATIC_DRAW) mgl.bufferDataStaticCalls++;
	else if (usage == GL_STREAM_DRAW) {
		mgl.bufferDataStreamCalls++;
		if (data == NULL) mgl.bufferOrphanCalls++;
	}
}
static void glBufferSubData(GLenum target, GLintptr offset, GLsizeiptr size, const void *data) {
	assert(size > 0 && data != NULL);
	if (target == GL_ARRAY_BUFFER) {
		assert(mgl.boundArrayBuffer != 0);
		mgl.bufferSubDataVertCalls++;
		mgl.lastVertSubDataOffset = offset;
	} else if (target == GL_ELEMENT_ARRAY_BUFFER) {
		assert(mgl.boundElementBuffer != 0);
		mgl.bufferSubDataIdxCalls++;
		mgl.lastIdxSubDataOffset = offset;
	}
}
static GLuint glCreateShader(GLenum type) { (void)type; return ++mgl.nextId; }
static void glShaderSource(GLuint shader, GLsizei count, const GLchar *const *str, const GLint *len) {
	(void)shader; (void)count; (void)len;
	if (strstr(str[0], "gl_Position")) {
		strncpy(mgl.lastVertexSrc, str[0], sizeof(mgl.lastVertexSrc) - 1);
		mgl.lastVertexSrc[sizeof(mgl.lastVertexSrc) - 1] = '\0';
	} else {
		strncpy(mgl.lastFragmentSrc, str[0], sizeof(mgl.lastFragmentSrc) - 1);
		mgl.lastFragmentSrc[sizeof(mgl.lastFragmentSrc) - 1] = '\0';
		if (strstr(str[0], "u_LightmapScale")) {
			strncpy(mgl.lastWorldFragmentSrc, str[0], sizeof(mgl.lastWorldFragmentSrc) - 1);
			mgl.lastWorldFragmentSrc[sizeof(mgl.lastWorldFragmentSrc) - 1] = '\0';
		} else if (strstr(str[0], "u_DirectedLight")) {
			strncpy(mgl.lastMd3FragmentSrc, str[0], sizeof(mgl.lastMd3FragmentSrc) - 1);
			mgl.lastMd3FragmentSrc[sizeof(mgl.lastMd3FragmentSrc) - 1] = '\0';
		}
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
static void glGetProgramiv(GLuint p, GLenum pname, GLint *params) {
	(void)p;
	if (pname == 0x8741 /* GL_PROGRAM_BINARY_LENGTH */) {
		*params = 16;
	} else if (pname == GL_LINK_STATUS) {
		if (mgl.rejectNextProgramBinary) {
			mgl.rejectNextProgramBinary = 0;
			*params = GL_FALSE;
		} else {
			*params = GL_TRUE;
		}
	} else {
		*params = GL_TRUE;
	}
}
static void glGetProgramBinary(GLuint p, GLsizei bufSize, GLsizei *length, GLenum *binaryFormat, void *binary) {
	static const char fakeBin[16] = "ARBEDE_MOCK_BIN";
	(void)p;
	assert(bufSize >= 16);
	memcpy(binary, fakeBin, 16);
	*length = 16;
	*binaryFormat = 0x9999;
	mgl.programBinarySaves++;
}
static void glProgramBinary(GLuint p, GLenum binaryFormat, const void *binary, GLsizei length) {
	(void)p; (void)binaryFormat; (void)binary; (void)length;
	mgl.programBinaryLoads++;
}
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
	if (strcmp(name, "u_Backlerp") == 0) return 6;
	if (strcmp(name, "u_XyzScale") == 0) return 7;
	if (strcmp(name, "u_AmbientLight") == 0) return 8;
	if (strcmp(name, "u_DirectedLight") == 0) return 9;
	if (strcmp(name, "u_LightDir") == 0) return 10;
	if (strcmp(name, "u_Alpha") == 0) return 11;
	if (strcmp(name, "u_LightmapScale") == 0) return 12;
	if (strcmp(name, "u_IdentityLight") == 0) return 13;
	if (strcmp(name, "u_FogDistVec") == 0) return 14;
	if (strcmp(name, "u_FogDepthVec") == 0) return 15;
	if (strcmp(name, "u_FogColor") == 0) return 16;
	if (strcmp(name, "u_FogEyeT") == 0) return 17;
	if (strcmp(name, "u_FogTex") == 0) return 18;
	if (strcmp(name, "u_NumDlights") == 0) return 19;
	if (strcmp(name, "u_DlightPosRad") == 0) return 20;
	if (strcmp(name, "u_DlightColor") == 0) return 21;
	if (strcmp(name, "u_AuxTex") == 0) return 22;
	if (strcmp(name, "u_EnvMap") == 0) return 23;
	if (strcmp(name, "u_ViewOrigin") == 0) return 24;
	if (strcmp(name, "u_SurfaceParams") == 0) return 25;
	if (strcmp(name, "u_ModelOrigin") == 0) return 26;
	if (strcmp(name, "u_ModelAxis") == 0) return 27;
	return -1;
}
static void glUniform1i(GLint loc, GLint v) {
	if (loc == 19) mgl.lastNumDlights = v;
}
static void glUniform1f(GLint loc, GLfloat v) {
	if (loc == 6) mgl.lastBacklerp = v;
	else if (loc == 12) mgl.lastLightmapScale = v;
	else if (loc == 13) mgl.lastIdentityLight = v;
	else if (loc == 17) mgl.lastFogEyeT = v;
}
static void glUniform3fv(GLint loc, GLsizei count, const GLfloat *v) {
	(void)count;
	if (loc == 8) memcpy(mgl.lastAmbient, v, 3 * sizeof(GLfloat));
	else if (loc == 24) memcpy(mgl.lastViewOrigin, v, 3 * sizeof(GLfloat));
	else if (loc == 26) memcpy(mgl.lastModelOrigin, v, 3 * sizeof(GLfloat));
}
static void glUniform4fv(GLint loc, GLsizei count, const GLfloat *v) {
	if (loc == 3) {
		memcpy(mgl.lastClipPlane, v, 4 * sizeof(GLfloat));
		mgl.lastClipUniformSet = 1;
	} else if (loc == 20 && count > 0 && count <= 8) {
		memcpy(mgl.lastDlightPosRad, v, (size_t)count * 4u * sizeof(GLfloat));
	} else if (loc == 21 && count > 0 && count <= 8) {
		memcpy(mgl.lastDlightColor, v, (size_t)count * 4u * sizeof(GLfloat));
	} else if (loc == 25) {
		memcpy(mgl.lastSurfaceParams, v, 4 * sizeof(GLfloat));
	}
}
static void glUniformMatrix3fv(GLint loc, GLsizei count, GLboolean transpose, const GLfloat *v) {
	(void)count; (void)transpose;
	if (loc == 27) memcpy(mgl.lastModelAxis, v, 9 * sizeof(GLfloat));
}
static void glUniformMatrix4fv(GLint loc, GLsizei count, GLboolean transpose, const GLfloat *v) {
	(void)count; (void)transpose;
	if (loc == 1) memcpy(mgl.lastMvp, v, 16 * sizeof(GLfloat));
}
static void glEnableVertexAttribArray(GLuint idx) { mgl.attribEnabled[idx] = 1; }
static void glDisableVertexAttribArray(GLuint idx) { mgl.attribEnabled[idx] = 0; }
static void glVertexAttribPointer(GLuint idx, GLint size, GLenum type, GLboolean norm, GLsizei stride, const void *ptr) {
	(void)idx; (void)size; (void)type; (void)norm; (void)stride;
	// Verify every vertex attribute is sourced from a GPU VBO (non-zero bound VBO, valid GPU byte offset).
	assert(mgl.boundArrayBuffer != 0);
	assert((uintptr_t)ptr < 1024u * 1024u);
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

static void reset_mock(const char *ver, const char *renderer, int numBinFormats, const char *exts) {
	memset(&mgl, 0, sizeof(mgl));
	mgl.vendorStr = "Qualcomm";
	mgl.rendererStr = renderer;
	mgl.versionStr = ver;
	mgl.extensionsStr = exts;
	mgl.numBinaryFormats = numBinFormats;
	mgl.colorMask[0] = mgl.colorMask[1] = mgl.colorMask[2] = mgl.colorMask[3] = GL_TRUE;
	mgl.depthMask = GL_TRUE;
	mgl.scissorBox[2] = 1920;
	mgl.scissorBox[3] = 1080;
}

int main(void) {
	char cacheDir[128];
	snprintf(cacheDir, sizeof(cacheDir), "/tmp/arbede_gles2_cache_%d", (int)getpid());
	GLES2_SetCacheDir(cacheDir);

	// 1. GLES 3.0 + GL_OES_standard_derivatives detection, neutral aux + cubemap creation, warmup & binary cache v4 cold build.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1, "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 1);
	assert(GLES2_HasDerivatives() == 1);
	assert(GLES2_GetNeutralAuxTexture() != 0);
	assert(GLES2_GetEnvCubemapTexture() != 0);
	assert(mgl.genTexturesCalls == 2); // 1x1 neutral aux + 64x64 env cubemap
	assert(mgl.cubeFacesUploaded == 6);
	assert(mgl.generateMipmapCalls == 1);
	assert(strstr(GLES2_PipelineInfo(), "GLES 3.0") != NULL);
	assert(strstr(GLES2_PipelineInfo(), "7B") != NULL);
	int cached = -1, compiled = -1, draws = -1;
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 0 && compiled == 21 && draws == 40);
	assert(mgl.programBinarySaves == 21);
	assert(mgl.colorMask[0] == GL_TRUE && mgl.depthMask == GL_TRUE);
	assert(mgl.scissorEnabled == GL_FALSE && mgl.scissorBox[2] == 1920 && mgl.scissorBox[3] == 1080);
	assert(strstr(mgl.lastVertexSrc, "precision highp float;") != NULL);
	assert(strstr(mgl.lastVertexSrc, "u_Backlerp") != NULL);
	assert(strstr(mgl.lastVertexSrc, "v_LocalPos") != NULL);
	assert(strstr(mgl.lastVertexSrc, "v_WorldPos") != NULL);
	assert(strstr(mgl.lastVertexSrc, "u_ModelOrigin") != NULL);
	assert(strstr(mgl.lastVertexSrc, "u_ModelAxis") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "#extension GL_OES_standard_derivatives : enable") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_BuildTBN") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_GeomRoughness") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalDynamicLightsSpec") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalEnvReflect") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalParallax") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_BuildTBN") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_EvalEnvReflect") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_EvalParallax") == NULL); // Parallax strictly off on MD3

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

	// 3. Zero-stall append-only dynamic ring VBO/IBO draw + constant color + clip plane.
	int drawsBefore = mgl.drawElementsCalls;
	int orphansBefore = mgl.bufferOrphanCalls;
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
	assert(mgl.drawElementsCalls == drawsBefore + 1);
	assert(mgl.lastDrawElementsCount == 6);
	assert(mgl.lastVertSubDataOffset == 0);
	assert(mgl.lastIdxSubDataOffset == 0);
	assert(mgl.lastColorAttribSet == 1);
	assert(fabsf(mgl.lastColorAttrib[0] - 0.5f) < 1e-4f);
	assert(mgl.lastClipUniformSet == 1);
	assert(fabsf(mgl.lastClipPlane[3] - (5.0f - 30.0f)) < 1e-4f);
	assert(strstr(mgl.lastFragmentSrc, "v_ClipDist") != NULL);

	// Second dynamic draw appends monotonically via glBufferSubData with ZERO orphan/reallocation.
	GLES2_DrawElements(6, idx, 4);
	assert(mgl.lastVertSubDataOffset == (GLintptr)(4 * sizeof(gles2Vert_t)));
	assert(mgl.lastIdxSubDataOffset == (GLintptr)(6 * sizeof(GLushort)));
	assert(mgl.bufferOrphanCalls == orphansBefore);

	// Wrapping past GLES2_RING_MAX_VERTS orphans the next ring slot cleanly.
	g2.dynVertOffset = GLES2_RING_MAX_VERTS - 2;
	GLES2_DrawElements(6, idx, 4);
	assert(mgl.bufferOrphanCalls == orphansBefore + 1);
	assert(mgl.lastVertSubDataOffset == 0);

	GLES2_Disable(GL_CLIP_PLANE0);
	GLES2_PopMatrix();

	// 4. GL_SHORT vertex draw path (used by renderer_oa/tr_bloom.c) via streaming ring VBO.
	const GLshort quadVerts[8] = { 0, 0, 0, 480, 640, 480, 640, 0 };
	GLES2_VertexPointer(2, GL_SHORT, 0, quadVerts);
	GLES2_DrawArrays(GL_TRIANGLE_FAN, 0, 4);
	assert(mgl.drawArraysCalls == 1);
	assert(mgl.lastDrawArraysMode == GL_TRIANGLE_FAN);
	assert(mgl.lastDrawArraysCount == 4);

	// 5. Static world BSP VBO/IBO upload (GL_STATIC_DRAW) & direct static IBO + Phase 7A/7B single-pass draw.
	gles2Vert_t bspVerts[4];
	memset(bspVerts, 0, sizeof(bspVerts));
	for (int i = 0; i < 4; i++) {
		bspVerts[i].xyz[0] = (GLfloat)i;
		bspVerts[i].rgba[0] = bspVerts[i].rgba[1] = bspVerts[i].rgba[2] = bspVerts[i].rgba[3] = 255;
		bspVerts[i].normal[2] = 127;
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
	assert(mgl.lastDrawElementsIndices == (const void *)0);
	GLES2_Disable(GL_TEXTURE_2D);
	GLES2_ActiveTexture(GL_TEXTURE0);

	// 5b. Phase 7A/7B dynamic lights cap (<= 8), map cubemap rebuild, aux/parallax gating, fog & dlights.
	GLfloat dlPos[12 * 4], dlCol[12 * 4];
	for (int i = 0; i < 12; i++) {
		dlPos[i * 4 + 0] = (GLfloat)(i * 10);
		dlPos[i * 4 + 1] = 5.0f;
		dlPos[i * 4 + 2] = 12.0f;
		dlPos[i * 4 + 3] = 1.0f / 200.0f;
		dlCol[i * 4 + 0] = 1.0f;
		dlCol[i * 4 + 1] = 0.5f;
		dlCol[i * 4 + 2] = 0.2f;
		dlCol[i * 4 + 3] = 1.0f;
	}
	GLES2_SetDynamicLights(12, dlPos, dlCol);
	assert(GLES2_GetDynamicLightCount() == GLES2_MAX_DLIGHTS);
	GLES2_SetDynamicLights(-2, dlPos, dlCol);
	assert(GLES2_GetDynamicLightCount() == 0);
	GLES2_SetDynamicLights(2, dlPos, dlCol);
	assert(GLES2_GetDynamicLightCount() == 2);

	const GLfloat mapSky[3] = { 0.8f, 0.35f, 0.2f };
	const GLfloat mapHor[3] = { 0.6f, 0.25f, 0.15f };
	const GLfloat mapGnd[3] = { 0.2f, 0.12f, 0.1f };
	const GLfloat mapSun[3] = { 0.3f, 0.4f, 0.86f };
	GLES2_BuildEnvCubemap(mapSky, mapHor, mapGnd, mapSun);
	assert(mgl.cubeFacesUploaded == 12);
	assert(mgl.generateMipmapCalls == 2);

	gles2FogParams_t fog;
	memset(&fog, 0, sizeof(fog));
	fog.enabled = 1;
	fog.fogTex = 777;
	fog.distVec[2] = 0.002f;
	fog.eyeT = -3.5f;
	fog.color[0] = 0.8f; fog.color[1] = 0.3f; fog.color[2] = 0.1f; fog.color[3] = 1.0f;

	const GLfloat camPos[3] = { 128.0f, -64.0f, 96.0f };
	GLES2_SetViewOrigin(camPos);
	GLES2_SetSurfaceParams(1, 1, 2); // Steep parallax ready for Ultra
	GLES2_SetAuxTexture(901, 1);
	GLES2_ActiveTexture(GL_TEXTURE0);
	GLES2_WorldVBO_DrawSinglePass(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0,
	                              1, 0, 1.0f, 0.5f, &fog);
	assert(mgl.lastNumDlights == 2);
	assert(fabsf(mgl.lastDlightPosRad[4] - 10.0f) < 1e-4f);
	assert(fabsf(mgl.lastDlightColor[1] - 0.5f) < 1e-4f);
	assert(fabsf(mgl.lastLightmapScale - 1.0f) < 1e-4f);
	assert(fabsf(mgl.lastIdentityLight - 0.5f) < 1e-4f);
	assert(fabsf(mgl.lastFogEyeT - (-3.5f)) < 1e-4f);
	assert(fabsf(mgl.lastViewOrigin[0] - 128.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[0] - 1.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[1] - 1.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[2] - 2.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[3] - 1.0f) < 1e-4f);
	assert(mgl.boundTex[2] == 777);
	assert(mgl.boundTex[3] == 901);
	assert(mgl.boundTex[4] == GLES2_GetEnvCubemapTexture());
	assert(mgl.activeTexUnit == GL_TEXTURE0);

	// Surface without aux texture falls back to 1x1 neutral aux texture and disables parallax.
	GLES2_SetAuxTexture(0, 1);
	GLES2_WorldVBO_DrawSinglePass(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0,
	                              1, 0, 1.0f, 1.0f, NULL);
	assert(mgl.boundTex[3] == GLES2_GetNeutralAuxTexture());
	assert(fabsf(mgl.lastSurfaceParams[2] - 0.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[3] - 0.0f) < 1e-4f);

	// Dynamic single-pass world draw (curved patches / bmodels / vertex-lit world stages).
	const float dynXyz[16] = { 0,0,0,1, 10,0,0,1, 10,10,0,1, 0,10,0,1 };
	const float dynNorm[16] = { 0,0,1,0, 0,0,1,0, 0,0,1,0, 0,0,1,0 };
	const float dynSt[16] = { 0,0, 0,0,  1,0, 1,0,  1,1, 1,1,  0,1, 0,1 };
	const unsigned char dynRgba[16] = { 200,180,160,255, 200,180,160,255, 200,180,160,255, 200,180,160,255 };
	int beforeWorldLit = mgl.drawElementsCalls;
	GLES2_SetAuxTexture(902, 1);
	GLES2_SetSurfaceParams(1, 1, 1);
	GLES2_DrawWorldLitElements(6, idx, 4, dynXyz, dynNorm, dynSt, 4, dynSt + 2, 4, dynRgba,
	                           1, 1, 1.0f, 1.0f, &fog);
	assert(mgl.drawElementsCalls == beforeWorldLit + 1);
	assert(mgl.attribEnabled[GLES2_ATTR_NORMAL] == 1);
	assert(mgl.lastNumDlights == 2);
	assert(mgl.boundTex[3] == 902);
	assert(fabsf(mgl.lastSurfaceParams[2] - 1.0f) < 1e-4f);

	// 6. MD3 GPU VBO cache + vertex-shader morphing + 7A dlights + 7B world-space cubemap & TBN (parallax ALWAYS 0).
	float sinTable[1024];
	for (int i = 0; i < 1024; i++) sinTable[i] = sinf((float)i * 2.0f * 3.14159265f / 1024.0f);
	const short md3Frames[2 * 3 * 4] = {
		0, 0, 0, 0,    64, 0, 0, 0,    0, 64, 0, 0,
		0, 0, 64, 0,   64, 0, 64, 0,   0, 64, 64, 0
	};
	const float md3St[6] = { 0.0f, 0.0f, 1.0f, 0.0f, 0.0f, 1.0f };
	const int md3Tri[3] = { 0, 1, 2 };
	const float amb[3] = { 0.4f, 0.5f, 0.6f };
	const float dir[3] = { 0.6f, 0.5f, 0.4f };
	const float ldir[3] = { 0.0f, 0.0f, 1.0f };
	const GLfloat modelOrg[3] = { 40.0f, 50.0f, 60.0f };
	const GLfloat modelAxis[9] = { 0.0f, 1.0f, 0.0f,  -1.0f, 0.0f, 0.0f,  0.0f, 0.0f, 1.0f };
	int staticBeforeMd3 = mgl.bufferDataStaticCalls;
	int genBeforeMd3 = mgl.genBuffersCalls;
	GLES2_SetModelTransform(modelOrg, modelAxis);
	GLES2_SetAuxTexture(903, 1); // even if caller passed 1, MD3 must force parallax = 0
	GLES2_SetDynamicLights(1, dlPos, dlCol);
	assert(GLES2_MD3_DrawSurface(md3Frames, 3, 2, 1, md3Frames, md3St, md3Tri, sinTable,
	                             1, 0, 0.35f, amb, dir, ldir, 1.0f) == 1);
	assert(GLES2_MD3_CacheCount() == 1);
	assert(mgl.bufferDataStaticCalls == staticBeforeMd3 + 3); // posNormVbo + stVbo + ibo
	assert(fabsf(mgl.lastBacklerp - 0.35f) < 1e-5f);
	assert(fabsf(mgl.lastAmbient[0] - 0.4f) < 1e-5f);
	assert(fabsf(mgl.lastModelOrigin[0] - 40.0f) < 1e-4f);
	assert(fabsf(mgl.lastModelAxis[1] - 1.0f) < 1e-4f);
	assert(fabsf(mgl.lastSurfaceParams[2] - 0.0f) < 1e-4f); // Parallax MUST be 0 on MD3
	assert(mgl.boundTex[3] == 903);
	assert(mgl.lastNumDlights == 1);

	// Second draw of same MD3 surface hits GPU cache with ZERO new uploads.
	GLES2_SetDynamicLights(0, NULL, NULL);
	assert(GLES2_MD3_DrawSurface(md3Frames, 3, 2, 1, md3Frames, md3St, md3Tri, sinTable,
	                             1, 0, 0.75f, amb, dir, ldir, 1.0f) == 1);
	assert(mgl.genBuffersCalls == genBeforeMd3 + 3);
	assert(mgl.bufferDataStaticCalls == staticBeforeMd3 + 3);
	assert(fabsf(mgl.lastBacklerp - 0.75f) < 1e-5f);
	assert(mgl.lastNumDlights == 0);

	int delBeforeClear = mgl.deleteBuffersCalls;
	GLES2_MD3_ClearCache();
	assert(GLES2_MD3_CacheCount() == 0);
	assert(mgl.deleteBuffersCalls == delBeforeClear + 3);

	// 7. Lifecycle shutdown cleans up programs, VBOs, neutral aux & env cubemap; warm restart hits cache v4 (21/21).
	int createdBeforeShutdown = mgl.programsCreated;
	GLES2_Shutdown();
	assert(mgl.programsDeleted == createdBeforeShutdown);
	assert(mgl.deleteTexturesCalls == 2); // neutral aux + env cubemap cleanly deleted
	assert(GLES2_WorldVBO_ChunkCount() == 0);

	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1, "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic");
	GLES2_Init();
	assert(GLES2_GetNeutralAuxTexture() != 0);
	assert(GLES2_GetEnvCubemapTexture() != 0);
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 21 && compiled == 0 && draws == 40);
	assert(mgl.programBinaryLoads == 21);
	GLES2_Shutdown();

	// 8. Corrupted binary cache file falls back silently to source compilation and heals cache.
	char corruptPath[256];
	snprintf(corruptPath, sizeof(corruptPath), "%s/p_202_0_0.bin", cacheDir);
	FILE *cf = fopen(corruptPath, "wb");
	assert(cf != NULL);
	fwrite("CORRUPT!", 1, 8, cf);
	fclose(cf);

	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1, "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic");
	GLES2_Init();
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 20 && compiled == 1 && draws == 40);
	GLES2_Shutdown();

	// 9. GPU without GL_OES_standard_derivatives & GLES 2.0 fallback compiles cleanly without derivatives/parallax.
	reset_mock("OpenGL ES 2.0 Mali-400 MP", "Mali-400 MP", 0, "");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 0);
	assert(GLES2_HasDerivatives() == 0);
	assert(strstr(GLES2_PipelineInfo(), "GLES 2.0") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "GL_OES_standard_derivatives") == NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalParallax") == NULL);
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 0 && compiled == 21 && draws == 40);
	GLES2_Shutdown();
	assert(mgl.deleteTexturesCalls == 2);

	// Clean temporary cache directory.
	char rmCmd[256];
	snprintf(rmCmd, sizeof(rmCmd), "rm -rf %s", cacheDir);
	assert(system(rmCmd) == 0);

	printf("gles2_test: all assertions passed\n");
	return 0;
}
