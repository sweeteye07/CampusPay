package com.example.campuspay;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure spending maths and suggestion engine for one month. No Android or
 * Firestore types so it can be unit tested directly.
 *
 * The engine answers three questions the tracker UI needs:
 *  - where did the money go this month (totals per category)
 *  - how am I doing against the budget (pace, projection, days left)
 *  - what should I change (rule-based, deterministic suggestions)
 */
public final class ExpenseAnalytics {

    private static final String[] MONTH_LABELS = {
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    };

    /** Minimal expense shape the engine needs. */
    public static final class Entry {
        public final String title;
        public final long amount;
        public final String category;
        public final long spentOnMillis;
        /** True when the user chose not to count this row in spending. */
        public final boolean excluded;

        public Entry(String title, long amount, String category,
                     long spentOnMillis) {
            this(title, amount, category, spentOnMillis, false);
        }

        public Entry(String title, long amount, String category,
                     long spentOnMillis, boolean excluded) {
            this.title = title != null ? title : "";
            this.amount = amount;
            this.category = ExpenseCategory.sanitize(category);
            this.spentOnMillis = spentOnMillis;
            this.excluded = excluded;
        }
    }

    public static final class CategoryTotal {
        public final String category;
        public final long amount;
        public final int sharePercent;

        CategoryTotal(String category, long amount, int sharePercent) {
            this.category = category;
            this.amount = amount;
            this.sharePercent = sharePercent;
        }
    }

    public static final class MonthTotal {
        public final String label;
        public final long amount;
        public final boolean currentMonth;

        MonthTotal(String label, long amount, boolean currentMonth) {
            this.label = label;
            this.amount = amount;
            this.currentMonth = currentMonth;
        }
    }

    public static final class Insight {
        public static final int OK = 0;
        public static final int INFO = 1;
        public static final int WARN = 2;
        public static final int DANGER = 3;

        public final int level;
        public final String title;
        public final String detail;

        Insight(int level, String title, String detail) {
            this.level = level;
            this.title = title;
            this.detail = detail;
        }
    }

    private final ExpenseBudget budget;
    private final long nowMillis;
    private final int year;
    private final int month;
    private final boolean currentMonth;
    private final int daysInMonth;
    private final int elapsedDays;

    private final long total;
    private final long previousMonthTotal;
    private final Map<String, Long> byCategory = new LinkedHashMap<>();
    /** Built once: the category list is queried by several getters. */
    private List<CategoryTotal> cachedCategories;

    public ExpenseAnalytics(List<Entry> entries, ExpenseBudget budget,
                            int year, int month, long nowMillis) {
        this.budget = budget != null ? budget : ExpenseBudget.none();
        this.year = year;
        this.month = month;
        this.nowMillis = nowMillis;

        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);
        this.currentMonth = now.get(Calendar.YEAR) == year
                && now.get(Calendar.MONTH) == month;

