package com.example.campuspay;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;

/** One logged expense, owned by a single user. */
public class Expense {

    /** Typed in by the user. */
    public static final String SOURCE_MANUAL = "manual";

    // Kept in step with the limits enforced by firestore.rules.
    public static final long MAX_AMOUNT = 1_000_000L;
    public static final int MAX_TITLE_LENGTH = 80;
    public static final int MAX_NOTE_LENGTH = 200;
    /** Captured from a marketplace redemption. */
    public static final String SOURCE_MARKETPLACE = "marketplace";
    /** Captured from an outgoing wallet transfer. */
    public static final String SOURCE_TRANSFER = "transfer";

    private final String id;
    private final String userId;
    private final String title;
    private final long amount;
    private final String category;
    private final String note;
    private final Timestamp spentOn;
    private final Timestamp createdAt;
    private final String source;
    private final String sourceId;
    /** True when the user chose not to count this row in spending totals. */
    private final boolean excluded;

    public Expense(
            String id,
            String userId,
            String title,
            long amount,
            String category,
            String note,
            Timestamp spentOn,
            Timestamp createdAt
    ) {
        this(id, userId, title, amount, category, note, spentOn, createdAt,
                SOURCE_MANUAL, null, false);
    }

    public Expense(
            String id,
            String userId,
            String title,
            long amount,
            String category,
            String note,
            Timestamp spentOn,
            Timestamp createdAt,
            String source,
            String sourceId
    ) {
        this(id, userId, title, amount, category, note, spentOn, createdAt,
                source, sourceId, false);
    }

    public Expense(
            String id,
            String userId,
            String title,
            long amount,
            String category,
            String note,
            Timestamp spentOn,
            Timestamp createdAt,
            String source,
            String sourceId,
            boolean excluded
    ) {
        this.id = id;
        this.userId = userId;
        this.title = title;
        this.amount = amount;
        this.category = ExpenseCategory.sanitize(category);
        this.note = note;
        this.spentOn = spentOn;
        this.createdAt = createdAt;
        this.source = source != null ? source : SOURCE_MANUAL;
        this.sourceId = sourceId;
        this.excluded = excluded;
    }

    public static Expense fromDocument(DocumentSnapshot document) {
        Long amount = document.getLong("amount");
        Boolean excluded = document.getBoolean("excluded");
        return new Expense(
                document.getId(),
                document.getString("userId"),
                document.getString("title"),
                amount != null ? amount : 0L,
                document.getString("category"),
                document.getString("note"),
                document.getTimestamp("spentOn"),
                document.getTimestamp("createdAt"),
                document.getString("source"),
                document.getString("sourceId"),
                Boolean.TRUE.equals(excluded)
        );
    }

    /** Human label for auto-captured entries; empty for manual ones. */
    public static String sourceLabelOf(String source) {
        if (SOURCE_MARKETPLACE.equals(source)) {
            return "Marketplace reward";
        }
        if (SOURCE_TRANSFER.equals(source)) {
            return "Wallet transfer";
        }
        return "";
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getTitle() {
        return title != null ? title : "";
    }

    public long getAmount() {
        return amount;
    }

    public String getCategory() {
        return category;
    }

    public String getNote() {
        return note != null ? note : "";
    }

    public Timestamp getSpentOn() {
        return spentOn;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public String getSource() {
        return source;
    }

    public String getSourceId() {
        return sourceId != null ? sourceId : "";
    }

    /** True when the wallet wrote this row, not the user. */
    public boolean isAutoCaptured() {
        return !SOURCE_MANUAL.equals(source);
    }

    /**
     * True when the user unticked "Count in spending totals" on an
     * auto-captured row. Excluded rows stay visible but are ignored by
     * totals, budgets, alerts and charts.
     */
    public boolean isExcluded() {
        return excluded;
    }

    public long getSpentOnMillis() {
        return spentOn != null ? spentOn.toDate().getTime() : 0L;
    }

    /** Lightweight view for the analytics engine (no Firebase types). */
    public ExpenseAnalytics.Entry toEntry() {
        return new ExpenseAnalytics.Entry(
                getTitle(), amount, category, getSpentOnMillis(), excluded);
    }
}
