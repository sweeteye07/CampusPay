package com.example.campuspay;

import com.google.firebase.firestore.DocumentSnapshot;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Monthly spending budget: one overall cap plus optional per-category caps.
 * A value of 0 means "not set", which keeps every check optional.
 */
public final class ExpenseBudget {

    /** Largest monthly or category cap accepted by the app and the rules. */
    public static final long MAX_BUDGET = 1_000_000L;

    private final long monthlyBudget;
    private final Map<String, Long> categoryBudgets;

    public ExpenseBudget(long monthlyBudget) {
        this(monthlyBudget, Collections.<String, Long>emptyMap());
    }

    public ExpenseBudget(long monthlyBudget, Map<String, Long> categoryBudgets) {
        this.monthlyBudget = Math.max(0L, monthlyBudget);
        Map<String, Long> copy = new HashMap<>();
        if (categoryBudgets != null) {
            for (Map.Entry<String, Long> entry : categoryBudgets.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null
                        && entry.getValue() > 0) {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
        }
        this.categoryBudgets = Collections.unmodifiableMap(copy);
    }

    public static ExpenseBudget none() {
        return new ExpenseBudget(0L);
    }

    public static ExpenseBudget fromDocument(DocumentSnapshot document) {
        if (document == null || !document.exists()) {
            return none();
        }
        Long monthly = document.getLong("monthlyBudget");
        Map<String, Long> categories = new HashMap<>();
        Object raw = document.get("categoryBudgets");
        if (raw instanceof Map) {
            for (Object key : ((Map<?, ?>) raw).keySet()) {
                Object value = ((Map<?, ?>) raw).get(key);
                if (key instanceof String && value instanceof Number) {
                    categories.put((String) key,
                            ((Number) value).longValue());
                }
            }
        }
        return new ExpenseBudget(monthly != null ? monthly : 0L, categories);
    }

    public long getMonthlyBudget() {
        return monthlyBudget;
    }

    public boolean hasMonthlyBudget() {
        return monthlyBudget > 0;
    }

    public Map<String, Long> getCategoryBudgets() {
        return categoryBudgets;
    }

    public boolean hasAnyBudget() {
        return monthlyBudget > 0 || !categoryBudgets.isEmpty();
    }

    /** 0 when no cap is set for this category. */
    public long budgetFor(String category) {
        Long value = categoryBudgets.get(ExpenseCategory.sanitize(category));
        return value != null ? value : 0L;
    }

    /**
     * Plain-language warnings for budgets that will work but may mislead:
     * a category limit above the overall month cap, or category limits
     * that together add up past the month cap. Empty when all is well,
     * or when there is no overall cap to compare against. These never
     * block saving; the editor shows them so the user can decide.
     */
    public static List<String> consistencyWarnings(
            long monthlyBudget, Map<String, Long> categoryBudgets) {
        List<String> warnings = new ArrayList<>();
        if (monthlyBudget <= 0 || categoryBudgets == null
                || categoryBudgets.isEmpty()) {
            return warnings;
        }

        long sum = 0L;
        for (String key : ExpenseCategory.keys()) {
            Long raw = categoryBudgets.get(key);
            if (raw == null || raw <= 0) {
                continue;
            }
            sum += raw;
            if (raw > monthlyBudget) {
                warnings.add(ExpenseCategory.labelOf(key) + " limit ("
                        + CreditText.amount(raw)
                        + ") is above the monthly budget of "
                        + CreditText.amount(monthlyBudget) + ".");
            }
        }
        if (sum > monthlyBudget) {
            warnings.add("The category limits add up to "
                    + CreditText.amount(sum) + ", "
                    + money(sum - monthlyBudget)
                    + " more than the monthly budget of "
                    + CreditText.amount(monthlyBudget) + ".");
        }
        return warnings;
    }

    private static String money(long value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }
}
