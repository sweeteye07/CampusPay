package com.example.campuspay;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Application entry point. In debug builds that carry the local-test
 * meta-data flag, sign-in and database calls go to the Firebase Emulator
 * Suite running on this PC instead of any live Firebase project. Release
 * builds have no such flag and keep talking to the configured project.
 */
public class CampusPayApp extends Application {

    public static final String META_USE_LOCAL_EMULATORS =
            "com.example.campuspay.USE_LOCAL_EMULATORS";

    /** Android emulator alias for the host PC's 127.0.0.1. */
    public static final String EMULATOR_HOST = "10.0.2.2";
    public static final int EMULATOR_AUTH_PORT = 9099;
    public static final int EMULATOR_FIRESTORE_PORT = 8080;

    private static final String TAG = "CampusPayApp";
    private static final String LOCAL_TEST_PREFS = "campuspay_local_test";
    private static final String KEY_SESSION_RESET = "emulator_session_reset";

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new SystemBarInsets());
        if (!usesLocalEmulators(this)) {
            return;
        }

        // Must happen before the first Auth or Firestore call.
        FirebaseAuth.getInstance().useEmulator(
                EMULATOR_HOST, EMULATOR_AUTH_PORT);
        FirebaseFirestore.getInstance().useEmulator(
                EMULATOR_HOST, EMULATOR_FIRESTORE_PORT);
        Log.i(TAG, "Using local Firebase emulators at " + EMULATOR_HOST
                + " (auth " + EMULATOR_AUTH_PORT + ", firestore "
                + EMULATOR_FIRESTORE_PORT + ")");

        // A debug build may be installed over one that was signed in to a
        // live Firebase project. That cached session is meaningless on
        // the local Auth emulator, so drop it once. Local sign-ins after
        // this first launch are kept as usual.
        SharedPreferences prefs = getSharedPreferences(
                LOCAL_TEST_PREFS, MODE_PRIVATE);
        if (!prefs.getBoolean(KEY_SESSION_RESET, false)) {
            FirebaseAuth.getInstance().signOut();
            prefs.edit().putBoolean(KEY_SESSION_RESET, true).apply();
            Log.i(TAG, "Cleared previous live session for local testing");
        }
    }

    /** True only in builds whose manifest opts in to local emulators. */
    public static boolean usesLocalEmulators(Context context) {
        try {
            ApplicationInfo info = context.getPackageManager()
                    .getApplicationInfo(context.getPackageName(),
                            PackageManager.GET_META_DATA);
            Bundle meta = info.metaData;
            return meta != null
                    && meta.getBoolean(META_USE_LOCAL_EMULATORS, false);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "Could not read app meta-data", e);
            return false;
        }
    }
}
