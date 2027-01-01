/*
Simple DirectMedia Layer
Java source code (C) 2009-2014 Sergii Pylypenko

This software is provided 'as-is', without any express or implied
warranty.  In no event will the authors be held liable for any damages
arising from the use of this software.

Permission is granted to anyone to use this software for any purpose,
including commercial applications, and to alter it and redistribute it
freely, subject to the following restrictions:

1. The origin of this software must not be misrepresented; you must not
   claim that you wrote the original software. If you use this software
   in a product, an acknowledgment in the product documentation would be
   appreciated but is not required. 
2. Altered source versions must be plainly marked as such, and must not be
   misrepresented as being the original software.
3. This notice may not be removed or altered from any source distribution.
*/

package net.sourceforge.clonekeenplus;


import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.media.AudioAttributes;
import android.media.AudioTrack;
import android.media.AudioManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder.AudioSource;
import android.util.Log;
import android.Manifest;
import android.content.pm.PackageManager;


class AudioThread
{

	private final MainActivity mParent;
	private final HandlerThread control = new HandlerThread("SDL audio control");
	private final Handler handler;
	private final GameAudioFocus focus;
	private final Runnable acquireTask;
	private final Runnable abandonTask;
	private final Runnable pauseSurfaceTask;
	private final Runnable resumeSurfaceTask;
	private final Runnable updatePlaybackTask = this::updatePlayback;
	private volatile AudioTrack mAudio;
	private byte[] mAudioBuffer;
	private int mVirtualBufSize;
	private volatile boolean playing;
	private boolean focused;
	private boolean surfaceActive = true;

	public AudioThread(MainActivity parent)
	{
		mParent = parent;
		nativeAudioInitJavaCallbacks();
		nativeAllowPlayback(false);
		control.start();
		handler = new Handler(control.getLooper());
		focus = new GameAudioFocus(parent.getSystemService(AudioManager.class), handler, granted -> {
			focused = granted;
			updatePlayback();
		});
		acquireTask = focus::acquire;
		abandonTask = focus::abandon;
		pauseSurfaceTask = () -> {
			surfaceActive = false;
			updatePlayback();
		};
		resumeSurfaceTask = () -> {
			surfaceActive = true;
			updatePlayback();
		};
	}

	void foreground(boolean active)
	{
		handler.post(active ? acquireTask : abandonTask);
	}

	void close()
	{
		handler.post(() -> {
			focus.abandon();
			control.quitSafely();
		});
	}

	// Only the control thread changes AudioTrack state. Never hold a lock across write().
	private void updatePlayback()
	{
		boolean allowed = focused && surfaceActive;
		playing = false;
		nativeAllowPlayback(allowed);
		AudioTrack track = mAudio;
		if (track != null && track.getState() == AudioTrack.STATE_INITIALIZED) {
			if (allowed) {
				track.play();
			} else {
				track.pause();
				track.flush();
			}
		}
		playing = allowed;
	}

	public int fillBuffer()
	{
		AudioTrack track = mAudio;
		if (playing && track != null && track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING)
			track.write(mAudioBuffer, 0, mVirtualBufSize);
		else
			SystemClock.sleep(10);
		return 1;
	}

	public int initAudio(int rate, int channels, int encoding, int bufSize)
	{
			if( mAudio == null )
			{
					channels = ( channels == 1 ) ? AudioFormat.CHANNEL_OUT_MONO :
													AudioFormat.CHANNEL_OUT_STEREO;
					encoding = ( encoding == 1 ) ? AudioFormat.ENCODING_PCM_16BIT :
													AudioFormat.ENCODING_PCM_8BIT;

					mVirtualBufSize = bufSize;

					int minBuf = AudioTrack.getMinBufferSize( rate, channels, encoding );
					if( minBuf > bufSize )
						bufSize = minBuf;

					if(Globals.AudioBufferConfig != 0) {    // application's choice - use minimal buffer
						bufSize = (int)((float)bufSize * (((float)(Globals.AudioBufferConfig - 1) * 2.5f) + 1.0f));
						mVirtualBufSize = bufSize;
					}
					mAudioBuffer = new byte[bufSize];

					AudioAttributes attrs = new AudioAttributes.Builder()
							.setUsage(AudioAttributes.USAGE_GAME)
							.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
							.build();
					AudioFormat format = new AudioFormat.Builder()
							.setSampleRate(rate)
							.setChannelMask(channels)
							.setEncoding(encoding)
							.build();
					mAudio = new AudioTrack.Builder()
							.setAudioAttributes(attrs)
							.setAudioFormat(format)
							.setBufferSizeInBytes(bufSize)
							.setTransferMode(AudioTrack.MODE_STREAM)
							.build();
					handler.post(updatePlaybackTask);
			}
			return mVirtualBufSize;
	}
	
