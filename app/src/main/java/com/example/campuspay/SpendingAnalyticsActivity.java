package com.example.campuspay;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Spending analytics: budget pace, rule-based suggestions, category
 * breakdown and a six-month trend.
 */
public class SpendingAnalyticsActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    private TextView tvMonth;
    private TextView tvSpent;
    private TextView tvBudgetLine;
    private TextView tvPace;
    private TextView tvNoCategories;
    private TextView tvTrendEmpty;
    private LinearProgressIndicator progress;
    private LinearLayout containerInsights;
    private LinearLayout containerCategories;
    private LinearLayout containerTrend;
    private View btnNextMonth;
    private com.google.android.material.button.MaterialButton btnBudget;

    private final List<ExpenseAnalytics.Entry> entries = new ArrayList<>();
    private ExpenseBudget budget = ExpenseBudget.none();
    private int monthOffset = 0;

    private final NumberFormat numberFormat =
            NumberFormat.getIntegerInstance(Locale.US);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_spending_analytics);

        mAuth = FirebaseAuth.getInstance();

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarAnalytics);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvMonth = findViewById(R.id.tvAnalyticsMonth);
        tvSpent = findViewById(R.id.tvHeroSpent);
        tvBudgetLine = findViewById(R.id.tvHeroBudget);
        tvPace = findViewById(R.id.tvHeroPace);
        tvNoCategories = findViewById(R.id.tvNoCategories);
        tvTrendEmpty = findViewById(R.id.tvTrendEmpty);
        progress = findViewById(R.id.progressAnalyticsBudget);
        containerInsights = findViewById(R.id.containerInsights);
        containerCategories = findViewById(R.id.containerCategories);
        containerTrend = findViewById(R.id.containerTrend);
        btnNextMonth = findViewById(R.id.btnNextMonthAnalytics);
        btnBudget = findViewById(R.id.btnAnalyticsBudget);

        findViewById(R.id.btnPrevMonthAnalytics).setOnClickListener(v -> {
            monthOffset--;
            load();
        });
        btnNextMonth.setOnClickListener(v -> {
            if (monthOffset < 0) {
                monthOffset++;
                load();
            }
        });

        btnBudget.setOnClickListener(v ->
                startActivity(new android.content.Intent(
                        this, BudgetActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }
        final String userId = mAuth.getCurrentUser().getUid();

        ExpenseRepository.load(userId, new ExpenseRepository.Listener() {
            @Override
            public void onLoaded(List<Expense> expenses, ExpenseBudget loaded) {
                budget = loaded;
                entries.clear();
                for (Expense expense : expenses) {
                    entries.add(expense.toEntry());
                }
                render();
            }

            @Override
            public void onError(Exception e) {
                render();
                Toast.makeText(SpendingAnalyticsActivity.this,
                        "Failed to load analytics: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void render() {
        Calendar ref = Calendar.getInstance();
        ref.set(Calendar.DAY_OF_MONTH, 1);
        ref.add(Calendar.MONTH, monthOffset);

        ExpenseAnalytics analytics = new ExpenseAnalytics(
                entries, budget, ref.get(Calendar.YEAR),
                ref.get(Calendar.MONTH), System.currentTimeMillis());

        tvMonth.setText(analytics.getMonthLabel());
        btnNextMonth.setEnabled(monthOffset < 0);
        btnNextMonth.setAlpha(monthOffset < 0 ? 1f : 0.35f);

        tvSpent.setText(CreditText.amount(analytics.getTotal()));
        btnBudget.setText(budget.hasAnyBudget()
                ? "Edit budget" : "Set budget");

        if (budget.hasMonthlyBudget()) {
            tvBudgetLine.setText("of " + CreditText.amount(
                    budget.getMonthlyBudget()) + " budgeted · "
                    + analytics.getPercentUsed() + "% used");
            progress.setVisibility(View.VISIBLE);
            progress.setProgressCompat(
                    Math.min(100, analytics.getPercentUsed()), false);
            int color = analytics.hasReachedBudget()
                    ? ContextCompat.getColor(this, R.color.danger)
                    : analytics.getPercentUsed() >= 80
                    ? ContextCompat.getColor(this, R.color.credits_gold)
                    : ContextCompat.getColor(this, R.color.success);
            progress.setIndicatorColor(color);
        } else {
            tvBudgetLine.setText("No budget set");
            progress.setVisibility(View.INVISIBLE);
        }

        if (analytics.getTotal() <= 0) {
            tvPace.setText("Nothing logged for this month yet.");
        } else {
            tvPace.setText("Daily average "
                    + CreditText.amount(analytics.getDailyAverage())
                    + " · projected month end "
                    + CreditText.amount(analytics.getProjectedTotal())
                    + (analytics.isCurrentMonth()
                    ? " · " + analytics.getDaysLeftInMonth() + " days left"
                    : ""));
        }

        renderInsights(analytics);
        renderCategories(analytics);
        renderTrend(analytics.getNowMillis());
    }

    private void renderInsights(ExpenseAnalytics analytics) {
        containerInsights.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (ExpenseAnalytics.Insight insight : analytics.getInsights()) {
            View row = inflater.inflate(R.layout.item_insight,
                    containerInsights, false);
            View bar = row.findViewById(R.id.viewInsightBar);
            TextView title = row.findViewById(R.id.tvInsightTitle);
            TextView detail = row.findViewById(R.id.tvInsightDetail);

            title.setText(insight.title);
            detail.setText(insight.detail);
            bar.setBackgroundColor(insightColor(insight.level));
            containerInsights.addView(row);
        }
    }

    private int insightColor(int level) {
        switch (level) {
            case ExpenseAnalytics.Insight.DANGER:
                return ContextCompat.getColor(this, R.color.danger);
            case ExpenseAnalytics.Insight.WARN:
                return ContextCompat.getColor(this, R.color.credits_gold);
            case ExpenseAnalytics.Insight.OK:
                return ContextCompat.getColor(this, R.color.success);
            default:
                return ContextCompat.getColor(this, R.color.brand_primary);
        }
    }

    private void renderCategories(ExpenseAnalytics analytics) {
        containerCategories.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        List<ExpenseAnalytics.CategoryTotal> categories =
                analytics.getCategories();

        tvNoCategories.setVisibility(
                categories.isEmpty() ? View.VISIBLE : View.GONE);

        for (ExpenseAnalytics.CategoryTotal category : categories) {
            View row = inflater.inflate(R.layout.item_category_bar,
                    containerCategories, false);
            TextView name = row.findViewById(R.id.tvCategoryName);
            TextView amount = row.findViewById(R.id.tvCategoryAmount);
            TextView share = row.findViewById(R.id.tvCategoryShare);
            LinearProgressIndicator bar =
                    row.findViewById(R.id.progressCategory);

            int color = ExpenseCategory.colorOf(category.category);
            name.setText(ExpenseCategory.labelOf(category.category));
            name.setTextColor(color);
            amount.setText(numberFormat.format(category.amount));
            share.setText(category.sharePercent + "%");
            bar.setIndicatorColor(color);
            bar.setProgressCompat(category.sharePercent, false);

            containerCategories.addView(row);
        }
    }

    private void renderTrend(long nowMillis) {
        containerTrend.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        List<ExpenseAnalytics.MonthTotal> months =
                ExpenseAnalytics.trailingMonths(entries, 6, nowMillis);

        long max = 0L;
        boolean any = false;
        for (ExpenseAnalytics.MonthTotal month : months) {
            max = Math.max(max, month.amount);
            any = any || month.amount > 0;
        }
        tvTrendEmpty.setVisibility(any ? View.GONE : View.VISIBLE);

        int maxBarPx = (int) (96 * getResources().getDisplayMetrics().density);

        for (ExpenseAnalytics.MonthTotal month : months) {
            View column = inflater.inflate(R.layout.item_trend_column,
                    containerTrend, false);
            TextView amount = column.findViewById(R.id.tvTrendAmount);
            TextView label = column.findViewById(R.id.tvTrendMonth);
            View bar = column.findViewById(R.id.viewTrendBar);

            amount.setText(month.amount > 0
                    ? numberFormat.format(month.amount) : "–");
            label.setText(month.label);

            int height = max > 0
                    ? (int) Math.max(4 * getResources().getDisplayMetrics().density,
                    maxBarPx * (month.amount / (double) max))
                    : (int) (4 * getResources().getDisplayMetrics().density);

            ViewGroup.LayoutParams params = bar.getLayoutParams();
            params.height = height;
            bar.setLayoutParams(params);

            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(6 * getResources().getDisplayMetrics().density);
            shape.setColor(month.currentMonth
                    ? ContextCompat.getColor(this, R.color.brand_primary)
                    : ContextCompat.getColor(this, R.color.brand_primary_light));
            bar.setBackground(shape);

            containerTrend.addView(column);
        }
    }
}