        Calendar monthCal = Calendar.getInstance();
        monthCal.clear();
        monthCal.set(year, month, 1);
        this.daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH);

        if (currentMonth) {
            this.elapsedDays = Math.min(now.get(Calendar.DAY_OF_MONTH),
                    daysInMonth);
        } else if (nowMillis > endOfMonthMillis()) {
            this.elapsedDays = daysInMonth;
        } else {
            this.elapsedDays = 0;
        }

        int prevYear = year;
        int prevMonth = month - 1;
        if (prevMonth < 0) {
            prevMonth = 11;
            prevYear = year - 1;
        }

        long sum = 0L;
        long previous = 0L;
        if (entries != null) {
            for (Entry entry : entries) {
                // Rows the user marked "not spending" stay in the history
                // but never affect totals, budgets, suggestions or charts.
                if (entry == null || entry.excluded) {
                    continue;
                }
                Calendar cal = Calendar.getInstance();
                cal.setTimeInMillis(entry.spentOnMillis);
                int entryYear = cal.get(Calendar.YEAR);
                int entryMonth = cal.get(Calendar.MONTH);
                if (entryYear == year && entryMonth == month) {
                    sum += entry.amount;
                    Long current = byCategory.get(entry.category);
                    byCategory.put(entry.category,
                            current != null ? current + entry.amount
                                    : entry.amount);
                } else if (entryYear == prevYear && entryMonth == prevMonth) {
                    previous += entry.amount;
                }
            }
        }
        this.total = sum;
        this.previousMonthTotal = previous;
    }

    private long endOfMonthMillis() {
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(year, month, daysInMonth, 23, 59, 59);
        return cal.getTimeInMillis();
    }

    public int getYear() {
        return year;
    }

    public int getMonth() {
        return month;
    }

    public long getNowMillis() {
        return nowMillis;
    }

    public boolean isCurrentMonth() {
        return currentMonth;
    }

    public long getTotal() {
        return total;
    }

    public long getPreviousMonthTotal() {
        return previousMonthTotal;
    }

    public int getDaysInMonth() {
        return daysInMonth;
    }

    public int getDaysLeftInMonth() {
        return currentMonth ? Math.max(0, daysInMonth - elapsedDays) : 0;
    }

    public long getDailyAverage() {
        return elapsedDays > 0 ? total / elapsedDays : 0L;
    }

    /** Straight-line projection of the month total at today's rate. */
    public long getProjectedTotal() {
        if (elapsedDays <= 0) {
            return total;
        }
        return Math.round(total * (double) daysInMonth / elapsedDays);
    }

    /**
     * Share of the monthly budget used, rounded down so 99.6% never shows
     * as 100%. Returns 0 when no overall budget is set.
     */
    public int getPercentUsed() {
        if (!budget.hasMonthlyBudget()) {
            return 0;
        }
        long percent = (long) Math.floor(
                total * 100.0 / budget.getMonthlyBudget());
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0L, percent));
    }

    /** True only when spending is strictly above the monthly cap. */
    public boolean isOverBudget() {
        return budget.hasMonthlyBudget()
                && total > budget.getMonthlyBudget();
    }

    /** True once spending has reached the monthly cap or passed it. */
    public boolean hasReachedBudget() {
        return budget.hasMonthlyBudget()
                && total >= budget.getMonthlyBudget();
    }

    /** Negative once the budget is exceeded. */
    public long getRemaining() {
        return budget.getMonthlyBudget() - total;
    }

    /** Money that can still be spent today without breaking the budget. */
    public long getSafeDailyAllowance() {
        if (!budget.hasMonthlyBudget()) {
            return 0L;
        }
        int daysLeft = Math.max(1, getDaysLeftInMonth());
        long remaining = getRemaining();
        return remaining > 0 ? remaining / daysLeft : 0L;
    }

    public String getMonthLabel() {
        return MONTH_LABELS[month] + " " + year;
    }

    /** Stable key for alert de-duplication, e.g. "2026-11". */
    public String getMonthKey() {
        return String.format(Locale.US, "%04d-%02d", year, month + 1);
    }

    public List<CategoryTotal> getCategories() {
        if (cachedCategories != null) {
            return cachedCategories;
        }
        List<Map.Entry<String, Long>> raw =
                new ArrayList<>(byCategory.entrySet());
        Collections.sort(raw, (a, b) -> Long.compare(b.getValue(), a.getValue()));
        List<CategoryTotal> result = new ArrayList<>();
        for (Map.Entry<String, Long> entry : raw) {
            int share = total > 0
                    ? (int) Math.round(entry.getValue() * 100.0 / total) : 0;
            result.add(new CategoryTotal(
                    entry.getKey(), entry.getValue(), share));
        }
        cachedCategories = result;
        return result;
    }

    public CategoryTotal getTopCategory() {
        List<CategoryTotal> categories = getCategories();
        return categories.isEmpty() ? null : categories.get(0);
    }

    /**
     * Rule-based advice, most urgent first. Deterministic: same data in,
     * same suggestions out, so it reads like a coach rather than a lottery.
     */
    public List<Insight> getInsights() {
        List<Insight> insights = new ArrayList<>();

        if (total <= 0) {
            insights.add(new Insight(Insight.INFO, "Nothing logged yet",
                    "Add this month's expenses to see where your credits go, "
                            + "how fast you are burning through them, and "
                            + "what to cut first."));
            if (!budget.hasMonthlyBudget()) {
                insights.add(new Insight(Insight.INFO, "Set a monthly budget",
                        "A cap turns this list into a warning system: the app "
                                + "will alert you at 80% and when you cross it."));
            }
            return insights;
        }

        addBudgetInsight(insights);
        addCategoryOverBudgetInsights(insights);
        addConcentrationInsight(insights);
        addTrendInsight(insights);

        if (insights.size() > 4) {
            return new ArrayList<>(insights.subList(0, 4));
        }
        return insights;
    }

    private void addBudgetInsight(List<Insight> insights) {
        if (!budget.hasMonthlyBudget()) {
            insights.add(new Insight(Insight.INFO, "No budget to track against",
                    "You have spent " + money(total) + " this month. Set a "
                            + "monthly budget to get pace warnings before you "
                            + "overspend."));
            return;
        }

        long cap = budget.getMonthlyBudget();
        int percent = getPercentUsed();

        if (total > cap) {
            insights.add(new Insight(Insight.DANGER, "Over budget",
                    "You have spent " + money(total) + " of " + money(cap)
                            + " — " + money(total - cap) + " over with "
                            + getDaysLeftInMonth() + " day"
                            + (getDaysLeftInMonth() == 1 ? "" : "s")
                            + " left in the month."));
            return;
        }

        if (percent >= 80) {
            insights.add(new Insight(Insight.WARN,
                    percent + "% of your budget used",
                    money(getRemaining()) + " left for the remaining "
                            + getDaysLeftInMonth() + " day"
                            + (getDaysLeftInMonth() == 1 ? "" : "s")
                            + " — about " + money(getSafeDailyAllowance())
                            + " a day."));
            return;
        }

        long projected = getProjectedTotal();
        if (currentMonth && projected > cap) {
            insights.add(new Insight(Insight.WARN, "On pace to overspend",
                    "At " + money(getDailyAverage()) + " a day you will finish "
                            + "around " + money(projected) + " against a "
                            + money(cap) + " budget. Slowing to "
                            + money(getSafeDailyAllowance()) + " a day keeps "
                            + "you inside it."));
            return;
        }

        insights.add(new Insight(Insight.OK, "On track",
                "You have used " + percent + "% of your " + money(cap)
                        + " budget. At this pace the month closes around "
                        + money(projected) + "."));
    }

    private void addCategoryOverBudgetInsights(List<Insight> insights) {
        for (CategoryTotal category : getCategories()) {
            long cap = budget.budgetFor(category.category);
            if (cap > 0 && category.amount > cap) {
                insights.add(new Insight(Insight.WARN,
                        ExpenseCategory.labelOf(category.category)
                                + " is over its budget",
                        money(category.amount) + " spent against a "
                                + money(cap) + " cap — "
                                + money(category.amount - cap) + " over."));
            }
        }
    }

    private void addConcentrationInsight(List<Insight> insights) {
        CategoryTotal top = getTopCategory();
        if (top == null || top.sharePercent < 40) {
            return;
        }
        long saving = Math.round(top.amount * 0.25);
        insights.add(new Insight(Insight.INFO,
                ExpenseCategory.labelOf(top.category) + " is "
                        + top.sharePercent + "% of your spending",
                money(top.amount) + " of " + money(total) + ". Cutting this "
                        + "category by a quarter would free about "
                        + money(saving) + " this month."));
    }

    private void addTrendInsight(List<Insight> insights) {
        if (previousMonthTotal <= 0) {
            return;
        }
        long change = total - previousMonthTotal;
        int percent = (int) Math.round(
                Math.abs(change) * 100.0 / previousMonthTotal);
        if (change > 0 && percent >= 20) {
            insights.add(new Insight(Insight.WARN,
                    "Spending up " + percent + "% vs last month",
                    money(total) + " this month against "
                            + money(previousMonthTotal) + " last month."));
        } else if (change < 0 && percent >= 20) {
            insights.add(new Insight(Insight.OK,
                    "Spending down " + percent + "% vs last month",
                    money(total) + " this month against "
                            + money(previousMonthTotal) + " last month."));
        }
    }

    /**
     * Totals for the trailing months ending with the reference month,
     * oldest first — used by the bar chart.
     */
    public static List<MonthTotal> trailingMonths(
            List<Entry> entries, int months, long nowMillis) {
        List<MonthTotal> result = new ArrayList<>();
        if (months <= 0) {
            return result;
        }
        Calendar now = Calendar.getInstance();
        now.setTimeInMillis(nowMillis);
        int currentYear = now.get(Calendar.YEAR);
        int currentMonthIndex = now.get(Calendar.MONTH);

        for (int offset = months - 1; offset >= 0; offset--) {
            int year = currentYear;
            int month = currentMonthIndex - offset;
            while (month < 0) {
                month += 12;
                year--;
            }
            long sum = 0L;
            if (entries != null) {
                for (Entry entry : entries) {
                    if (entry == null || entry.excluded) {
                        continue;
                    }
                    Calendar cal = Calendar.getInstance();
                    cal.setTimeInMillis(entry.spentOnMillis);
                    if (cal.get(Calendar.YEAR) == year
                            && cal.get(Calendar.MONTH) == month) {
                        sum += entry.amount;
                    }
                }
            }
            result.add(new MonthTotal(MONTH_LABELS[month], sum, offset == 0));
        }
        return result;
    }

    private static String money(long value) {
        return NumberFormat.getIntegerInstance(Locale.US).format(value);
    }
}