	public byte[] getBuffer()
	{
		return mAudioBuffer;
	}
	
	public int deinitAudio()
	{
		AudioTrack track = mAudio;
		mAudio = null;
		if (track != null) handler.post(track::release);
		mAudioBuffer = null;
		return 1;
	}
	
	public int initAudioThread()
	{
		// Make audio thread priority higher so audio thread won't get underrun
		Thread.currentThread().setPriority(Thread.MAX_PRIORITY);
		return 1;
	}
	
	public int pauseAudioPlayback()
	{
		handler.post(pauseSurfaceTask);
		return 1;
	}

	public int resumeAudioPlayback()
	{
		handler.post(resumeSurfaceTask);
		return 1;
	}

	private static native void nativeAllowPlayback(boolean allowed);
	private native int nativeAudioInitJavaCallbacks();

	// ----- Audio recording -----

	private volatile RecordingThread recording;

	private byte[] startRecording(int rate, int channels, int encoding, int bufsize)
	{
		if (!playing || recording != null || bufsize <= 0) return null;
		if (mParent.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
			mParent.runOnUiThread(() -> {
				if (playing && !mParent.isFinishing() && !mParent.isDestroyed())
					mParent.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 0);
			});
			return null;
		}

		int layout = channels == 1 ? AudioFormat.CHANNEL_IN_MONO : AudioFormat.CHANNEL_IN_STEREO;
		int format = encoding == 1 ? AudioFormat.ENCODING_PCM_16BIT : AudioFormat.ENCODING_PCM_8BIT;
		int minimum = AudioRecord.getMinBufferSize(rate, layout, format);
		if (minimum <= 0) return null;
		for (int source : new int[]{AudioSource.MIC, AudioSource.VOICE_RECOGNITION, AudioSource.DEFAULT}) {
			try {
				AudioRecord input = new AudioRecord(source, rate, layout, format, Math.max(bufsize * 8, minimum));
				if (input.getState() != AudioRecord.STATE_INITIALIZED) {
					input.release();
					continue;
				}
				recording = new RecordingThread(input, bufsize);
				recording.start();
				return recording.buffer;
			} catch (IllegalArgumentException unavailable) {
				Log.w("SDL", "Unsupported audio source " + source, unavailable);
			} catch (SecurityException denied) {
				return null;
			}
		}
		return null;
	}

	private void stopRecording()
	{
		if (recording == null) return;
		recording.cancel();
		recording = null;
	}

	// Only the capture thread operates the recorder. Focus changes never wait for a read.
	private final class RecordingThread extends Thread
	{
		private final AudioRecord input;
		private final byte[] buffer;
		private volatile boolean cancelled;

		RecordingThread(AudioRecord input, int size) {
			super("SDL capture");
			this.input = input;
			buffer = new byte[size];
		}

		// SDL releases its JNI buffer reference when stopRecording returns.
		synchronized void cancel() { cancelled = true; }

		private synchronized void deliver() {
			if (!cancelled && playing) nativeAudioRecordCallback();
		}

		@Override public void run() {
			int offset = 0;
			try {
				while (!cancelled) {
					boolean active = input.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING;
					if (!playing) {
						if (active) input.stop();
						offset = 0;
						SystemClock.sleep(20);
						continue;
					}
					if (!active) input.startRecording();
					int count = input.read(buffer, offset, buffer.length - offset, AudioRecord.READ_NON_BLOCKING);
					if (count < 0) break;
					if (count == 0) {
						SystemClock.sleep(5);
						continue;
					}
					offset += count;
					if (offset == buffer.length) {
						deliver();
						offset = 0;
					}
				}
			} catch (IllegalStateException | SecurityException unavailable) {
				Log.w("SDL", "Microphone no longer available", unavailable);
			} finally {
				input.release();
			}
		}
	}

	private native void nativeAudioRecordCallback();
}
