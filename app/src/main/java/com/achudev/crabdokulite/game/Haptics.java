package com.achudev.crabdokulite.game;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Short vibration cues, matching the patterns used by the web version. */
public final class Haptics {

    private final Vibrator vibrator;

    public Haptics(Context context) {
        Vibrator v;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            v = vm != null ? vm.getDefaultVibrator() : null;
        } else {
            v = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        }
        vibrator = (v != null && v.hasVibrator()) ? v : null;
    }

    public void mark() { oneShot(8); }

    public void place() { oneShot(14); }

    public void success() { waveform(15, 50, 15, 50, 25); }

    public void mistake() { waveform(15, 40, 45); }

    private void oneShot(long ms) {
        if (vibrator == null) return;
        try {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (RuntimeException ignored) {
            // vibration is best-effort
        }
    }

    /** Pattern in web form: on, off, on, ... (Android expects a leading delay). */
    private void waveform(long... onOff) {
        if (vibrator == null) return;
        long[] timings = new long[onOff.length + 1];
        System.arraycopy(onOff, 0, timings, 1, onOff.length);
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(timings, -1));
        } catch (RuntimeException ignored) {
            // vibration is best-effort
        }
    }
}
