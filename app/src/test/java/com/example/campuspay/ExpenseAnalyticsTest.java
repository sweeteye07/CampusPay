package com.example.campuspay;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ExpenseAnalyticsTest {

    private static long at(int year, int month, int day) {
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(year, month, day, 9, 0, 0);
        return cal.getTimeInMillis();
    }

    private static ExpenseAnalytics.Entry entry(long amount, String category,
                                                long millis) {
        return new ExpenseAnalytics.Entry("test", amount, category, millis);
    }

    private static ExpenseAnalytics.Entry excludedEntry(long amount,
                                                        String category,
                                                        long millis) {
        return new ExpenseAnalytics.Entry("not spending", amount, category,
                millis, true);
    }

    private static boolean anyContains(List<String> lines, String fragment) {
        for (String line : lines) {
            if (line.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static List<ExpenseAnalytics.Entry> list(
            ExpenseAnalytics.Entry... entries) {
        return new ArrayList<>(Arrays.asList(entries));
    }

    private static boolean hasTitle(List<ExpenseAnalytics.Insight> insights,
                                    String fragment) {
        for (ExpenseAnalytics.Insight insight : insights) {
            if (insight.title.contains(fragment)) {
                return true;
            }
        }
        return false;
    }

    private static ExpenseAnalytics.Insight first(
            List<ExpenseAnalytics.Insight> insights) {
        return insights.get(0);
    }

    @Test
    public void totalsAndSharesAreComputedForTheMonth() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(300, ExpenseCategory.FOOD, at(2026, 10, 5)),
                        entry(100, ExpenseCategory.TRANSPORT, at(2026, 10, 9)),
                        entry(900, ExpenseCategory.FOOD, at(2026, 9, 20))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(400, analytics.getTotal());
        assertEquals(2, analytics.getCategories().size());
        assertEquals(ExpenseCategory.FOOD,
                analytics.getTopCategory().category);
        assertEquals(75, analytics.getTopCategory().sharePercent);
        assertEquals(900, analytics.getPreviousMonthTotal());
    }

    @Test
    public void overBudgetIsTheMostUrgentSuggestion() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(600, ExpenseCategory.SHOPPING, at(2026, 10, 3))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(120, analytics.getPercentUsed());
        assertEquals(-100, analytics.getRemaining());
        assertEquals(ExpenseAnalytics.Insight.DANGER,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "Over budget"));
    }

    @Test
    public void eightyPercentWarnsWithADailyAllowance() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(400, ExpenseCategory.FOOD, at(2026, 10, 4))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(80, analytics.getPercentUsed());
        assertEquals(10, analytics.getDaysLeftInMonth());
        assertEquals(10, analytics.getSafeDailyAllowance());
        assertEquals(ExpenseAnalytics.Insight.WARN,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "80%"));
    }

    @Test
    public void fastPaceProjectsAnOverspend() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(300, ExpenseCategory.FOOD, at(2026, 10, 10))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 10));

        assertEquals(900, analytics.getProjectedTotal());
        assertTrue(hasTitle(analytics.getInsights(),
                "On pace to overspend"));
    }

    @Test
    public void lowSpendIsOnTrack() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(100, ExpenseCategory.BOOKS, at(2026, 10, 2))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(ExpenseAnalytics.Insight.OK,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "On track"));
    }

    @Test
    public void categoryCapsAreCheckedIndividually() {
        Map<String, Long> caps = new HashMap<>();
        caps.put(ExpenseCategory.FOOD, 200L);

        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(250, ExpenseCategory.FOOD, at(2026, 10, 7))),
                new ExpenseBudget(0, caps),
                2026, 10, at(2026, 10, 20));

        assertTrue(hasTitle(analytics.getInsights(), "over its budget"));
        assertTrue(hasTitle(analytics.getInsights(),
                ExpenseCategory.labelOf(ExpenseCategory.FOOD)));
    }

    @Test
    public void dominantCategorySuggestsTrimmingIt() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(500, ExpenseCategory.SHOPPING, at(2026, 10, 8)),
                        entry(500, ExpenseCategory.FOOD, at(2026, 10, 9))),
                ExpenseBudget.none(),
                2026, 10, at(2026, 10, 20));

        assertTrue(hasTitle(analytics.getInsights(), "50% of your spending"));
    }

    @Test
    public void spendingJumpVersusLastMonthIsFlagged() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(120, ExpenseCategory.FOOD, at(2026, 10, 3)),
                        entry(60, ExpenseCategory.FOOD, at(2026, 9, 3))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertTrue(hasTitle(analytics.getInsights(), "Spending up 100%"));
    }

    @Test
    public void emptyMonthAsksForData() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(), ExpenseBudget.none(), 2026, 10, at(2026, 10, 20));

        assertEquals(0, analytics.getTotal());
        assertEquals(0, analytics.getPercentUsed());
        assertEquals(ExpenseAnalytics.Insight.INFO,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "Nothing logged yet"));
    }

    @Test
    public void trailingMonthsSumsOldestFirst() {
        List<ExpenseAnalytics.MonthTotal> months =
                ExpenseAnalytics.trailingMonths(
                        list(entry(10, ExpenseCategory.FOOD, at(2026, 8, 3)),
                                entry(20, ExpenseCategory.FOOD, at(2026, 9, 3)),
                                entry(30, ExpenseCategory.FOOD, at(2026, 10, 3))),
                        3, at(2026, 10, 20));

        assertEquals(3, months.size());
        assertEquals(10, months.get(0).amount);
        assertEquals(30, months.get(2).amount);
        assertTrue(months.get(2).currentMonth);
        assertFalse(months.get(0).currentMonth);
    }

    @Test
    public void unknownCategoryFallsBackToOther() {
        assertEquals(ExpenseCategory.OTHER,
                ExpenseCategory.sanitize("crypto"));
        assertEquals("Other",
                ExpenseCategory.labelOf("crypto"));
        assertFalse(ExpenseCategory.isValid("crypto"));
    }

    @Test
    public void justUnderTheBudgetIsNotReportedAsOverBudget() {
        // 499 of 500 is 99.8%. It used to round up to 100% and turn the
        // status red even though one credit was still left.
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(499, ExpenseCategory.FOOD, at(2026, 10, 5))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(99, analytics.getPercentUsed());
        assertFalse(analytics.isOverBudget());
        assertFalse(analytics.hasReachedBudget());
        assertEquals(ExpenseAnalytics.Insight.WARN,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "99%"));
    }

    @Test
    public void spendingExactlyAtTheBudgetIsUsedUpButNotOver() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(500, ExpenseCategory.FOOD, at(2026, 10, 5))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(100, analytics.getPercentUsed());
        assertEquals(0, analytics.getRemaining());
        assertEquals(0, analytics.getSafeDailyAllowance());
        assertFalse(analytics.isOverBudget());
        assertTrue(analytics.hasReachedBudget());
        assertEquals(ExpenseAnalytics.Insight.WARN,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "100%"));
    }

    @Test
    public void oneCreditPastTheBudgetIsOverBudget() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(501, ExpenseCategory.FOOD, at(2026, 10, 5))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertTrue(analytics.isOverBudget());
        assertTrue(analytics.hasReachedBudget());
        assertEquals(-1, analytics.getRemaining());
        assertEquals(ExpenseAnalytics.Insight.DANGER,
                first(analytics.getInsights()).level);
        assertTrue(hasTitle(analytics.getInsights(), "Over budget"));
    }

    @Test
    public void withoutABudgetNothingIsMarkedOverOrReached() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(900, ExpenseCategory.SHOPPING, at(2026, 10, 5))),
                null,
                2026, 10, at(2026, 10, 20));

        assertEquals(0, analytics.getPercentUsed());
        assertFalse(analytics.isOverBudget());
        assertFalse(analytics.hasReachedBudget());
        assertTrue(hasTitle(analytics.getInsights(),
                "No budget to track against"));
    }

    @Test
    public void spendingDropIsReportedAsProgress() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(50, ExpenseCategory.FOOD, at(2026, 10, 3)),
                        entry(100, ExpenseCategory.FOOD, at(2026, 9, 3))),
                new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertTrue(hasTitle(analytics.getInsights(), "Spending down 50%"));
    }

    @Test
    public void pastMonthCountsAsFullyElapsed() {
        ExpenseAnalytics analytics = new ExpenseAnalytics(
                list(entry(300, ExpenseCategory.BOOKS, at(2026, 8, 10))),
                new ExpenseBudget(500),
                2026, 8, at(2026, 9, 20));

        assertFalse(analytics.isCurrentMonth());
        assertEquals(30, analytics.getDaysInMonth());
        assertEquals(0, analytics.getDaysLeftInMonth());
        assertEquals(10, analytics.getDailyAverage());
        assertEquals(300, analytics.getProjectedTotal());
    }

    @Test
    public void excludedRowsStayOutOfTotalsCategoriesAndTrend() {
        List<ExpenseAnalytics.Entry> entries = list(
                entry(120, ExpenseCategory.FOOD, at(2026, 10, 5)),
                excludedEntry(200, ExpenseCategory.SHOPPING, at(2026, 10, 6)),
                excludedEntry(300, ExpenseCategory.FOOD, at(2026, 9, 10)));

        ExpenseAnalytics analytics = new ExpenseAnalytics(
                entries, new ExpenseBudget(500),
                2026, 10, at(2026, 10, 20));

        assertEquals(120, analytics.getTotal());
        assertEquals(0, analytics.getPreviousMonthTotal());
        assertEquals(1, analytics.getCategories().size());
        assertEquals(ExpenseCategory.FOOD,
                analytics.getTopCategory().category);
        assertEquals(120, analytics.getTopCategory().amount);
        assertFalse(analytics.isOverBudget());
        assertEquals(24, analytics.getPercentUsed());

        List<ExpenseAnalytics.MonthTotal> trend =
                ExpenseAnalytics.trailingMonths(entries, 2, at(2026, 10, 20));
        assertEquals(0, trend.get(0).amount);
        assertEquals(120, trend.get(1).amount);
    }

    @Test
    public void categoryLimitAboveMonthlyBudgetProducesAWarning() {
        Map<String, Long> caps = new HashMap<>();
        caps.put(ExpenseCategory.FOOD, 600L);
        caps.put(ExpenseCategory.BOOKS, 100L);

        List<String> warnings = ExpenseBudget.consistencyWarnings(500, caps);

        assertEquals(2, warnings.size());
        assertTrue(anyContains(warnings, "Food & drinks limit (600 credits)"));
        assertTrue(anyContains(warnings,
                "above the monthly budget of 500 credits"));
        assertTrue(anyContains(warnings,
                "add up to 700 credits, 200 more"));
    }

    @Test
    public void budgetWarningsUseSingularCreditForOne() {
        Map<String, Long> caps = new HashMap<>();
        caps.put(ExpenseCategory.FOOD, 2L);

        List<String> warnings = ExpenseBudget.consistencyWarnings(1, caps);

        assertEquals(2, warnings.size());
        assertTrue(anyContains(warnings,
                "Food & drinks limit (2 credits) is above"));
        assertTrue(anyContains(warnings,
                "above the monthly budget of 1 credit."));
        assertTrue(anyContains(warnings,
                "add up to 2 credits, 1 more than the monthly "
                        + "budget of 1 credit."));
    }

    @Test
    public void sensibleOrEqualCategoryLimitsDoNotWarn() {
        Map<String, Long> caps = new HashMap<>();
        caps.put(ExpenseCategory.FOOD, 200L);
        caps.put(ExpenseCategory.TRANSPORT, 300L);

        assertTrue(ExpenseBudget.consistencyWarnings(500, caps).isEmpty());
    }

    @Test
    public void noOverallBudgetSkipsConsistencyChecks() {
        Map<String, Long> caps = new HashMap<>();
        caps.put(ExpenseCategory.FOOD, 600L);

        assertTrue(ExpenseBudget.consistencyWarnings(0, caps).isEmpty());
        assertTrue(ExpenseBudget.consistencyWarnings(500,
                new HashMap<String, Long>()).isEmpty());
    }

    @Test
    public void trailingMonthsCrossTheYearBoundary() {
        List<ExpenseAnalytics.MonthTotal> months =
                ExpenseAnalytics.trailingMonths(
                        list(entry(10, ExpenseCategory.FOOD,
                                        at(2025, Calendar.NOVEMBER, 15)),
                                entry(20, ExpenseCategory.FOOD,
                                        at(2025, Calendar.DECEMBER, 3)),
                                entry(30, ExpenseCategory.FOOD,
                                        at(2026, Calendar.JANUARY, 5))),
                        3, at(2026, Calendar.JANUARY, 10));

        assertEquals(3, months.size());
        assertEquals("Nov", months.get(0).label);
        assertEquals(10, months.get(0).amount);
        assertEquals("Dec", months.get(1).label);
        assertEquals(20, months.get(1).amount);
        assertEquals("Jan", months.get(2).label);
        assertEquals(30, months.get(2).amount);
        assertTrue(months.get(2).currentMonth);
    }
}
