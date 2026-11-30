package org.childhood.arcade;

import android.content.Context;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

final class HdmiAudio {
    private HdmiAudio() {}

    static boolean outputAvailable(Context context) {
        try {
            return Build.VERSION.SDK_INT >= 23 && Api23.findOutput(context) != null;
        } catch (RuntimeException error) {
            Log.w("ArcadeAudio", "Unable to detect HDMI output", error);
            return false;
        }
    }

    static void preferOutput(Context context, AudioTrack track, boolean enabled) {
        if (Build.VERSION.SDK_INT >= 23) Api23.preferOutput(context, track, enabled);
    }

    static Runnable watch(Context context, Runnable onChanged) {
        try {
            return Build.VERSION.SDK_INT >= 23 ? Api23.watch(context, onChanged) : null;
        } catch (RuntimeException error) {
            Log.w("ArcadeAudio", "Unable to watch audio outputs", error);
            return null;
        }
    }

    private static final class Api23 {
        private static AudioManager manager(Context context) {
            return (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        }

        static AudioDeviceInfo findOutput(Context context) {
            for (AudioDeviceInfo device : manager(context).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                int type = device.getType();
                if (type == AudioDeviceInfo.TYPE_HDMI || type == AudioDeviceInfo.TYPE_HDMI_ARC
                        || type == AudioDeviceInfo.TYPE_HDMI_EARC) return device;
            }
            return null;
        }

        static void preferOutput(Context context, AudioTrack track, boolean enabled) {
            AudioDeviceInfo preferred = enabled ? findOutput(context) : null;
            if (!track.setPreferredDevice(preferred) && preferred != null) track.setPreferredDevice(null);
        }

        static Runnable watch(Context context, final Runnable onChanged) {
            final AudioManager audio = manager(context);
            final AudioDeviceCallback callback = new AudioDeviceCallback() {
                @Override public void onAudioDevicesAdded(AudioDeviceInfo[] devices) { onChanged.run(); }
                @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] devices) { onChanged.run(); }
            };
            audio.registerAudioDeviceCallback(callback, new Handler(Looper.getMainLooper()));
            return new Runnable() {
                @Override public void run() { audio.unregisterAudioDeviceCallback(callback); }
            };
        }
    }
}
