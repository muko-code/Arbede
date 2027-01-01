/**
 * OpenAL cross platform audio library
 * Copyright (C) 2010 by Chris Robinson
 * This library is free software; you can redistribute it and/or
 *  modify it under the terms of the GNU Library General Public
 *  License as published by the Free Software Foundation; either
 *  version 2 of the License, or (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 *  Library General Public License for more details.
 *
 * You should have received a copy of the GNU Library General Public
 *  License along with this library; if not, write to the
 *  Free Software Foundation, Inc., 59 Temple Place - Suite 330,
 *  Boston, MA  02111-1307, USA.
 * Or go to http://www.gnu.org/copyleft/lgpl.html
 */

#include "config.h"

#include <stdlib.h>
#include <jni.h>
#include <pthread.h>
#include <stdatomic.h>
#include <unistd.h>
#include "alMain.h"
#include "AL/al.h"
#include "AL/alc.h"
#include "AL/android.h"

typedef void ( * SDL_ANDROID_ApplicationPutToBackgroundCallback_t ) (void);

#ifdef AL_SDL_ONPAUSE_CALLBACK
extern int SDL_ANDROID_PlaybackAllowed(void);
extern int SDL_ANDROID_SetOpenALPutToBackgroundCallback(
		SDL_ANDROID_ApplicationPutToBackgroundCallback_t PutToBackground,
		SDL_ANDROID_ApplicationPutToBackgroundCallback_t Restored );
#endif

static atomic_int doPause;

static const ALCchar android_device[] = "Android Default";

static JavaVM* javaVM = NULL;

static jclass cAudioTrack = NULL;

static jmethodID mAudioTrack;
static jmethodID mGetMinBufferSize;
static jmethodID mPlay;
static jmethodID mStop;
static jmethodID mRelease;
static jmethodID mWrite;
static jmethodID mPause;
static jmethodID mFlush;

jint JNI_OnLoad(JavaVM* vm, void* reserved)
{
    javaVM = vm;
    return JNI_VERSION_1_2;
}

static JNIEnv* GetEnv()
{
    JNIEnv* env = NULL;
    if (javaVM) (*javaVM)->GetEnv(javaVM, (void**)&env, JNI_VERSION_1_2);
    return env;
}

typedef struct
{
    pthread_t thread;
    atomic_int running;
} AndroidData;

#define STREAM_MUSIC 3
#define CHANNEL_CONFIGURATION_MONO 2
#define CHANNEL_CONFIGURATION_STEREO 3
#define CHANNEL_OUT_MONO 4
#define CHANNEL_OUT_STEREO 12
#define ENCODING_PCM_8BIT 3
#define ENCODING_PCM_16BIT 2
#define MODE_STREAM 1
#define USAGE_GAME 14
#define CONTENT_TYPE_SONIFICATION 4
#define AUDIO_SESSION_ID_GENERATE 0

