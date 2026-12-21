package com.example.campuspay;

import android.util.Log;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Single Firestore access point for the spending tracker: one load path
 * shared by the list, analytics, dashboard and monitor, plus the writes
 * that let the wallet create expenses on the user's behalf.
 */
public final class ExpenseRepository {

    private static final String TAG = "ExpenseRepository";
    private static final String AUTO_ID_PREFIX = "auto_";

    public interface Listener {
        void onLoaded(List<Expense> expenses, ExpenseBudget budget);

        default void onError(Exception error) {
            // Screens that only need best-effort data can ignore this.
        }
    }

    private ExpenseRepository() {
        // no instances
    }

    /**
     * Budget + every expense for one user, newest first. There is no
     * client-side row cap: a fixed limit without an order could silently
     * drop arbitrary months once a student logs enough expenses.
     */
    public static void load(String userId, Listener listener) {
        if (userId == null || userId.isEmpty() || listener == null) {
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("budgets").document(userId).get()
                .addOnSuccessListener(doc ->
                        loadExpenses(db, userId, ExpenseBudget.fromDocument(doc),
                                listener))
                // A refused budget read must not hide the expense list.
                .addOnFailureListener(e ->
                        loadExpenses(db, userId, ExpenseBudget.none(), listener));
    }

    private static void loadExpenses(FirebaseFirestore db, String userId,
                                     ExpenseBudget budget, Listener listener) {
        db.collection("expenses")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Expense> expenses = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        expenses.add(Expense.fromDocument(doc));
                    }
                    Collections.sort(expenses, (a, b) ->
                            Long.compare(b.getSpentOnMillis(),
                                    a.getSpentOnMillis()));
                    listener.onLoaded(expenses, budget);
                })
                .addOnFailureListener(listener::onError);
    }

    /**
     * Records money that left the wallet (marketplace redemption or
     * outgoing transfer) as an expense.
     *
     * Idempotent by construction: the document id is derived from the
     * ledger entry that produced the spend, so capturing the same ledger
     * entry twice can never create two rows. The write is deliberately
     * separate from the wallet transaction — if the rules reject it, the
     * transfer/redemption the user asked for still succeeds.
     *
     * @param context used to re-run budget monitoring once the row lands;
     *                may be null.
     */
    public static void recordAutoExpense(android.content.Context context,
                                         String userId, String ledgerId,
                                         String source, String title,
                                         long amount, String category,
                                         long spentOnMillis) {
        if (userId == null || userId.isEmpty()
                || ledgerId == null || ledgerId.isEmpty()
                || amount <= 0) {
            return;
        }

        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("title", trimTitle(title, source));
        data.put("amount", amount);
        data.put("category", ExpenseCategory.sanitize(category));
        data.put("note", "");
        data.put("spentOn", new Timestamp(new Date(spentOnMillis)));
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("source", source);
        data.put("sourceId", ledgerId);

        DocumentReference ref = FirebaseFirestore.getInstance()
                .collection("expenses")
                .document(AUTO_ID_PREFIX + ledgerId);

        ref.set(data)
                .addOnSuccessListener(unused -> {
                    Log.i(TAG, "Captured " + source + " spend " + ledgerId);
                    if (context != null) {
                        SpendingMonitor.checkForUser(context, userId);
                    }
                })
                .addOnFailureListener(e -> Log.w(TAG,
                        "Could not capture " + source + " spend: "
                                + e.getMessage()));
    }

    private static String trimTitle(String title, String source) {
        String fallback = Expense.SOURCE_MARKETPLACE.equals(source)
                ? "Marketplace reward"
                : Expense.SOURCE_TRANSFER.equals(source)
                ? "Wallet transfer"
                : "Expense";
        String value = title != null ? title.trim() : "";
        if (value.isEmpty()) {
            value = fallback;
        }
        return value.length() > Expense.MAX_TITLE_LENGTH
                ? value.substring(0, Expense.MAX_TITLE_LENGTH) : value;
    }
}
