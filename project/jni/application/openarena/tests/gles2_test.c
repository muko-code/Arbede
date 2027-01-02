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
	GL_NONE = 0,
	GL_DEPTH_BUFFER_BIT = 0x00000100,
	GL_COLOR_BUFFER_BIT = 0x00004000,
	GL_TRIANGLES = 0x0004,
	GL_TRIANGLE_STRIP = 0x0005,
	GL_TRIANGLE_FAN = 0x0006,
	GL_LESS = 0x0201,
	GL_GREATER = 0x0204,
	GL_GEQUAL = 0x0206,
	GL_ZERO = 0,
	GL_ONE = 1,
	GL_SRC_ALPHA = 0x0302,
	GL_ONE_MINUS_SRC_ALPHA = 0x0303,
	GL_DST_COLOR = 0x0306,
	GL_CULL_FACE = 0x0B44,
	GL_DEPTH_TEST = 0x0B71,
	GL_DEPTH_WRITEMASK = 0x0B72,
	GL_VIEWPORT = 0x0BA2,
	GL_BLEND = 0x0BE2,
	GL_SCISSOR_BOX = 0x0C10,
	GL_SCISSOR_TEST = 0x0C11,
	GL_COLOR_WRITEMASK = 0x0C23,
	GL_BYTE = 0x1400,
	GL_UNSIGNED_BYTE = 0x1401,
	GL_SHORT = 0x1402,
	GL_UNSIGNED_SHORT = 0x1403,
	GL_UNSIGNED_INT = 0x1405,
	GL_FLOAT = 0x1406,
	GL_HALF_FLOAT = 0x140B,
	GL_TEXTURE_2D = 0x0DE1,
	GL_DEPTH_COMPONENT = 0x1902,
	GL_RED = 0x1903,
	GL_RGB = 0x1907,
	GL_RGBA = 0x1908,
	GL_RGBA8 = 0x8058,
	GL_R8 = 0x8229,
	GL_RGBA16F = 0x881A,
	GL_R11F_G11F_B10F = 0x8C3A,
	GL_UNSIGNED_INT_10F_11F_11F_REV = 0x8C3B,
	GL_DEPTH_COMPONENT16 = 0x81A5,
	GL_DEPTH_COMPONENT24 = 0x81A6,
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
	GL_TEXTURE5 = 0x84C5,
	GL_TEXTURE6 = 0x84C6,
	GL_TEXTURE_CUBE_MAP = 0x8513,
	GL_TEXTURE_CUBE_MAP_POSITIVE_X = 0x8515,
	GL_ARRAY_BUFFER = 0x8892,
	GL_ELEMENT_ARRAY_BUFFER = 0x8893,
	GL_STREAM_DRAW = 0x88E0,
	GL_STATIC_DRAW = 0x88E4,
	GL_FRAGMENT_SHADER = 0x8B30,
	GL_VERTEX_SHADER = 0x8B31,
	GL_COMPILE_STATUS = 0x8B81,
	GL_LINK_STATUS = 0x8B82,
	GL_READ_FRAMEBUFFER = 0x8CA8,
	GL_DRAW_FRAMEBUFFER = 0x8CA9,
	GL_FRAMEBUFFER_COMPLETE = 0x8CD5,
	GL_FRAMEBUFFER_UNSUPPORTED = 0x8CDD,
	GL_COLOR_ATTACHMENT0 = 0x8CE0,
	GL_DEPTH_ATTACHMENT = 0x8D00,
	GL_FRAMEBUFFER = 0x8D40
};

