package com.example.campuspay;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tracks which transaction/event IDs already triggered a system
 * notification, so Firestore listeners don't re-notify on every
 * resume. Backed by SharedPreferences (per-user keys).
 *
 * Seen ids are stored as an ordered newline-separated list so the oldest
 * entries can be dropped one at a time. The old HashSet implementation
 * wiped the whole set once it passed ~200 ids, which re-notified every
 * item that was still in the listener window.
 */
public final class NotificationTracker {

    private static final int MAX_SEEN = 300;
    private static final String SEPARATOR = "\n";

    private NotificationTracker() {
        // no instances
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(
                "campuspay_notifications", Context.MODE_PRIVATE);
    }

    private static String key(String userId, String name) {
        return userId + "_" + name;
    }

    public static boolean isFirstRun(Context context, String userId) {
        return !prefs(context).contains(key(userId, "initialized"));
    }

    public static void markInitialized(Context context, String userId) {
        prefs(context).edit().putBoolean(key(userId, "initialized"), true).apply();
    }

    /** Returns true if this id was NOT seen before (and marks it seen). */
    public static boolean markSeenTx(Context context, String userId, String txId) {
        return markSeen(context, key(userId, "seen_tx"), txId);
    }

    /** Returns true if this id was NOT seen before (and marks it seen). */
    public static boolean markSeenEvent(Context context, String userId, String eventId) {
        return markSeen(context, key(userId, "seen_events"), eventId);
    }

    /** Returns true if this id was NOT seen before (and marks it seen). */
    public static boolean markSeenItem(Context context, String userId, String itemId) {
        return markSeen(context, key(userId, "seen_items"), itemId);
    }

    /**
     * Budget alerts are keyed by month + threshold (e.g. "2026-11:overall:80")
     * so each crossing notifies once per month.
     */
    public static boolean markAlertSeen(Context context, String userId, String alertKey) {
        return markSeen(context, key(userId, "seen_alerts"), alertKey);
    }

    public static boolean alreadyReminded(
            Context context, String userId, String eventId) {
        return prefs(context).getStringSet(key(userId, "reminded"), new HashSet<>())
                .contains(eventId);
    }

    public static void markReminded(Context context, String userId, String eventId) {
        SharedPreferences p = prefs(context);
        Set<String> copy = new HashSet<>(
                p.getStringSet(key(userId, "reminded"), new HashSet<>()));
        copy.add(eventId);
        p.edit().putStringSet(key(userId, "reminded"), copy).apply();
    }

    private static boolean markSeen(Context context, String setKey, String id) {
        SharedPreferences p = prefs(context);

        List<String> seen = readSeen(p, setKey);

        boolean isNew = !seen.contains(id);

        if (isNew) {
            seen.add(id);
            while (seen.size() > MAX_SEEN) {
                seen.remove(0);
            }
            StringBuilder joined = new StringBuilder();
            for (String entry : seen) {
                if (joined.length() > 0) {
                    joined.append(SEPARATOR);
                }
                joined.append(entry);
            }
            p.edit().putString(setKey, joined.toString()).apply();
        }

        return isNew;
    }

    /**
     * Reads the ordered id list, tolerating values written by older builds
     * of the app, which stored a Set<String> under the same key. Reading
     * such a value as a String throws ClassCastException, so on an upgrade
     * the entry is converted once and rewritten in the current format.
     */
    private static List<String> readSeen(SharedPreferences p, String setKey) {
        List<String> seen = new ArrayList<>();
        String stored = null;
        try {
            stored = p.getString(setKey, null);
        } catch (ClassCastException legacySet) {
            try {
                Set<String> old = p.getStringSet(setKey, null);
                if (old != null) {
                    seen.addAll(old);
                }
            } catch (ClassCastException ignored) {
                // Unknown value type: drop it and start with an empty list.
            }
            p.edit().remove(setKey).apply();
        }

        if (stored != null && !stored.isEmpty()) {
            for (String entry : stored.split(SEPARATOR)) {
                if (!entry.isEmpty()) {
                    seen.add(entry);
                }
            }
        }
        return seen;
    }
}
