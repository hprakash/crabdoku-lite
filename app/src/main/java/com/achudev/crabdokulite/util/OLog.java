package com.achudev.crabdokulite.util;

import android.util.Log;

public final class OLog {

    // PUBLISH-CHECK. Must be false
    public static boolean DO_LOG = true;

    private static boolean V2E = false;

    private static String TAG = "PZG";

    /*public static void v(String message) {

        if (V2E == true) {
            OLog.e(TAG, message);
            return;
        }

        OLog.v(TAG, message);
    }

    public static void d(String message) {

        OLog.d(TAG, message);
    }

    /*public static void i(String message) {

        OLog.i(TAG, message);
    }

    /*public static void w(String message) {

        OLog.w(TAG, message);
    }

    public static void e(String message) {

        OLog.e(TAG, message);
    }*/

    public static void v(String tag, String message) {

        if (V2E) {
            OLog.e(TAG, message);
            return;
        }

        if (DO_LOG) {
            Log.v(TAG + "@" + tag, message);
        }
    }

    public static void d(String tag, String message) {

        if (DO_LOG) {
            Log.d(TAG + "@" + tag, message);
        }
    }

    public static void i(String tag, String message) {

        if (DO_LOG) {
            Log.i(TAG + "@" + tag, message);
        }
    }

    public static void w(String tag, String message) {

        if (DO_LOG) {
            Log.w(TAG + "@" + tag, message);
        }
    }

    public static void e(String tag, String message) {

        if (DO_LOG) {
            Log.e(TAG + "@" + tag, message);
        }
    }

    public static void printStkTrace(Exception e) {

        if (DO_LOG ) {
            e.printStackTrace();
        }
    }
}