typedef struct {
	const char *vendorStr;
	const char *rendererStr;
	const char *versionStr;
	const char *extensionsStr;
	int numBinaryFormats;
	int rejectNextProgramBinary;
	int failFboStatus;
	int failR11FFbo;
	int genBuffersCalls;
	int deleteBuffersCalls;
	int genTexturesCalls;
	int deleteTexturesCalls;
	int genFramebuffersCalls;
	int deleteFramebuffersCalls;
	int blitFramebufferCalls;
	int invalidateFramebufferCalls;
	int drawBuffersCalls;
	int clearCalls;
	GLbitfield lastClearMask;
	GLuint boundFramebuffer;
	GLuint boundReadFramebuffer;
	GLuint boundDrawFramebuffer;
	GLenum lastBlitMask;
	GLenum lastBlitFilter;
	GLenum lastInvalidatedAttachment;
	GLint lastColorInternalFmt;
	GLint lastDepthInternalFmt;
	GLint lastTexInternalFmt;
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
	GLuint boundTex[7];
	int attribEnabled[8];
	GLboolean colorMask[4];
	GLboolean depthMask;
	GLboolean scissorEnabled;
	GLboolean blendEnabled;
	GLboolean depthEnabled;
	GLboolean cullEnabled;
	GLint viewportBox[4];
	GLint scissorBox[4];
	GLenum blendSrc;
	GLenum blendDst;
	int sawDstColorBlend;
	int sawAdditiveOneBlend;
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
	GLfloat lastLightVP[16];
	GLfloat lastShadowParams[4];
	GLfloat lastShadowLightDir[3];
	GLfloat lastContactParams[2];
	GLfloat lastInvViewport[2];
	GLfloat lastDepthParams[4];
	GLfloat lastTexelSize[2];
	GLfloat lastBlurDir[2];
	GLfloat lastProjParams[2];
	GLfloat lastSsaoStrength;
	GLfloat lastBloomParams[4];
	GLfloat lastPostParams[4];
	char lastVertexSrc[2560];
	char lastMd3VertexSrc[2560];
	char lastFragmentSrc[16384];
	char lastWorldFragmentSrc[16384];
	char lastMd3FragmentSrc[16384];
	char lastSoftAlphaSrc[2048];
	char lastSoftAddSrc[2048];
	char lastSsaoRawSrc[4096];
	char lastSsaoBlurSrc[4096];
	char lastSsaoApplySrc[2048];
	char lastBloomPreSrc[4096];
	char lastCompositeSrc[4096];
	char lastFxaaSrc[4096];
	int uniformMvpCalls;
	int uniformViewOriginCalls;
	int uniformSurfParamsCalls;
	int uniformShadowParamsCalls;
	int uniformNumDlightsCalls;
	int uniformDlightArrayCalls;
	int uniformXyzScaleCalls;
	int uniformLightingCalls;
	int glQueryCalls;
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
	mgl.glQueryCalls++;
	if (cap == GL_SCISSOR_TEST) return mgl.scissorEnabled;
	if (cap == GL_BLEND) return mgl.blendEnabled;
	if (cap == GL_DEPTH_TEST) return mgl.depthEnabled;
	if (cap == GL_CULL_FACE) return mgl.cullEnabled;
	return GL_FALSE;
}
static void glGetBooleanv(GLenum pname, GLboolean *params) {
	mgl.glQueryCalls++;
	if (pname == GL_COLOR_WRITEMASK) {
		memcpy(params, mgl.colorMask, 4);
	} else if (pname == GL_DEPTH_WRITEMASK) {
		*params = mgl.depthMask;
	}
}
static void glGetIntegerv(GLenum pname, GLint *params) {
	mgl.glQueryCalls++;
	if (pname == 0x87FE /* GL_NUM_PROGRAM_BINARY_FORMATS */) {
		*params = mgl.numBinaryFormats;
	} else if (pname == GL_SCISSOR_BOX) {
		memcpy(params, mgl.scissorBox, sizeof(mgl.scissorBox));
	} else if (pname == GL_VIEWPORT) {
		memcpy(params, mgl.viewportBox, sizeof(mgl.viewportBox));
	} else {
		*params = 0;
	}
}
static void glViewport(GLint x, GLint y, GLsizei w, GLsizei h) {
	mgl.viewportBox[0] = x; mgl.viewportBox[1] = y; mgl.viewportBox[2] = w; mgl.viewportBox[3] = h;
}
static void glScissor(GLint x, GLint y, GLsizei w, GLsizei h) {
	mgl.scissorBox[0] = x; mgl.scissorBox[1] = y; mgl.scissorBox[2] = w; mgl.scissorBox[3] = h;
}
static void glColorMask(GLboolean r, GLboolean g, GLboolean b, GLboolean a) {
	mgl.colorMask[0] = r; mgl.colorMask[1] = g; mgl.colorMask[2] = b; mgl.colorMask[3] = a;
}
static void glDepthMask(GLboolean flag) { mgl.depthMask = flag; }
static void glBlendFunc(GLenum s, GLenum d) {
	mgl.blendSrc = s; mgl.blendDst = d;
	if (s == GL_DST_COLOR && d == GL_ZERO) mgl.sawDstColorBlend++;
	if (s == GL_ONE && d == GL_ONE) mgl.sawAdditiveOneBlend++;
}
static void glClearColor(GLclampf r, GLclampf g, GLclampf b, GLclampf a) {
	(void)r; (void)g; (void)b; (void)a;
}
static void glClear(GLbitfield mask) {
	mgl.clearCalls++;
	mgl.lastClearMask = mask;
}
static void glActiveTexture(GLenum tex) { mgl.activeTexUnit = tex; }
static void glBindTexture(GLenum target, GLuint tex) {
	(void)target;
	if (mgl.activeTexUnit >= GL_TEXTURE0 && mgl.activeTexUnit < GL_TEXTURE0 + 7) {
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
static void glGenFramebuffers(GLsizei n, GLuint *fbos) {
	mgl.genFramebuffersCalls += n;
	for (GLsizei i = 0; i < n; i++) fbos[i] = ++mgl.nextId;
}
static void glDeleteFramebuffers(GLsizei n, const GLuint *fbos) {
	mgl.deleteFramebuffersCalls += n;
	(void)fbos;
}
static void glBindFramebuffer(GLenum target, GLuint fbo) {
	if (target == GL_FRAMEBUFFER) {
		mgl.boundFramebuffer = fbo;
		mgl.boundReadFramebuffer = fbo;
		mgl.boundDrawFramebuffer = fbo;
	} else if (target == GL_READ_FRAMEBUFFER) {
		mgl.boundReadFramebuffer = fbo;
	} else if (target == GL_DRAW_FRAMEBUFFER) {
		mgl.boundDrawFramebuffer = fbo;
	}
}
static void glFramebufferTexture2D(GLenum target, GLenum attachment, GLenum textarget, GLuint tex, GLint level) {
	(void)target; (void)attachment; (void)textarget; (void)tex; (void)level;
}
static GLenum glCheckFramebufferStatus(GLenum target) {
	(void)target;
	if (mgl.failFboStatus) return GL_FRAMEBUFFER_UNSUPPORTED;
	if (mgl.failR11FFbo && mgl.lastColorInternalFmt == GL_R11F_G11F_B10F) return GL_FRAMEBUFFER_UNSUPPORTED;
	return GL_FRAMEBUFFER_COMPLETE;
}
static void glBlitFramebuffer(GLint sx0, GLint sy0, GLint sx1, GLint sy1,
                              GLint dx0, GLint dy0, GLint dx1, GLint dy1,
                              GLbitfield mask, GLenum filter) {
	(void)sx0; (void)sy0; (void)sx1; (void)sy1;
	(void)dx0; (void)dy0; (void)dx1; (void)dy1;
	mgl.blitFramebufferCalls++;
	mgl.lastBlitMask = mask;
	mgl.lastBlitFilter = filter;
}
static void glInvalidateFramebuffer(GLenum target, GLsizei numAttachments, const GLenum *attachments) {
	(void)target;
	mgl.invalidateFramebufferCalls++;
	if (numAttachments > 0 && attachments) {
		mgl.lastInvalidatedAttachment = attachments[0];
	}
}
static void glDrawBuffers(GLsizei n, const GLenum *bufs) {
	(void)n; (void)bufs;
	mgl.drawBuffersCalls++;
}
static void glTexImage2D(GLenum target, GLint level, GLint internalformat,
                         GLsizei width, GLsizei height, GLint border,
                         GLenum format, GLenum type, const void *pixels) {
	(void)level; (void)width; (void)height; (void)border; (void)type;
	if (format != GL_DEPTH_COMPONENT &&
	    internalformat != GL_RGBA8 &&
	    internalformat != GL_R8 &&
	    internalformat != GL_R11F_G11F_B10F &&
	    internalformat != GL_RGBA16F) {
		assert(pixels != NULL);
	}
	mgl.lastTexInternalFmt = internalformat;
	if (format == GL_DEPTH_COMPONENT) {
		mgl.lastDepthInternalFmt = internalformat;
	} else if (internalformat == GL_R11F_G11F_B10F || internalformat == GL_RGBA16F || internalformat == GL_RGBA8) {
		mgl.lastColorInternalFmt = internalformat;
	}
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
		if (strstr(str[0], "v_WorldNorm")) {
			strncpy(mgl.lastMd3VertexSrc, str[0], sizeof(mgl.lastMd3VertexSrc) - 1);
			mgl.lastMd3VertexSrc[sizeof(mgl.lastMd3VertexSrc) - 1] = '\0';
		}
	} else {
		strncpy(mgl.lastFragmentSrc, str[0], sizeof(mgl.lastFragmentSrc) - 1);
		mgl.lastFragmentSrc[sizeof(mgl.lastFragmentSrc) - 1] = '\0';
		if (strstr(str[0], "u_LightmapScale")) {
			strncpy(mgl.lastWorldFragmentSrc, str[0], sizeof(mgl.lastWorldFragmentSrc) - 1);
			mgl.lastWorldFragmentSrc[sizeof(mgl.lastWorldFragmentSrc) - 1] = '\0';
		} else if (strstr(str[0], "u_DirectedLight")) {
			strncpy(mgl.lastMd3FragmentSrc, str[0], sizeof(mgl.lastMd3FragmentSrc) - 1);
			mgl.lastMd3FragmentSrc[sizeof(mgl.lastMd3FragmentSrc) - 1] = '\0';
		} else if (strstr(str[0], "u_ProjParams")) {
			strncpy(mgl.lastSsaoRawSrc, str[0], sizeof(mgl.lastSsaoRawSrc) - 1);
			mgl.lastSsaoRawSrc[sizeof(mgl.lastSsaoRawSrc) - 1] = '\0';
		} else if (strstr(str[0], "u_BlurDir")) {
			strncpy(mgl.lastSsaoBlurSrc, str[0], sizeof(mgl.lastSsaoBlurSrc) - 1);
			mgl.lastSsaoBlurSrc[sizeof(mgl.lastSsaoBlurSrc) - 1] = '\0';
		} else if (strstr(str[0], "u_SsaoStrength")) {
			strncpy(mgl.lastSsaoApplySrc, str[0], sizeof(mgl.lastSsaoApplySrc) - 1);
			mgl.lastSsaoApplySrc[sizeof(mgl.lastSsaoApplySrc) - 1] = '\0';
		} else if (strstr(str[0], "Arbede_KarisWeight")) {
			strncpy(mgl.lastBloomPreSrc, str[0], sizeof(mgl.lastBloomPreSrc) - 1);
			mgl.lastBloomPreSrc[sizeof(mgl.lastBloomPreSrc) - 1] = '\0';
		} else if (strstr(str[0], "Arbede_FilmicToneMap")) {
			strncpy(mgl.lastCompositeSrc, str[0], sizeof(mgl.lastCompositeSrc) - 1);
			mgl.lastCompositeSrc[sizeof(mgl.lastCompositeSrc) - 1] = '\0';
		} else if (strstr(str[0], "lumaM")) {
			strncpy(mgl.lastFxaaSrc, str[0], sizeof(mgl.lastFxaaSrc) - 1);
			mgl.lastFxaaSrc[sizeof(mgl.lastFxaaSrc) - 1] = '\0';
		} else if (strstr(str[0], "Arbede_LinearDepth")) {
			if (strstr(str[0], "color.rgb *= fade;")) {
				strncpy(mgl.lastSoftAddSrc, str[0], sizeof(mgl.lastSoftAddSrc) - 1);
				mgl.lastSoftAddSrc[sizeof(mgl.lastSoftAddSrc) - 1] = '\0';
			} else {
				strncpy(mgl.lastSoftAlphaSrc, str[0], sizeof(mgl.lastSoftAlphaSrc) - 1);
				mgl.lastSoftAlphaSrc[sizeof(mgl.lastSoftAlphaSrc) - 1] = '\0';
			}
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
	if (strcmp(name, "u_ShadowMap") == 0) return 28;
	if (strcmp(name, "u_LightVP") == 0) return 29;
	if (strcmp(name, "u_ShadowParams") == 0) return 30;
	if (strcmp(name, "u_ShadowLightDir") == 0) return 31;
	if (strcmp(name, "u_ContactParams") == 0) return 32;
	if (strcmp(name, "u_SceneDepth") == 0) return 33;
	if (strcmp(name, "u_InvViewport") == 0) return 34;
	if (strcmp(name, "u_DepthParams") == 0) return 35;
	if (strcmp(name, "u_TexelSize") == 0) return 36;
	if (strcmp(name, "u_BlurDir") == 0) return 37;
	if (strcmp(name, "u_ProjParams") == 0) return 38;
	if (strcmp(name, "u_SsaoStrength") == 0) return 39;
	if (strcmp(name, "u_BloomParams") == 0) return 40;
	if (strcmp(name, "u_PostParams") == 0) return 41;
	return -1;
}
static void glUniform1i(GLint loc, GLint v) {
	if (loc == 19) {
		mgl.lastNumDlights = v;
		mgl.uniformNumDlightsCalls++;
	}
}
static void glUniform1f(GLint loc, GLfloat v) {
	if (loc == 6) mgl.lastBacklerp = v;
	else if (loc == 7) mgl.uniformXyzScaleCalls++;
	else if (loc == 12) { mgl.lastLightmapScale = v; mgl.uniformLightingCalls++; }
	else if (loc == 13) { mgl.lastIdentityLight = v; mgl.uniformLightingCalls++; }
	else if (loc == 17) mgl.lastFogEyeT = v;
	else if (loc == 39) mgl.lastSsaoStrength = v;
}
static void glUniform2fv(GLint loc, GLsizei count, const GLfloat *v) {
	(void)count;
	if (loc == 32) memcpy(mgl.lastContactParams, v, 2 * sizeof(GLfloat));
	else if (loc == 34) memcpy(mgl.lastInvViewport, v, 2 * sizeof(GLfloat));
	else if (loc == 36) memcpy(mgl.lastTexelSize, v, 2 * sizeof(GLfloat));
	else if (loc == 37) memcpy(mgl.lastBlurDir, v, 2 * sizeof(GLfloat));
	else if (loc == 38) memcpy(mgl.lastProjParams, v, 2 * sizeof(GLfloat));
}
static void glUniform3fv(GLint loc, GLsizei count, const GLfloat *v) {
	(void)count;
	if (loc == 8) memcpy(mgl.lastAmbient, v, 3 * sizeof(GLfloat));
	else if (loc == 24) { memcpy(mgl.lastViewOrigin, v, 3 * sizeof(GLfloat)); mgl.uniformViewOriginCalls++; }
	else if (loc == 26) memcpy(mgl.lastModelOrigin, v, 3 * sizeof(GLfloat));
	else if (loc == 31) memcpy(mgl.lastShadowLightDir, v, 3 * sizeof(GLfloat));
}
static void glUniform4fv(GLint loc, GLsizei count, const GLfloat *v) {
	if (loc == 3) {
		memcpy(mgl.lastClipPlane, v, 4 * sizeof(GLfloat));
		mgl.lastClipUniformSet = 1;
	} else if (loc == 20 && count > 0 && count <= 8) {
		memcpy(mgl.lastDlightPosRad, v, (size_t)count * 4u * sizeof(GLfloat));
		mgl.uniformDlightArrayCalls++;
	} else if (loc == 21 && count > 0 && count <= 8) {
		memcpy(mgl.lastDlightColor, v, (size_t)count * 4u * sizeof(GLfloat));
		mgl.uniformDlightArrayCalls++;
	} else if (loc == 25) {
		memcpy(mgl.lastSurfaceParams, v, 4 * sizeof(GLfloat));
		mgl.uniformSurfParamsCalls++;
	} else if (loc == 30) {
		memcpy(mgl.lastShadowParams, v, 4 * sizeof(GLfloat));
		mgl.uniformShadowParamsCalls++;
	} else if (loc == 35) {
		memcpy(mgl.lastDepthParams, v, 4 * sizeof(GLfloat));
	} else if (loc == 40) {
		memcpy(mgl.lastBloomParams, v, 4 * sizeof(GLfloat));
	} else if (loc == 41) {
		memcpy(mgl.lastPostParams, v, 4 * sizeof(GLfloat));
	}
}
static void glUniformMatrix3fv(GLint loc, GLsizei count, GLboolean transpose, const GLfloat *v) {
	(void)count; (void)transpose;
	if (loc == 27) memcpy(mgl.lastModelAxis, v, 9 * sizeof(GLfloat));
}
static void glUniformMatrix4fv(GLint loc, GLsizei count, GLboolean transpose, const GLfloat *v) {
	(void)count; (void)transpose;
	if (loc == 1) { memcpy(mgl.lastMvp, v, 16 * sizeof(GLfloat)); mgl.uniformMvpCalls++; }
	else if (loc == 29) memcpy(mgl.lastLightVP, v, 16 * sizeof(GLfloat));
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
	mgl.viewportBox[2] = 1920;
	mgl.viewportBox[3] = 1080;
	mgl.scissorBox[2] = 1920;
	mgl.scissorBox[3] = 1080;
}

int main(void) {
	char cacheDir[128];
	snprintf(cacheDir, sizeof(cacheDir), "/tmp/arbede_gles2_cache_%d", (int)getpid());
	GLES2_SetCacheDir(cacheDir);

	// 1. GLES 3.0 + HDR color_buffer_float + derivatives + depth texture, warmup & binary cache v6 cold build.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1,
	           "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic GL_EXT_color_buffer_float GL_EXT_color_buffer_half_float");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 1);
	assert(GLES2_HasDerivatives() == 1);
	assert(GLES2_Shadow_IsSupported() == 1);
	assert(GLES2_GetNeutralAuxTexture() != 0);
	assert(GLES2_GetEnvCubemapTexture() != 0);
	assert(mgl.genTexturesCalls == 2); // 1x1 neutral aux + 64x64 env cubemap
	assert(mgl.cubeFacesUploaded == 6);
	assert(mgl.generateMipmapCalls == 1);
	assert(strstr(GLES2_PipelineInfo(), "GLES 3.0") != NULL);
	assert(strstr(GLES2_PipelineInfo(), "7D") != NULL);
	int cached = -1, compiled = -1, draws = -1;
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 0 && compiled == 35 && draws == 54);
	assert(mgl.programBinarySaves == 35);
	assert(mgl.colorMask[0] == GL_TRUE && mgl.depthMask == GL_TRUE);
	assert(mgl.scissorEnabled == GL_FALSE && mgl.scissorBox[2] == 1920 && mgl.scissorBox[3] == 1080);
	assert(strstr(mgl.lastWorldFragmentSrc, "#extension GL_OES_standard_derivatives : enable") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_BuildTBN") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_GeomRoughness") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalDynamicLightsSpec") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalEnvReflect") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalParallax") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalShadow") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_BuildTBN") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_EvalEnvReflect") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_EvalShadow") != NULL);
	assert(strstr(mgl.lastMd3FragmentSrc, "Arbede_EvalParallax") == NULL); // Parallax strictly off on MD3
	assert(strstr(mgl.lastSoftAlphaSrc, "Arbede_LinearDepth") != NULL);
	assert(strstr(mgl.lastSoftAlphaSrc, "color.a *= fade;") != NULL);
	assert(strstr(mgl.lastSoftAlphaSrc, "color.rgb *= fade;") == NULL);
	assert(strstr(mgl.lastSoftAddSrc, "Arbede_LinearDepth") != NULL);
	assert(strstr(mgl.lastSoftAddSrc, "color.rgb *= fade;") != NULL);
	assert(strstr(mgl.lastSoftAddSrc, "color.a *= fade;") != NULL);
	// Phase 7D shader invariants: RF_DEPTHHACK (<= 0.305) & sky (>= 0.9995) rejection in SSAO raw, blur & apply; Karis/Sanitize; Filmic + dithering; FXAA 3.11.
	assert(strstr(mgl.lastSsaoRawSrc, "0.305") != NULL && strstr(mgl.lastSsaoRawSrc, "0.9995") != NULL);
	assert(strstr(mgl.lastSsaoBlurSrc, "0.305") != NULL && strstr(mgl.lastSsaoBlurSrc, "0.9995") != NULL);
	assert(strstr(mgl.lastSsaoApplySrc, "0.305") != NULL && strstr(mgl.lastSsaoApplySrc, "0.9995") != NULL);
	assert(strstr(mgl.lastBloomPreSrc, "Arbede_Sanitize") != NULL && strstr(mgl.lastBloomPreSrc, "Arbede_KarisWeight") != NULL);
	assert(strstr(mgl.lastCompositeSrc, "Arbede_FilmicToneMap") != NULL
	       && strstr(mgl.lastCompositeSrc, "float dither") != NULL
	       && strstr(mgl.lastCompositeSrc, "float luma") != NULL);
	assert(strstr(mgl.lastFxaaSrc, "lumaM") != NULL && strstr(mgl.lastFxaaSrc, "u_TexelSize") != NULL);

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
	int arraysBeforeShort = mgl.drawArraysCalls;
	const GLshort quadVerts[8] = { 0, 0, 0, 480, 640, 480, 640, 0 };
	GLES2_VertexPointer(2, GL_SHORT, 0, quadVerts);
	GLES2_DrawArrays(GL_TRIANGLE_FAN, 0, 4);
	assert(mgl.drawArraysCalls == arraysBeforeShort + 1);
	assert(mgl.lastDrawArraysMode == GL_TRIANGLE_FAN);
	assert(mgl.lastDrawArraysCount == 4);

	// 5. Static world BSP VBO/IBO upload (GL_STATIC_DRAW) & direct static IBO + Phase 7A/7B/7C single-pass draw.
	gles2Vert_t bspVerts[4];
	memset(bspVerts, 0, sizeof(bspVerts));
	for (int i = 0; i < 4; i++) {
		bspVerts[i].xyz[0] = (GLfloat)i;
		bspVerts[i].rgba[0] = bspVerts[i].rgba[1] = bspVerts[i].rgba[2] = bspVerts[i].rgba[3] = 255;
		bspVerts[i].normal[2] = 127;
	}
	const int bspIdx[6] = { 0, 1, 2, 0, 2, 3 };
	int chunk = -1, firstVert = -1, firstIndex = -1;
	int staticBeforeWorld = mgl.bufferDataStaticCalls;
	assert(GLES2_WorldVBO_BeginBuild() == 1);
	assert(GLES2_WorldVBO_AddSurface(bspVerts, 4, bspIdx, 6, &chunk, &firstVert, &firstIndex) == 1);
	assert(chunk == 0 && firstVert == 0 && firstIndex == 0);
	GLES2_WorldVBO_EndBuild();
	assert(GLES2_WorldVBO_ChunkCount() == 1);
	assert(mgl.bufferDataStaticCalls == staticBeforeWorld + 2); // 1 VBO + 1 IBO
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

	// 6b. Phase 7C Dynamic MD3 Shadow Mapping (1024 4-tap PCF -> 2048 9-tap PCF resize, 6D backlerp, state restore).
	const GLfloat lightVP[16] = {
		1.0f/720.0f, 0, 0, 0,
		0, 1.0f/720.0f, 0, 0,
		0, 0, -1.0f/1000.0f, 0,
		0, 0, 0, 1.0f
	};
	const GLfloat sLightDir[3] = { 0.35f, 0.25f, 0.90f };
	assert(GLES2_Shadow_BeginPass(1024, lightVP, sLightDir, 1) == 1);
	assert(GLES2_Shadow_Resolution() == 1024);
	assert(mgl.boundFramebuffer == g2.shadowFbo);
	assert(mgl.colorMask[0] == GL_FALSE && mgl.depthMask == GL_TRUE);
	assert(mgl.viewportBox[2] == 1024 && mgl.viewportBox[3] == 1024);
	assert(GLES2_MD3_DrawShadowSurface(md3Frames, 3, 2, 1, md3Frames, md3St, md3Tri, sinTable,
	                                   1, 0, 0.42f, modelOrg, modelAxis) == 1);
	assert(fabsf(mgl.lastBacklerp - 0.42f) < 1e-5f);
	assert(mgl.genBuffersCalls == genBeforeMd3 + 3); // Reuses existing MD3 GPU VBO cache
	GLES2_Shadow_EndPass(0, 0, 1920, 1080);
	assert(GLES2_Shadow_IsActive() == 1);
	assert(mgl.boundFramebuffer == 0);
	assert(mgl.colorMask[0] == GL_TRUE && mgl.viewportBox[2] == 1920 && mgl.viewportBox[3] == 1080);

	// World draw samples shadow map on TMU 5 with active PCF params.
	GLES2_WorldVBO_DrawSinglePass(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0,
	                              1, 0, 1.0f, 1.0f, NULL);
	assert(mgl.boundTex[5] == g2.shadowDepthTex);
	assert(fabsf(mgl.lastShadowParams[0] - 1.0f) < 1e-5f);
	assert(fabsf(mgl.lastShadowParams[1] - (1.0f / 1024.0f)) < 1e-6f);
	assert(fabsf(mgl.lastShadowParams[2] - 1.0f) < 1e-5f);
	assert(fabsf(mgl.lastShadowLightDir[2] - 0.90f) < 1e-5f);

	// Resizing shadow map to 2048 (Ultra 9-tap PCF) cleanly deletes previous FBO/depth texture.
	int delFboBefore = mgl.deleteFramebuffersCalls;
	assert(GLES2_Shadow_BeginPass(2048, lightVP, sLightDir, 2) == 1);
	assert(GLES2_Shadow_Resolution() == 2048);
	assert(mgl.deleteFramebuffersCalls == delFboBefore + 1);
	GLES2_Shadow_EndPass(0, 0, 1920, 1080);
	GLES2_WorldVBO_DrawSinglePass(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0,
	                              1, 0, 1.0f, 1.0f, NULL);
	assert(fabsf(mgl.lastShadowParams[2] - 2.0f) < 1e-5f);
	GLES2_Shadow_Disable();
	assert(GLES2_Shadow_IsActive() == 0);
	GLES2_WorldVBO_DrawSinglePass(0, GLES2_WorldVBO_GetStaticIndices(0, 0), 6, 1, 0,
	                              1, 0, 1.0f, 1.0f, NULL);
	assert(fabsf(mgl.lastShadowParams[0] - 0.0f) < 1e-5f);

	// 6c. Phase 7C Foot Contact Shadows draw path.
	int contactDrawsBefore = mgl.drawElementsCalls;
	const GLushort csIdx[6] = { 0, 1, 2, 0, 2, 3 };
	GLES2_DrawContactShadowPolys(bspVerts, 4, csIdx, 6, 0.44f, 1.32f);
	assert(mgl.drawElementsCalls == contactDrawsBefore + 1);
	assert(fabsf(mgl.lastContactParams[0] - 0.44f) < 1e-5f);
	assert(fabsf(mgl.lastContactParams[1] - 1.32f) < 1e-5f);

	// 6d. Phase 7D HDR Scene FBO (GL_R11F_G11F_B10F), Half-Res SSAO + Bilateral Blur, Soft Particles, Dual-Kawase Bloom, Filmic & FXAA 3.11.
	const GLfloat perspProj[16] = {
		1.0f, 0, 0, 0,
		0, 1.7778f, 0, 0,
		0, 0, -1.002f, -1.0f,
		0, 0, -8.008f, 0
	};
	assert(GLES2_SceneFBO_Begin(1280, 720, 1, 1, 4.0f, 4096.0f, perspProj) == 1);
	assert(GLES2_SceneFBO_IsActive() == 1 && GLES2_SceneFBO_IsDepthReady() == 0);
	assert(GLES2_SceneFBO_IsHDR() == 1);
	assert(GLES2_SceneFBO_ColorFormat() == GL_R11F_G11F_B10F);
	assert(mgl.boundFramebuffer == g2.sceneFbo);
	assert(mgl.lastDepthInternalFmt == GL_DEPTH_COMPONENT24);
	assert((mgl.lastClearMask & (GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT)) ==
	       (GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT));

	// Portal pause preserves color on resume (clearColor=0 clears only depth).
	GLES2_SceneFBO_PauseForPortal();
	assert(GLES2_SceneFBO_IsActive() == 0 && mgl.boundFramebuffer == 0);
	assert(GLES2_SceneFBO_Begin(1280, 720, 0, 1, 4.0f, 4096.0f, perspProj) == 1);
	assert(mgl.lastClearMask == GL_DEPTH_BUFFER_BIT);

	// Opaque depth snapshot via exact-format glBlitFramebuffer (zero feedback loop).
	assert(GLES2_SceneFBO_CopyDepth() == 1);
	assert(GLES2_SceneFBO_IsDepthReady() == 1);
	assert(mgl.blitFramebufferCalls == 1);
	assert(mgl.lastBlitMask == GL_DEPTH_BUFFER_BIT && mgl.lastBlitFilter == GL_NEAREST);
	assert(mgl.boundFramebuffer == g2.sceneFbo);

	// Pre-transparent Half-Res SSAO + Bilateral H+V Blur + GL_DST_COLOR apply onto Scene FBO.
	int fsDrawsBeforeSsao = mgl.drawArraysCalls;
	mgl.sawDstColorBlend = 0;
	GLES2_SceneFBO_ApplySSAO(1); // High (8-tap)
	assert(g2.ssaoW == 640 && g2.ssaoH == 360);
	assert(mgl.drawArraysCalls == fsDrawsBeforeSsao + 4); // raw + H blur + V blur + full-res apply
	assert(mgl.sawDstColorBlend == 1);
	assert(mgl.boundFramebuffer == g2.sceneFbo); // restored cleanly to Scene FBO for transparents!
	assert(mgl.viewportBox[2] == 1280 && mgl.viewportBox[3] == 720);
	assert(fabsf(mgl.lastProjParams[0] - 1.0f) < 1e-4f && fabsf(mgl.lastProjParams[1] - (1.0f / 1.7778f)) < 1e-3f);
	assert(fabsf(mgl.lastSsaoStrength - 0.70f) < 1e-4f);

	// Alpha-blended & additive soft particle draws bind TMU 6 depth copy and upload active zNear/zFar.
	int spDrawsBefore = mgl.drawElementsCalls;
	GLES2_DrawSoftParticleElements(6, idx, 4, dynXyz, dynSt, dynRgba, 1, 22.0f);
	assert(mgl.drawElementsCalls == spDrawsBefore + 1);
	assert(mgl.boundTex[6] == g2.sceneDepthCopyTex);
	assert(fabsf(mgl.lastInvViewport[0] - (1.0f / 1280.0f)) < 1e-6f);
	assert(fabsf(mgl.lastDepthParams[0] - 4.0f) < 1e-5f);
	assert(fabsf(mgl.lastDepthParams[1] - 4096.0f) < 1e-4f);
	assert(fabsf(mgl.lastDepthParams[2] - (1.0f / 22.0f)) < 1e-5f);

	GLES2_DrawSoftParticleElements(6, idx, 4, dynXyz, dynSt, dynRgba, 2, 22.0f);
	assert(mgl.drawElementsCalls == spDrawsBefore + 2);

	// End & Full Post-Processing (High: 4-level Bloom + Filmic ToneMap + FXAA 3.11 -> FBO 0).
	gles2PostParams_t post;
	memset(&post, 0, sizeof(post));
	post.bloomEnabled = 1;
	post.bloomUltra = 0;
	post.bloomIntensity = 0.28f;
	post.bloomThreshold = 1.05f;
	post.toneMapEnabled = 1;
	post.exposure = 1.0f;
	post.fxaaEnabled = 1;
	int fsDrawsBeforePost = mgl.drawArraysCalls;
	int invBeforePost = mgl.invalidateFramebufferCalls;
	mgl.sawAdditiveOneBlend = 0;
	GLES2_SceneFBO_EndAndPostProcess(0, 0, 1280, 720, &post);
	assert(GLES2_SceneFBO_IsActive() == 0 && GLES2_SceneFBO_IsDepthReady() == 0);
	assert(g2.bloomMipCount == 4);
	assert(g2.ldrFbo != 0);
	// 1 prefilter + 3 downsample + 3 additive upsample + 1 composite + 1 FXAA = 9 fullscreen passes
	assert(mgl.drawArraysCalls == fsDrawsBeforePost + 9);
	assert(mgl.sawAdditiveOneBlend == 1);
	assert(fabsf(mgl.lastBloomParams[0] - 1.05f) < 1e-4f); // HDR threshold preserved (not capped at 0.85)
	assert(fabsf(mgl.lastPostParams[0] - 1.0f) < 1e-4f);
	assert(fabsf(mgl.lastPostParams[1] - 0.28f) < 1e-4f);
	assert(fabsf(mgl.lastPostParams[3] - 1.0f) < 1e-4f);
	assert(mgl.boundFramebuffer == 0);
	// Invalidated: sceneDepthCopy (1) + scene depth (1) + 4 bloom mips (4) + ldrFbo (1) = 7
	assert(mgl.invalidateFramebufferCalls == invBeforePost + 7);

	// 6e. Ultra 5-level Bloom + Ultra SSAO (2) + FXAA disabled draws Composite directly to FBO 0 (zero extra copy).
	GLES2_ReleasePostProcessFBOs();
	assert(g2.ldrFbo == 0 && g2.bloomMipCount == 0);
	assert(GLES2_SceneFBO_Begin(1281, 721, 1, 1, 4.0f, 8192.0f, perspProj) == 1); // Odd resolution safety!
	assert(GLES2_SceneFBO_CopyDepth() == 1);
	GLES2_SceneFBO_ApplySSAO(2); // Ultra (12-tap)
	assert(g2.ssaoW == 640 && g2.ssaoH == 360);
	assert(fabsf(mgl.lastSsaoStrength - 0.78f) < 1e-4f);
	post.bloomUltra = 1;
	post.fxaaEnabled = 0;
	fsDrawsBeforePost = mgl.drawArraysCalls;
	GLES2_SceneFBO_EndAndPostProcess(0, 0, 1281, 721, &post);
	assert(g2.bloomMipCount == 5);
	assert(g2.ldrFbo == 0); // FXAA off => never allocates ldrFbo
	// 1 prefilter + 4 downsample + 4 upsample + 1 composite directly to FBO 0 = 10 fullscreen passes
	assert(mgl.drawArraysCalls == fsDrawsBeforePost + 10);
	assert(mgl.boundFramebuffer == 0);

	// 6f. HDR fallback hierarchy: R11F fails -> RGBA16F succeeds; wantHdr=0 -> RGBA8 + adaptive bloom threshold cap (0.85).
	GLES2_ReleaseSceneFBO();
	mgl.failR11FFbo = 1;
	assert(GLES2_SceneFBO_Begin(1280, 720, 1, 1, 4.0f, 4096.0f, perspProj) == 1);
	assert(GLES2_SceneFBO_IsHDR() == 1 && GLES2_SceneFBO_ColorFormat() == GL_RGBA16F);
	GLES2_SceneFBO_EndAndBlit(0, 0, 1280, 720);
	mgl.failR11FFbo = 0;

	// SDR (wantHdr=0 -> GL_RGBA8) caps bloom threshold at 0.85 so bloom still works cleanly on LDR targets.
	assert(GLES2_SceneFBO_Begin(1280, 720, 1, 0, 4.0f, 4096.0f, perspProj) == 1);
	assert(GLES2_SceneFBO_IsHDR() == 0 && GLES2_SceneFBO_ColorFormat() == GL_RGBA8);
	post.bloomUltra = 0;
	post.bloomThreshold = 1.10f;
	GLES2_SceneFBO_EndAndPostProcess(0, 0, 1280, 720, &post);
	assert(fabsf(mgl.lastBloomParams[0] - 0.85f) < 1e-4f);

	// 6g. Phase V71: Steady-state Shadow + Scene + CopyDepth + SSAO + PostProcess uses ZERO glGet*/glIsEnabled queries,
	// and GLES2_SyncAfterFBO preserves dlightSerial & TMU 3/4 caches.
	{
		int queriesBefore = mgl.glQueryCalls;
		unsigned int serialBefore = g2.dlightSerial;
		GLuint envBefore = g2.boundEnvTex;
		assert(GLES2_Shadow_BeginPass(2048, lightVP, sLightDir, 2) == 1);
		GLES2_Shadow_EndPass(0, 0, 1280, 720);
		GLES2_SyncAfterFBO();
		assert(g2.dlightSerial == serialBefore);
		assert(g2.boundEnvTex == envBefore);
		assert(GLES2_SceneFBO_Begin(1280, 720, 1, 0, 4.0f, 4096.0f, perspProj) == 1);
		assert(GLES2_SceneFBO_CopyDepth() == 1);
		GLES2_SceneFBO_ApplySSAO(1);
		GLES2_SyncAfterFBO();
		post.bloomUltra = 0;
		post.fxaaEnabled = 1;
		GLES2_SceneFBO_EndAndPostProcess(0, 0, 1280, 720, &post);
		GLES2_SyncAfterFBO();
		assert(mgl.glQueryCalls == queriesBefore);
		assert(g2.dlightSerial == serialBefore);
	}

	// Immediate VRAM release helpers (called by R_SyncArbedeGraphicsState when toggling presets or Custom settings).
	GLES2_ReleaseBloomFBOs();
	assert(g2.bloomMipCount == 0);
	GLES2_ReleaseLdrFBO();
	assert(g2.ldrFbo == 0);
	GLES2_ReleaseShadowFBO();
	GLES2_ReleaseSSAOFBOs();
	GLES2_ReleasePostProcessFBOs();
	GLES2_ReleaseSceneFBO();
	assert(mgl.deleteFramebuffersCalls == mgl.genFramebuffersCalls);

	int delBeforeClear = mgl.deleteBuffersCalls;
	GLES2_MD3_ClearCache();
	assert(GLES2_MD3_CacheCount() == 0);
	assert(mgl.deleteBuffersCalls == delBeforeClear + 3);

	// 7. Lifecycle shutdown cleans up ALL programs, VBOs, FBOs & textures (zero leaks); warm restart hits cache v6 (35/35).
	int createdBeforeShutdown = mgl.programsCreated;
	GLES2_Shutdown();
	assert(mgl.programsDeleted == createdBeforeShutdown);
	assert(mgl.deleteBuffersCalls == mgl.genBuffersCalls);
	assert(mgl.deleteFramebuffersCalls == mgl.genFramebuffersCalls);
	assert(mgl.deleteTexturesCalls == mgl.genTexturesCalls);
	assert(GLES2_WorldVBO_ChunkCount() == 0);

	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1,
	           "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic GL_EXT_color_buffer_float GL_EXT_color_buffer_half_float");
	GLES2_Init();
	assert(GLES2_GetNeutralAuxTexture() != 0);
	assert(GLES2_GetEnvCubemapTexture() != 0);
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 35 && compiled == 0 && draws == 54);
	assert(mgl.programBinaryLoads == 35);
	GLES2_Shutdown();

	// 8. Corrupted binary cache file falls back silently to source compilation and heals cache.
	char corruptPath[256];
	snprintf(corruptPath, sizeof(corruptPath), "%s/p_320_0_0.bin", cacheDir);
	FILE *cf = fopen(corruptPath, "wb");
	assert(cf != NULL);
	fwrite("CORRUPT!", 1, 8, cf);
	fclose(cf);

	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 1,
	           "GL_OES_standard_derivatives GL_EXT_texture_filter_anisotropic GL_EXT_color_buffer_float GL_EXT_color_buffer_half_float");
	GLES2_Init();
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 34 && compiled == 1 && draws == 54);
	GLES2_Shutdown();

	// 9. GLES 2.0 without derivatives, HDR or depth texture falls back gracefully (no shadow/Scene FBO, zero crash).
	reset_mock("OpenGL ES 2.0 Mali-400 MP", "Mali-400 MP", 0, "");
	GLES2_Init();
	assert(GLES2_IsGLES3() == 0);
	assert(GLES2_HasDerivatives() == 0);
	assert(GLES2_Shadow_IsSupported() == 0);
	assert(GLES2_Shadow_BeginPass(1024, lightVP, sLightDir, 1) == 0);
	assert(GLES2_SceneFBO_Begin(1280, 720, 1, 1, 4.0f, 4096.0f, perspProj) == 0);
	assert(strstr(GLES2_PipelineInfo(), "GLES 2.0") != NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "GL_OES_standard_derivatives") == NULL);
	assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalParallax") == NULL);
	GLES2_WarmupStats(&cached, &compiled, &draws);
	assert(cached == 0 && compiled == 35 && draws == 54);
	GLES2_Shutdown();
	assert(mgl.deleteBuffersCalls == mgl.genBuffersCalls);
	assert(mgl.deleteTexturesCalls == mgl.genTexturesCalls);

	// 10. Incomplete FBO status triggers clean fallback & deletes partial FBO/textures without leaking.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 0,
	           "GL_OES_standard_derivatives GL_EXT_color_buffer_float");
	mgl.failFboStatus = 1;
	GLES2_Init();
	assert(GLES2_Shadow_BeginPass(1024, lightVP, sLightDir, 1) == 0);
	assert(GLES2_Shadow_IsSupported() == 0);
	assert(GLES2_SceneFBO_Begin(1280, 720, 1, 1, 4.0f, 4096.0f, perspProj) == 0);
	GLES2_Shutdown();
	assert(mgl.deleteBuffersCalls == mgl.genBuffersCalls);
	assert(mgl.deleteFramebuffersCalls == mgl.genFramebuffersCalls);
	assert(mgl.deleteTexturesCalls == mgl.genTexturesCalls);

	// 11. Phase V72: K1 mediump/highp shaders, K3 World skips, O5 MD3 VS offload, O3 dlight mask, D2 zero-dlight skip, Y3 uniform dirty tracking.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 0,
	           "GL_OES_standard_derivatives GL_EXT_color_buffer_float");
	GLES2_Init();
	{
		// K1: All 9 target fragment shaders use precision mediump float and never precision highp float.
		const char *v72Shaders[10] = {
			mgl.lastWorldFragmentSrc, mgl.lastMd3FragmentSrc,
			mgl.lastSoftAlphaSrc, mgl.lastSoftAddSrc,
			mgl.lastSsaoRawSrc, mgl.lastSsaoBlurSrc, mgl.lastSsaoApplySrc,
			mgl.lastBloomPreSrc, mgl.lastCompositeSrc, mgl.lastFxaaSrc
		};
		for (int si = 0; si < 10; si++) {
			assert(strstr(v72Shaders[si], "precision mediump float;") != NULL);
			assert(strstr(v72Shaders[si], "precision highp float;") == NULL);
		}
		// K1: Depth samplers and highp protection checks.
		assert(strstr(mgl.lastWorldFragmentSrc, "uniform highp sampler2D u_ShadowMap;") != NULL);
		assert(strstr(mgl.lastSoftAlphaSrc, "uniform highp sampler2D u_SceneDepth;") != NULL);
		assert(strstr(mgl.lastSsaoRawSrc, "uniform highp sampler2D u_SceneDepth;") != NULL);
		assert(strstr(mgl.lastBloomPreSrc, "uniform highp sampler2D u_SceneDepth;") != NULL);
		assert(strstr(mgl.lastCompositeSrc, "vec3(0.0001)") != NULL);
		assert(strstr(mgl.lastCompositeSrc, "highp float ditherH") != NULL);
		assert(strstr(mgl.lastFxaaSrc, "highp float stepLen") != NULL);
		assert(strstr(mgl.lastFxaaSrc, "highp float minDist") != NULL);

		// K3: World FS skips TBN/aux when useAux<=0.5, skips GeomRoughness when specMask<=0.04, reuses viewDirH/aux0 in parallax.
		assert(strstr(mgl.lastWorldFragmentSrc, "if (useAux > 0.5)") != NULL);
		assert(strstr(mgl.lastWorldFragmentSrc, "if (specMask > 0.04)") != NULL);
		assert(strstr(mgl.lastWorldFragmentSrc, "Arbede_EvalParallax(v_Tex0, viewDirH, eyeDist") != NULL);

		// O5: MD3 VS computes v_WorldNorm/v_ViewWorld/v_ViewLocal; MD3 FS guards aux and specMask.
		assert(strstr(mgl.lastMd3VertexSrc, "v_WorldNorm") != NULL);
		assert(strstr(mgl.lastMd3VertexSrc, "v_ViewWorld") != NULL);
		assert(strstr(mgl.lastMd3VertexSrc, "v_ViewLocal") != NULL);
		assert(strstr(mgl.lastMd3FragmentSrc, "if (useAux > 0.5)") != NULL);
		assert(strstr(mgl.lastMd3FragmentSrc, "if (specMask > 0.04)") != NULL);

		// Y3 + D2: Zero-dlight consecutive draws and frames skip redundant uniform uploads.
		static const float v72Xyz[12] = { 0,0,0,0, 10,0,0,0, 0,10,0,0 };
		static const float v72Nrm[12] = { 0,0,1,0, 0,0,1,0, 0,0,1,0 };
		static const float v72St[6]   = { 0,0, 1,0, 0,1 };
		static const unsigned int v72Idx[3] = { 0, 1, 2 };
		const GLfloat v72Eye1[3] = { 10.0f, 20.0f, 30.0f };
		const GLfloat v72Eye2[3] = { 50.0f, 60.0f, 70.0f };
		GLES2_SetDynamicLights(0, NULL, NULL);
		GLES2_SetViewOrigin(v72Eye1);
		GLES2_SetAuxTexture(0, 0);
		GLES2_SetSurfaceDlightMask(0);

		int mvp0 = mgl.uniformMvpCalls;
		int vo0  = mgl.uniformViewOriginCalls;
		int sp0  = mgl.uniformSurfParamsCalls;
		int sh0  = mgl.uniformShadowParamsCalls;
		int nd0  = mgl.uniformNumDlightsCalls;
		int da0  = mgl.uniformDlightArrayCalls;
		int lt0  = mgl.uniformLightingCalls;

		// 1st draw populates per-program caches.
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.uniformMvpCalls == mvp0 + 1);
		assert(mgl.uniformViewOriginCalls == vo0 + 1);
		assert(mgl.uniformSurfParamsCalls == sp0 + 1);
		assert(mgl.uniformShadowParamsCalls == sh0 + 1);
		assert(mgl.uniformNumDlightsCalls == nd0 + 1);
		assert(mgl.uniformDlightArrayCalls == da0);
		assert(mgl.uniformLightingCalls == lt0 + 2);
		assert(mgl.lastNumDlights == 0);

		// 2nd identical draw uploads ZERO redundant uniforms.
		GLES2_SetDynamicLights(0, NULL, NULL);
		GLES2_SetViewOrigin(v72Eye1);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.uniformMvpCalls == mvp0 + 1);
		assert(mgl.uniformViewOriginCalls == vo0 + 1);
		assert(mgl.uniformSurfParamsCalls == sp0 + 1);
		assert(mgl.uniformShadowParamsCalls == sh0 + 1);
		assert(mgl.uniformNumDlightsCalls == nd0 + 1);
		assert(mgl.uniformDlightArrayCalls == da0);
		assert(mgl.uniformLightingCalls == lt0 + 2);

		// D2 across frame boundary: GLES2_ResetFrameState + 0 dlights still does NOT re-upload u_NumDlights.
		GLES2_ResetFrameState();
		GLES2_SetDynamicLights(0, NULL, NULL);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.uniformNumDlightsCalls == nd0 + 1);
		assert(mgl.uniformMvpCalls == mvp0 + 2);
		assert(mgl.uniformViewOriginCalls == vo0 + 2);
		assert(mgl.uniformShadowParamsCalls == sh0 + 2);

		// Mutating viewOrigin or matrix immediately re-uploads only the dirty uniform.
		GLES2_SetViewOrigin(v72Eye2);
		GLES2_Translatef(1.0f, 2.0f, 3.0f);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.uniformMvpCalls == mvp0 + 3);
		assert(mgl.uniformViewOriginCalls == vo0 + 3);

		// O3: Active dlight masked off for unlit world surface, toggled on/off without re-uploading arrays.
		const GLfloat dlPos[4] = { 100.0f, 50.0f, 20.0f, 1.0f / 250.0f };
		const GLfloat dlCol[4] = { 1.0f, 0.5f, 0.1f, 1.0f };
		GLES2_SetDynamicLights(1, dlPos, dlCol);
		int daBefore = mgl.uniformDlightArrayCalls;
		int ndBefore = mgl.uniformNumDlightsCalls;

		// Unlit surface (allowDlights=0): still stays 0 with ZERO uploads!
		GLES2_SetSurfaceDlightMask(0);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.lastNumDlights == 0);
		assert(mgl.uniformDlightArrayCalls == daBefore);
		assert(mgl.uniformNumDlightsCalls == ndBefore);

		// Lit surface (allowDlights=1): uploads count=1 + posRad/color arrays once.
		GLES2_SetSurfaceDlightMask(1);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.lastNumDlights == 1);
		assert(mgl.uniformDlightArrayCalls == daBefore + 2);
		assert(mgl.uniformNumDlightsCalls == ndBefore + 1);

		// Toggle 1 -> 0 -> 1 on same dlightSerial: ONLY u_NumDlights changes, ZERO array re-uploads!
		GLES2_SetSurfaceDlightMask(0);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.lastNumDlights == 0);
		GLES2_SetSurfaceDlightMask(1);
		GLES2_DrawWorldLitElements(3, v72Idx, 3, v72Xyz, v72Nrm, v72St, 2, v72St, 2, NULL, 1, 0, 1.0f, 1.0f, NULL);
		assert(mgl.lastNumDlights == 1);
		assert(mgl.uniformDlightArrayCalls == daBefore + 2);
		assert(mgl.uniformNumDlightsCalls == ndBefore + 3);

		// Y3 MD3: u_XyzScale uploaded once per program, not on every MD3 draw.
		static const short md3Verts[12] = { 0,0,0,0, 64,0,0,0, 0,64,0,0 };
		static const float md3St[6] = { 0,0, 1,0, 0,1 };
		static const int md3Tris[3] = { 0, 1, 2 };
		float sinTab[1024];
		for (int k = 0; k < 1024; k++) sinTab[k] = sinf((float)k * (6.2831853f / 1024.0f));
		const float amb[3] = { 0.3f, 0.3f, 0.3f };
		const float dirC[3] = { 0.7f, 0.7f, 0.7f };
		const float dirV[3] = { 0.0f, 0.0f, 1.0f };
		int xyz0 = mgl.uniformXyzScaleCalls;
		assert(GLES2_MD3_DrawSurface(md3Verts, 3, 1, 1, md3Verts, md3St, md3Tris, sinTab, 0, 0, 0.0f, amb, dirC, dirV, 1.0f) == 1);
		assert(GLES2_MD3_DrawSurface(md3Verts, 3, 1, 1, md3Verts, md3St, md3Tris, sinTab, 0, 0, 0.0f, amb, dirC, dirV, 1.0f) == 1);
		assert(mgl.uniformXyzScaleCalls == xyz0 + 1);
	}
	GLES2_Shutdown();
	assert(mgl.deleteBuffersCalls == mgl.genBuffersCalls);
	assert(mgl.deleteTexturesCalls == mgl.genTexturesCalls);

	// 12. Phase V73: TBDR clears & invalidations, double depth clear skip, BloomPre direct depth, SSAO Y4, Bloom O2, FXAA O1.
	reset_mock("OpenGL ES 3.2 V@0530.0 (Adreno)", "Adreno 740", 0,
	           "GL_OES_standard_derivatives GL_EXT_color_buffer_float GL_EXT_color_buffer_half_float");
	GLES2_Init();
	{
		// Y4 + O1 shader structure checks.
		assert(strstr(mgl.lastSsaoRawSrc, "Arbede_SsaoTap") != NULL);
		assert(strstr(mgl.lastSsaoRawSrc, "highp mat2 rot") != NULL);
		assert(strstr(mgl.lastSsaoRawSrc, "dFdx(cPos)") != NULL);
		assert(strstr(mgl.lastSsaoRawSrc, "cos(a)") == NULL);
		assert(strstr(mgl.lastSsaoRawSrc, "sqrt(frac)") == NULL);
		assert(strstr(mgl.lastSsaoBlurSrc, "exp(") == NULL);
		assert(strstr(mgl.lastSsaoBlurSrc, "1.0 + float(dzScaled)") != NULL);
		assert(strstr(mgl.lastFxaaSrc, "if (done1 && done2) break;") != NULL);

		// K4: Shadow FBO invalidation after 3D draws.
		assert(GLES2_Shadow_BeginPass(1024, lightVP, sLightDir, 1) == 1);
		GLES2_Shadow_EndPass(0, 0, 2340, 1080);
		assert(GLES2_Shadow_IsActive() == 1);
		int inv0 = mgl.invalidateFramebufferCalls;
		GLES2_Shadow_Invalidate();
		assert(GLES2_Shadow_IsActive() == 0);
		assert(mgl.invalidateFramebufferCalls == inv0 + 1);
		assert(mgl.lastInvalidatedAttachment == GL_DEPTH_ATTACHMENT);

		// K4: Double depth clear elimination via ConsumeInitialClear (full clear vs depth-only clear).
		assert(GLES2_SceneFBO_Begin(2340, 1080, 1, 1, 4.0f, 4096.0f, perspProj) == 1);
		assert(GLES2_SceneFBO_ConsumeInitialClear() == (GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT));
		assert(GLES2_SceneFBO_ConsumeInitialClear() == 0);

		// K4 + O2: Standard profile empty corridor skips CopyDepth, BloomPre still reads sceneDepthTex, starts at 1/4 res (3 mips).
		gles2PostParams_t pStd;
		memset(&pStd, 0, sizeof(pStd));
		pStd.bloomEnabled = 1;
		pStd.bloomUltra = 0;
		pStd.bloomQuarter = 1;
		pStd.bloomIntensity = 0.28f;
		pStd.bloomThreshold = 1.0f;
		pStd.toneMapEnabled = 1;
		pStd.exposure = 1.0f;
		pStd.fxaaEnabled = 1;
		int clr0 = mgl.clearCalls;
		inv0 = mgl.invalidateFramebufferCalls;
		GLES2_SceneFBO_EndAndPostProcess(0, 0, 2340, 1080, &pStd);
		assert(g2.bloomMipCount == 3);
		assert(g2.bloomW[0] == 585 && g2.bloomH[0] == 270);
		assert(g2.bloomColorFormat == GL_R11F_G11F_B10F);
		assert(fabsf(mgl.lastBloomParams[3] - 1.0f) < 1e-4f); // BloomPre used sceneDepthTex directly without CopyDepth!
		// Overwrite clears: BloomPre(1) + 2 Downsamples(2) + ldrFbo Composite(1) + FBO 0 FXAA(1) = 5 (2 additive upsamples NOT cleared)
		assert(mgl.clearCalls == clr0 + 5);
		// Invalidations without CopyDepth: sceneDepth(1) + 3 bloom mips(3) + ldrFbo(1) = 5
		assert(mgl.invalidateFramebufferCalls == inv0 + 5);

		// Y4: High SSAO caps long edge to 960px (960x443 on 2340x1080); TBDR clears all 3 SSAO overwrite passes (NOT blended Pass 4).
		assert(GLES2_SceneFBO_Begin(2340, 1080, 0, 1, 4.0f, 4096.0f, perspProj) == 1);
		assert(GLES2_SceneFBO_ConsumeInitialClear() == GL_DEPTH_BUFFER_BIT);
		assert(GLES2_SceneFBO_CopyDepth() == 1);
		clr0 = mgl.clearCalls;
		GLES2_SceneFBO_ApplySSAO(1);
		assert(g2.ssaoW == 960 && g2.ssaoH == 443);
		assert(mgl.clearCalls == clr0 + 3); // Raw + H-Blur + V-Blur cleared; blended Apply NOT cleared!

		// High Bloom: 4 mips starting at 1/2 res (1170x540).
		pStd.bloomQuarter = 0;
		pStd.bloomUltra = 0;
		GLES2_SceneFBO_EndAndPostProcess(0, 0, 2340, 1080, &pStd);
		assert(g2.bloomMipCount == 4);
		assert(g2.bloomW[0] == 1170 && g2.bloomH[0] == 540);

		// Y4 + O2: Ultra preserves full half-res SSAO (1170x540) + 5-mip half-res Bloom!
		assert(GLES2_SceneFBO_Begin(2340, 1080, 1, 1, 4.0f, 4096.0f, perspProj) == 1);
		assert(GLES2_SceneFBO_CopyDepth() == 1);
		GLES2_SceneFBO_ApplySSAO(2);
		assert(g2.ssaoW == 1170 && g2.ssaoH == 540);
		pStd.bloomUltra = 1;
		GLES2_SceneFBO_EndAndPostProcess(0, 0, 2340, 1080, &pStd);
		assert(g2.bloomMipCount == 5);
		assert(g2.bloomW[0] == 1170 && g2.bloomH[0] == 540);

		// O2: When R11F fails and sceneFbo falls back to RGBA16F, Bloom uses compact 32-bit GL_RGBA8 (never 64-bit RGBA16F).
		GLES2_ReleasePostProcessFBOs();
		GLES2_ReleaseSceneFBO();
		mgl.failR11FFbo = 1;
		assert(GLES2_SceneFBO_Begin(1280, 720, 1, 1, 4.0f, 4096.0f, perspProj) == 1);
		assert(GLES2_SceneFBO_ColorFormat() == GL_RGBA16F);
		pStd.bloomUltra = 0;
		pStd.bloomQuarter = 0;
		GLES2_SceneFBO_EndAndPostProcess(0, 0, 1280, 720, &pStd);
		assert(g2.bloomColorFormat == GL_RGBA8);
		mgl.failR11FFbo = 0;
	}
	GLES2_Shutdown();
	assert(mgl.deleteBuffersCalls == mgl.genBuffersCalls);
	assert(mgl.deleteFramebuffersCalls == mgl.genFramebuffersCalls);
	assert(mgl.deleteTexturesCalls == mgl.genTexturesCalls);

	// Clean temporary cache directory.
	char rmCmd[256];
	snprintf(rmCmd, sizeof(rmCmd), "rm -rf %s", cacheDir);
	assert(system(rmCmd) == 0);

	printf("gles2_test: all assertions passed\n");
	return 0;
}