static jobject create_game_audio_track(JNIEnv* env, int sampleRateInHz, int isMono,
                                       int audioFormat, int trackBytes)
{
    jclass cAttrBuilder = (*env)->FindClass(env, "android/media/AudioAttributes$Builder");
    jclass cFmtBuilder = (*env)->FindClass(env, "android/media/AudioFormat$Builder");
    if (cAttrBuilder && cFmtBuilder) {
        jmethodID mAttrInit = (*env)->GetMethodID(env, cAttrBuilder, "<init>", "()V");
        jmethodID mSetUsage = (*env)->GetMethodID(env, cAttrBuilder, "setUsage", "(I)Landroid/media/AudioAttributes$Builder;");
        jmethodID mSetContent = (*env)->GetMethodID(env, cAttrBuilder, "setContentType", "(I)Landroid/media/AudioAttributes$Builder;");
        jmethodID mAttrBuild = (*env)->GetMethodID(env, cAttrBuilder, "build", "()Landroid/media/AudioAttributes;");

        jmethodID mFmtInit = (*env)->GetMethodID(env, cFmtBuilder, "<init>", "()V");
        jmethodID mSetRate = (*env)->GetMethodID(env, cFmtBuilder, "setSampleRate", "(I)Landroid/media/AudioFormat$Builder;");
        jmethodID mSetChan = (*env)->GetMethodID(env, cFmtBuilder, "setChannelMask", "(I)Landroid/media/AudioFormat$Builder;");
        jmethodID mSetEnc = (*env)->GetMethodID(env, cFmtBuilder, "setEncoding", "(I)Landroid/media/AudioFormat$Builder;");
        jmethodID mFmtBuild = (*env)->GetMethodID(env, cFmtBuilder, "build", "()Landroid/media/AudioFormat;");

        jmethodID mTrackModern = (*env)->GetMethodID(env, cAudioTrack, "<init>",
            "(Landroid/media/AudioAttributes;Landroid/media/AudioFormat;III)V");

        if (mAttrInit && mSetUsage && mSetContent && mAttrBuild &&
            mFmtInit && mSetRate && mSetChan && mSetEnc && mFmtBuild && mTrackModern) {
            jobject ab = (*env)->NewObject(env, cAttrBuilder, mAttrInit);
            if (ab) {
                jobject ab1 = (*env)->CallObjectMethod(env, ab, mSetUsage, USAGE_GAME);
                jobject ab2 = ab1 ? (*env)->CallObjectMethod(env, ab1, mSetContent, CONTENT_TYPE_SONIFICATION) : NULL;
                jobject attrs = ab2 ? (*env)->CallObjectMethod(env, ab2, mAttrBuild) : NULL;
                jobject fb = attrs ? (*env)->NewObject(env, cFmtBuilder, mFmtInit) : NULL;
                jobject fb1 = fb ? (*env)->CallObjectMethod(env, fb, mSetRate, sampleRateInHz) : NULL;
                jobject fb2 = fb1 ? (*env)->CallObjectMethod(env, fb1, mSetChan, isMono ? CHANNEL_OUT_MONO : CHANNEL_OUT_STEREO) : NULL;
                jobject fb3 = fb2 ? (*env)->CallObjectMethod(env, fb2, mSetEnc, audioFormat) : NULL;
                jobject fmt = fb3 ? (*env)->CallObjectMethod(env, fb3, mFmtBuild) : NULL;
                jobject track = fmt ? (*env)->NewObject(env, cAudioTrack, mTrackModern,
                    attrs, fmt, trackBytes, MODE_STREAM, AUDIO_SESSION_ID_GENERATE) : NULL;
                if ((*env)->ExceptionCheck(env)) {
                    (*env)->ExceptionClear(env);
                    track = NULL;
                }
                if (fmt) (*env)->DeleteLocalRef(env, fmt);
                if (fb3) (*env)->DeleteLocalRef(env, fb3);
                if (fb2) (*env)->DeleteLocalRef(env, fb2);
                if (fb1) (*env)->DeleteLocalRef(env, fb1);
                if (fb) (*env)->DeleteLocalRef(env, fb);
                if (attrs) (*env)->DeleteLocalRef(env, attrs);
                if (ab2) (*env)->DeleteLocalRef(env, ab2);
                if (ab1) (*env)->DeleteLocalRef(env, ab1);
                (*env)->DeleteLocalRef(env, ab);
                (*env)->DeleteLocalRef(env, cAttrBuilder);
                (*env)->DeleteLocalRef(env, cFmtBuilder);
                if (track) return track;
                goto legacy;
            }
        }
    }
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
    if (cAttrBuilder) (*env)->DeleteLocalRef(env, cAttrBuilder);
    if (cFmtBuilder) (*env)->DeleteLocalRef(env, cFmtBuilder);
legacy:
    return (*env)->NewObject(env, cAudioTrack, mAudioTrack,
        STREAM_MUSIC, sampleRateInHz,
        isMono ? CHANNEL_CONFIGURATION_MONO : CHANNEL_CONFIGURATION_STEREO,
        audioFormat, trackBytes, MODE_STREAM);
}

