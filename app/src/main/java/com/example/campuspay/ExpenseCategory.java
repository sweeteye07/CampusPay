package com.example.campuspay;

/**
 * Fixed spending categories. The key is what gets stored in Firestore and
 * what the rule validates; labels and colours are presentation only.
 */
public final class ExpenseCategory {

    public static final String FOOD = "food";
    public static final String TRANSPORT = "transport";
    public static final String BOOKS = "books";
    public static final String SHOPPING = "shopping";
    public static final String EVENTS = "events";
    public static final String HEALTH = "health";
    public static final String SUBSCRIPTIONS = "subscriptions";
    public static final String OTHER = "other";

    private static final String[] KEYS = {
            FOOD, TRANSPORT, BOOKS, SHOPPING, EVENTS, HEALTH,
            SUBSCRIPTIONS, OTHER
    };

    private static final String[] LABELS = {
            "Food & drinks", "Transport", "Books & stationery", "Shopping",
            "Events & tickets", "Health", "Subscriptions", "Other"
    };

    // Opaque ARGB values matching the app palette; no Android type needed.
    private static final int[] COLORS = {
            0xFFF59E0B, 0xFF14B8A6, 0xFF4F46E5, 0xFFDB2777,
            0xFF7C3AED, 0xFF16A34A, 0xFF0EA5E9, 0xFF6B7280
    };

    private ExpenseCategory() {
        // no instances
    }

    public static String[] keys() {
        return KEYS.clone();
    }

    public static String[] labels() {
        return LABELS.clone();
    }

    public static boolean isValid(String key) {
        if (key == null) {
            return false;
        }
        for (String candidate : KEYS) {
            if (candidate.equals(key)) {
                return true;
            }
        }
        return false;
    }

    /** Unknown or legacy keys fall back to "other" so the UI never blanks. */
    public static String sanitize(String key) {
        return isValid(key) ? key : OTHER;
    }

    public static String labelOf(String key) {
        String safe = sanitize(key);
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(safe)) {
                return LABELS[i];
            }
        }
        return LABELS[LABELS.length - 1];
    }

    public static int colorOf(String key) {
        String safe = sanitize(key);
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i].equals(safe)) {
                return COLORS[i];
            }
        }
        return COLORS[COLORS.length - 1];
    }

    /** Single letter used in list avatars. */
    public static String initialOf(String key) {
        String label = labelOf(key);
        return label.substring(0, 1).toUpperCase();
    }
}
