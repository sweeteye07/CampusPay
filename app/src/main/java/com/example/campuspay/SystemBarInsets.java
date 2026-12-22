package com.example.campuspay;

import android.app.Activity;
import android.app.Application;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.ComponentActivity;
import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Keeps every screen clear of the status bar, navigation bar and keyboard.
 *
 * Android 15+ always draws apps edge to edge, so headers ended up under
 * the status bar. Each screen opts in to edge-to-edge on every Android
 * version (dark bar icons, since the UI is light-only), and its root view
 * gets the bar and keyboard sizes added to its own padding. Screens whose
 * root sets fitsSystemWindows (login, register) keep handling it themselves.
 */
final class SystemBarInsets implements Application.ActivityLifecycleCallbacks {

    /** Old Android versions cannot draw dark bar icons, so they get a scrim. */
    private static final int LEGACY_BAR_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B);

    @Override
    public void onActivityCreated(@NonNull Activity activity,
            @Nullable Bundle savedInstanceState) {
        if (activity instanceof ComponentActivity) {
            EdgeToEdge.enable((ComponentActivity) activity,
                    SystemBarStyle.light(Color.TRANSPARENT, LEGACY_BAR_SCRIM),
                    SystemBarStyle.light(Color.TRANSPARENT, LEGACY_BAR_SCRIM));
        }
    }

    @Override
    public void onActivityStarted(@NonNull Activity activity) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) {
            return;
        }
        View root = content.getChildAt(0);
        if (root.getFitsSystemWindows()
                || root.getTag(R.id.tag_system_bar_insets) != null) {
            return;
        }
        root.setTag(R.id.tag_system_bar_insets, Boolean.TRUE);

        final int left = root.getPaddingLeft();
        final int top = root.getPaddingTop();
        final int right = root.getPaddingRight();
        final int bottom = root.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            view.setPadding(
                    left + bars.left,
                    top + bars.top,
                    right + bars.right,
                    bottom + Math.max(bars.bottom, ime.bottom));
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(root);
    }

    @Override
    public void onActivityResumed(@NonNull Activity activity) {
    }

    @Override
    public void onActivityPaused(@NonNull Activity activity) {
    }

    @Override
    public void onActivityStopped(@NonNull Activity activity) {
    }

    @Override
    public void onActivitySaveInstanceState(@NonNull Activity activity,
            @NonNull Bundle outState) {
    }

    @Override
    public void onActivityDestroyed(@NonNull Activity activity) {
    }
}