static void* thread_function(void* arg)
{
    ALCdevice* device = (ALCdevice*)arg;
    AndroidData* data = (AndroidData*)device->ExtraData;

    JNIEnv* env;
    (*javaVM)->AttachCurrentThread(javaVM, &env, NULL);

    (*env)->PushLocalFrame(env, 16);

    int sampleRateInHz = device->Frequency;
    int isMono = aluChannelsFromFormat(device->Format) == 1;
    int channelConfig = isMono ? CHANNEL_OUT_MONO : CHANNEL_OUT_STEREO;
    int audioFormat = aluBytesFromFormat(device->Format) == 1 ? ENCODING_PCM_8BIT : ENCODING_PCM_16BIT;

    int bufferSizeInBytes = (*env)->CallStaticIntMethod(env, cAudioTrack, 
        mGetMinBufferSize, sampleRateInHz, channelConfig, audioFormat);
    if (bufferSizeInBytes <= 0) {
        bufferSizeInBytes = (*env)->CallStaticIntMethod(env, cAudioTrack,
            mGetMinBufferSize, sampleRateInHz,
            isMono ? CHANNEL_CONFIGURATION_MONO : CHANNEL_CONFIGURATION_STEREO, audioFormat);
    }

    int bufferSizeInSamples = bufferSizeInBytes / aluFrameSizeFromFormat(device->Format);

    jobject track = create_game_audio_track(env, sampleRateInHz, isMono, audioFormat,
        device->NumUpdates * bufferSizeInBytes);

	jarray buffer = (*env)->NewByteArray(env, bufferSizeInBytes);

	int playing = 0;
	while (data->running)
	{
		int allowed = !doPause;
#ifdef AL_SDL_ONPAUSE_CALLBACK
		allowed = allowed && SDL_ANDROID_PlaybackAllowed();
#endif
		if (allowed != playing)
		{
			(*env)->CallNonvirtualVoidMethod(env, track, cAudioTrack, allowed ? mPlay : mPause);
			if (!allowed)
				(*env)->CallNonvirtualVoidMethod(env, track, cAudioTrack, mFlush);
			playing = allowed;
		}
		if (!playing)
		{
			// Recheck running even when the device is closed while paused.
			usleep(20000);
			continue;
		}

		void* pBuffer = (*env)->GetPrimitiveArrayCritical(env, buffer, NULL);

		if (pBuffer)
		{
			aluMixData(device, pBuffer, bufferSizeInSamples);
			(*env)->ReleasePrimitiveArrayCritical(env, buffer, pBuffer, 0);

			(*env)->CallNonvirtualIntMethod(env, track, cAudioTrack, mWrite, buffer, 0, bufferSizeInBytes);
		}
		else
		{
			AL_PRINT("Failed to get pointer to array bytes");
		}
	}
	
	(*env)->CallNonvirtualVoidMethod(env, track, cAudioTrack, mStop);
	(*env)->CallNonvirtualVoidMethod(env, track, cAudioTrack, mRelease);

    (*env)->PopLocalFrame(env, NULL);

    (*javaVM)->DetachCurrentThread(javaVM);
    return NULL;
}

static ALCboolean android_open_playback(ALCdevice *device, const ALCchar *deviceName)
{
    JNIEnv* env = GetEnv();
    AndroidData* data;
    int channels;
    int bytes;

#ifdef AL_SDL_ONPAUSE_CALLBACK
    SDL_ANDROID_SetOpenALPutToBackgroundCallback(al_android_pause_playback, al_android_resume_playback);
#endif
    if (!cAudioTrack)
    {
        /* Cache AudioTrack class and it's method id's
         * And do this only once!
         */
        jclass localAudioTrack = (*env)->FindClass(env, "android/media/AudioTrack");
        if (!localAudioTrack)
        {
            AL_PRINT("android.media.AudioTrack class is not found. Are you running at least 1.5 version?");
            return ALC_FALSE;
        }

        cAudioTrack = (*env)->NewGlobalRef(env, localAudioTrack);
        (*env)->DeleteLocalRef(env, localAudioTrack);

        mAudioTrack = (*env)->GetMethodID(env, cAudioTrack, "<init>", "(IIIIII)V");
        mGetMinBufferSize = (*env)->GetStaticMethodID(env, cAudioTrack, "getMinBufferSize", "(III)I");
        mPlay = (*env)->GetMethodID(env, cAudioTrack, "play", "()V");
		mPause = (*env)->GetMethodID(env, cAudioTrack, "pause", "()V");
		mFlush = (*env)->GetMethodID(env, cAudioTrack, "flush", "()V");
        mStop = (*env)->GetMethodID(env, cAudioTrack, "stop", "()V");
        mRelease = (*env)->GetMethodID(env, cAudioTrack, "release", "()V");
        mWrite = (*env)->GetMethodID(env, cAudioTrack, "write", "([BII)I");
    }

    if (!deviceName)
    {
        deviceName = android_device;
    }
    else if (strcmp(deviceName, android_device) != 0)
    {
        return ALC_FALSE;
    }

    data = (AndroidData*)calloc(1, sizeof(*data));
    device->szDeviceName = strdup(deviceName);
    device->ExtraData = data;
    return ALC_TRUE;
}

