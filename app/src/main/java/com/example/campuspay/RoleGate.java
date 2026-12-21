package com.example.campuspay;

import com.google.firebase.firestore.FirebaseFirestore;

/**
 * One-shot role fetch for entry-point gating.
 *
 * A missing profile or a failed read is not a role: screens that gate on
 * the result should use the two-callback overload and stop when the lookup
 * fails, instead of silently treating the user as a student.
 */
public final class RoleGate {

    public interface RoleCallback {
        void onRole(String role);
    }

    public interface RoleErrorCallback {
        void onError(Exception e);
    }

    private RoleGate() {
        // no instances
    }

    public static void fetchRole(
            FirebaseFirestore db,
            String userId,
            RoleCallback callback
    ) {
        fetchRole(db, userId, callback, e -> callback.onRole(null));
    }

    public static void fetchRole(
            FirebaseFirestore db,
            String userId,
            RoleCallback callback,
            RoleErrorCallback onError
    ) {
        db.collection("users")
                .document(userId)
                .get()
                .addOnSuccessListener(
                        doc -> callback.onRole(doc.getString("role")))
                .addOnFailureListener(onError::onError);
    }
}
