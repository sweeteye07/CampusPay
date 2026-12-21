package com.example.campuspay;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * Budget monitoring. After every expense or budget change the current
 * month is re-checked and a system notification is posted when the user
 * crosses 80% / 100% of the overall budget or blows a category cap.
 * Alerts are de-duplicated per month + threshold so editing an expense
 * twice does not spam the notification shade.
 */
public final class SpendingMonitor {

    private SpendingMonitor() {
        // no instances
    }

    /** Loads the user's data and evaluates the current month. */
    public static void checkForUser(Context context, String userId) {
        if (context == null || userId == null || userId.isEmpty()) {
            return;
        }
        Context app = context.getApplicationContext();

        ExpenseRepository.load(userId,
                new ExpenseRepository.Listener() {
                    @Override
                    public void onLoaded(List<Expense> expenses,
                                         ExpenseBudget budget) {
                        List<ExpenseAnalytics.Entry> entries =
                                new ArrayList<>();
                        for (Expense expense : expenses) {
                            entries.add(expense.toEntry());
                        }
                        java.util.Calendar now =
                                java.util.Calendar.getInstance();
                        ExpenseAnalytics analytics =
                                new ExpenseAnalytics(
                                        entries,
                                        budget,
                                        now.get(java.util.Calendar.YEAR),
                                        now.get(java.util.Calendar.MONTH),
                                        now.getTimeInMillis());
                        evaluate(app, userId, budget, analytics);
                    }
                });
    }

    /** Pure evaluation step, also reachable from tests. */
    public static void evaluate(Context context, String userId,
                                ExpenseBudget budget,
                                ExpenseAnalytics analytics) {
        if (!budget.hasAnyBudget()) {
            return;
        }
        String stamp = analytics.getMonthKey();

        if (budget.hasMonthlyBudget()) {
            int percent = analytics.getPercentUsed();
            if (analytics.isOverBudget()) {
                long over = -analytics.getRemaining();
                alert(context, userId, stamp + ":overall:100",
                        "Monthly budget exceeded",
                        "You have spent " + CreditText.amount(
                                analytics.getTotal()) + " of "
                                + CreditText.amount(
                                budget.getMonthlyBudget())
                                + " this month, " + CreditText.amount(over)
                                + " over.");
            } else if (analytics.hasReachedBudget()) {
                alert(context, userId, stamp + ":overall:100",
                        "Monthly budget used up",
                        "You have spent all " + CreditText.amount(
                                budget.getMonthlyBudget())
                                + " budgeted for this month.");
            } else if (percent >= 80) {
                alert(context, userId, stamp + ":overall:80",
                        percent + "% of your budget used",
                        CreditText.amount(analytics.getRemaining())
                                + " left for the rest of the month — about "
                                + CreditText.amount(
                                analytics.getSafeDailyAllowance())
                                + " a day.");
            }
        }

        for (ExpenseAnalytics.CategoryTotal category : analytics.getCategories()) {
            long cap = budget.budgetFor(category.category);
            if (cap > 0 && category.amount > cap) {
                alert(context, userId,
                        stamp + ":category:" + category.category,
                        ExpenseCategory.labelOf(category.category)
                                + " budget exceeded",
                        CreditText.amount(category.amount)
                                + " spent against a cap of "
                                + CreditText.amount(cap) + ".");
            }
        }
    }

    private static void alert(Context context, String userId, String key,
                              String title, String message) {
        if (NotificationTracker.markAlertSeen(context, userId, key)) {
            NotificationHelper.notifyBudgetAlert(context, title, message);
        }
    }
}
