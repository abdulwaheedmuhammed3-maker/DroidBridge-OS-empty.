// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Android microphone endpoint for iDroid's guest CoreAudio input device.
 *
 * The guest opens its microphone device only while an iOS client is recording or in a call.
 * iDroid creates an app-private Unix socket for that device; this client connects, verifies
 * the peer UID, asks for Android's RECORD_AUDIO permission on demand, and sends 48 kHz mono
 * PCM16 samples.
 */
final class MicrophoneLink {
    static final int REQUEST = 72;

    private static final String TAG = "iDroidMicrophone";
    private static final int MAGIC = 0x494D4449; // 'IDMI'
    private static final int SAMPLE_RATE = 48000;
    private static final int CHANNELS = 1;
    private static final int BITS = 16;
    private static final int FRAME_BYTES = CHANNELS * (BITS / 8);
    private static final int CHUNK_FRAMES = SAMPLE_RATE / 100; // 10 ms
    private static final int CHUNK_BYTES = CHUNK_FRAMES * FRAME_BYTES;

    private final Activity activity;
    private final Object permissionLock = new Object();
    private volatile boolean running;
    private volatile boolean permissionDenied;
    private boolean permissionResolved;
    private boolean permissionGranted;
    private Thread thread;
    private volatile LocalSocket activeSocket;

    MicrophoneLink(Activity activity) {
        this.activity = activity;
    }

    static File socketPath(Context context) {
        return new File(Kernel.home(context), "microphone.sock");
    }

    synchronized void start() {
        if (running) return;
        running = true;
        permissionDenied = false;
        thread = new Thread(this::run, "microphone-link");
        thread.start();
    }

    void stop() {
        Thread t;
        synchronized (this) {
            running = false;
            t = thread;
        }
        synchronized (permissionLock) {
            permissionLock.notifyAll();
        }
        LocalSocket s = activeSocket;
        if (s != null) {
            try { s.close(); } catch (IOException ignored) { }
        }
        if (t != null) t.interrupt();
    }

    void permissionResult(boolean granted) {
        synchronized (permissionLock) {
            permissionResolved = true;
            permissionGranted = granted;
            if (!granted) permissionDenied = true;
            permissionLock.notifyAll();
        }
    }

    private boolean hasPermission() {
        return activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean requestPermission() {
        synchronized (permissionLock) {
            permissionResolved = false;
            permissionGranted = false;
        }
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) {
                permissionResult(false);
                return;
            }
            activity.requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST);
        });
        synchronized (permissionLock) {
            long deadline = android.os.SystemClock.uptimeMillis() + 60000;
            while (running && !permissionResolved && android.os.SystemClock.uptimeMillis() < deadline) {
                try {
                    permissionLock.wait(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return running && permissionResolved && permissionGranted;
        }
    }

    private void run() {
        while (running && !permissionDenied) {
            try (LocalSocket socket = new LocalSocket()) {
                socket.connect(new LocalSocketAddress(
                        socketPath(activity).getPath(), LocalSocketAddress.Namespace.FILESYSTEM));
                if (socket.getPeerCredentials().getUid() != android.os.Process.myUid())
                    throw new IOException("Microphone socket has an unexpected peer UID");
                activeSocket = socket;

                // The private socket exists only while the guest input device is active.
                // Do not request Android's microphone permission for ordinary iDroid use.
                if (!hasPermission() && !requestPermission()) {
                    if (permissionDenied) {
                        Log.w(TAG, "Microphone permission denied; guest input stays silent");
                        break;
                    }
                    continue;
                }

                int minBuffer = AudioRecord.getMinBufferSize(
                        SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
                if (minBuffer <= 0) throw new IOException("AudioRecord format unavailable: " + minBuffer);
                int bufferBytes = Math.max(minBuffer, CHUNK_BYTES * 4);
                AudioRecord recorder = new AudioRecord.Builder()
                        .setAudioSource(MediaRecorder.AudioSource.MIC)
                        .setAudioFormat(new AudioFormat.Builder()
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .build())
                        .setBufferSizeInBytes(bufferBytes)
                        .build();

                try {
                    if (recorder.getState() != AudioRecord.STATE_INITIALIZED)
                        throw new IOException("AudioRecord failed to initialize");
                    DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                    ByteBuffer header = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
                    header.putInt(MAGIC).putInt(SAMPLE_RATE).putInt(CHANNELS).putInt(BITS);
                    out.write(header.array());
                    out.flush();

                    recorder.startRecording();
                    byte[] pcm = new byte[CHUNK_BYTES];
                    while (running && !socket.isClosed()
                            && recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                        int n = recorder.read(pcm, 0, pcm.length, AudioRecord.READ_BLOCKING);
                        if (n > 0) {
                            out.write(pcm, 0, n);
                            out.flush();
                        } else if (n != AudioRecord.ERROR_INVALID_OPERATION
                                && n != AudioRecord.ERROR_BAD_VALUE) {
                            throw new IOException("AudioRecord.read returned " + n);
                        } else {
                            throw new IOException("AudioRecord read failed: " + n);
                        }
                    }
                } finally {
                    try {
                        if (recorder.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING)
                            recorder.stop();
                    } catch (IllegalStateException ignored) { }
                    recorder.release();
                }
            } catch (IOException | RuntimeException e) {
                // A missing socket means no iOS app is using the microphone yet; retry quietly.
                // Only report failures after a capture client was actually connected.
                if (running && !permissionDenied && activeSocket != null)
                    Log.w(TAG, "Microphone capture disconnected", e);
            } finally {
                activeSocket = null;
            }

            if (running && !permissionDenied) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
        synchronized (this) {
            running = false;
            thread = null;
        }
    }
}