static void android_close_playback(ALCdevice *device)
{
    AndroidData* data = (AndroidData*)device->ExtraData;
    if (data != NULL)
    {
        free(data);
        device->ExtraData = NULL;
    }
}

static ALCboolean android_reset_playback(ALCdevice *device)
{
    AndroidData* data = (AndroidData*)device->ExtraData;

    if (aluChannelsFromFormat(device->Format) >= 2)
    {
        device->Format = aluBytesFromFormat(device->Format) >= 2 ? AL_FORMAT_STEREO16 : AL_FORMAT_STEREO8;
    }
    else
    {
        device->Format = aluBytesFromFormat(device->Format) >= 2 ? AL_FORMAT_MONO16 : AL_FORMAT_MONO8;
    }

    SetDefaultChannelOrder(device);

    data->running = 1;
    pthread_create(&data->thread, NULL, thread_function, device);

    return ALC_TRUE;
}

static void android_stop_playback(ALCdevice *device)
{
    AndroidData* data = (AndroidData*)device->ExtraData;

    if (data->running)
    {
        data->running = 0;
        pthread_join(data->thread, NULL);
    }
}

static ALCboolean android_open_capture(ALCdevice *pDevice, const ALCchar *deviceName)
{
    (void)pDevice;
    (void)deviceName;
    return ALC_FALSE;
}

static void android_close_capture(ALCdevice *pDevice)
{
    (void)pDevice;
}

static void android_start_capture(ALCdevice *pDevice)
{
    (void)pDevice;
}

static void android_stop_capture(ALCdevice *pDevice)
{
    (void)pDevice;
}

static void android_capture_samples(ALCdevice *pDevice, ALCvoid *pBuffer, ALCuint lSamples)
{
    (void)pDevice;
    (void)pBuffer;
    (void)lSamples;
}

static ALCuint android_available_samples(ALCdevice *pDevice)
{
    (void)pDevice;
    return 0;
}


static const BackendFuncs android_funcs = {
    android_open_playback,
    android_close_playback,
    android_reset_playback,
    android_stop_playback,
    android_open_capture,
    android_close_capture,
    android_start_capture,
    android_stop_capture,
    android_capture_samples,
    android_available_samples
};

void alc_android_init(BackendFuncs *func_list)
{
    *func_list = android_funcs;
}

void alc_android_deinit(void)
{
    JNIEnv* env = GetEnv();

    /* release cached AudioTrack class */
    (*env)->DeleteGlobalRef(env, cAudioTrack);
}

void alc_android_probe(int type)
{
    if (type == DEVICE_PROBE)
    {
        AppendDeviceList(android_device);
    }
    else if (type == ALL_DEVICE_PROBE)
    {
        AppendAllDeviceList(android_device);
    }
}
AL_API void AL_APIENTRY al_android_pause_playback()
{
	doPause=1;
	AL_PRINT("Audio paused.");
}
AL_API void AL_APIENTRY al_android_resume_playback()
{
	doPause=0;
	AL_PRINT("Audio resumed.");
}
