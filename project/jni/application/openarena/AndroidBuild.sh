#!/bin/sh

LOCAL_PATH=`dirname $0`
LOCAL_PATH=`cd $LOCAL_PATH && pwd`

env PATH=`pwd`/..:$PATH CFLAGS="-Oz -flto=thin" \
LDFLAGS="-Wl,-z,max-page-size=16384 -L$LOCAL_PATH/../../../obj/local/$1 -Oz -flto=thin -lGLESv2" \
../setEnvironment-$1.sh make -j8 -C engine release V=1 \
PLATFORM=android ARCH=$1 USE_GLES=1 USE_GLES2=1 USE_LOCAL_HEADERS=0 BUILD_CLIENT_SMP=0 \
USE_OPENAL=1 USE_OPENAL_DLOPEN=0 USE_VOIP=1 USE_CURL=1 USE_CURL_DLOPEN=0 USE_CODEC_VORBIS=1 USE_MUMBLE=0 USE_FREETYPE=1 \
USE_RENDERER_DLOPEN=0 USE_INTERNAL_ZLIB=0 USE_INTERNAL_JPEG=1 BUILD_RENDERER_REND2=0 C_ONLY=1 && \
echo "Copying engine/build/release-android-$1/openarena.$1 -> libapplication-$1.so" && \
cp -f engine/build/release-android-$1/openarena.$1 libapplication-$1.so || exit 1
exit 0
