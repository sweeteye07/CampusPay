package com.example.campuspay;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Monthly expense list: total spent, budget progress, and every expense
 * logged in the selected month. This is the main entry point of the
 * spending tracker.
 */
public class ExpensesActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private RecyclerView recyclerView;
    private TextView tvMonth;
    private View cardEmpty;
    private TextView tvEmptyTitle;
    private TextView tvEmpty;
    private TextView tvSpent;
    private TextView tvBudgetLine;
    private TextView tvStatus;
    private LinearProgressIndicator progress;
    private View btnNextMonth;
    private ActivityResultLauncher<Intent> editLauncher;

    private ExpenseAdapter adapter;
    private final List<Expense> allExpenses = new ArrayList<>();
    private ExpenseBudget budget = ExpenseBudget.none();
    private int monthOffset = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expenses);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarExpenses);
        toolbar.setNavigationOnClickListener(v -> finish());

        tvMonth = findViewById(R.id.tvExpenseMonth);
        cardEmpty = findViewById(R.id.cardExpensesEmpty);
        tvEmptyTitle = findViewById(R.id.tvExpensesEmptyTitle);
        tvEmpty = findViewById(R.id.tvExpensesEmpty);
        tvSpent = findViewById(R.id.tvMonthSpent);
        tvBudgetLine = findViewById(R.id.tvBudgetLine);
        tvStatus = findViewById(R.id.tvBudgetStatus);
        progress = findViewById(R.id.progressBudget);
        btnNextMonth = findViewById(R.id.btnNextMonth);

        recyclerView = findViewById(R.id.expensesRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ExpenseAdapter(this::openExpense);
        recyclerView.setAdapter(adapter);

        editLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    Intent data = result.getData();
                    if (result.getResultCode() == RESULT_OK && data != null
                            && data.getBooleanExtra(
                            AddExpenseActivity.EXTRA_DELETED, false)) {
                        showDeletedSnackbar(data);
                    }
                });

        findViewById(R.id.btnPrevMonth).setOnClickListener(v -> {
            monthOffset--;
            load();
        });
        btnNextMonth.setOnClickListener(v -> {
            if (monthOffset < 0) {
                monthOffset++;
                load();
            }
        });

        findViewById(R.id.btnAddExpense).setOnClickListener(v ->
                startActivity(new Intent(this, AddExpenseActivity.class)));

        findViewById(R.id.btnEditBudget).setOnClickListener(v ->
                startActivity(new Intent(this, BudgetActivity.class)));

        findViewById(R.id.btnAnalytics).setOnClickListener(v ->
                startActivity(new Intent(
                        this, SpendingAnalyticsActivity.class)));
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
                allExpenses.clear();
                allExpenses.addAll(expenses);
                render();
            }

            @Override
            public void onError(Exception e) {
                // Still render the month chrome and empty state so the
                // screen never looks blank when the read is refused.
                render();
                Toast.makeText(ExpensesActivity.this,
                        "Failed to load expenses: " + e.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void render() {
        Calendar ref = Calendar.getInstance();
        ref.set(Calendar.DAY_OF_MONTH, 1);
        ref.add(Calendar.MONTH, monthOffset);
        int year = ref.get(Calendar.YEAR);
        int month = ref.get(Calendar.MONTH);

        List<ExpenseAnalytics.Entry> entries = new ArrayList<>();
        List<Expense> monthExpenses = new ArrayList<>();
        for (Expense expense : allExpenses) {
            entries.add(expense.toEntry());
            if (isInMonth(expense.getSpentOn(), year, month)) {
                monthExpenses.add(expense);
            }
        }

        ExpenseAnalytics analytics = new ExpenseAnalytics(
                entries, budget, year, month, System.currentTimeMillis());

        tvMonth.setText(analytics.getMonthLabel());
        btnNextMonth.setEnabled(monthOffset < 0);
        btnNextMonth.setAlpha(monthOffset < 0 ? 1f : 0.35f);

        tvSpent.setText(CreditText.amount(analytics.getTotal()));

        if (budget.hasMonthlyBudget()) {
            tvBudgetLine.setText("of " + CreditText.amount(
                    budget.getMonthlyBudget()) + " budgeted");
            progress.setVisibility(View.VISIBLE);
            progress.setProgressCompat(
                    Math.min(100, analytics.getPercentUsed()), true);
        } else {
            tvBudgetLine.setText("No budget set — tap Budget to add one");
            progress.setVisibility(View.INVISIBLE);
        }

        applyStatus(analytics, budget);
        adapter.setItems(monthExpenses);
        boolean empty = monthExpenses.isEmpty();
        cardEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        recyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) {
            boolean current = analytics.isCurrentMonth();
            tvEmptyTitle.setText(current
                    ? "Nothing logged this month yet"
                    : "No expenses in " + analytics.getMonthLabel());
            tvEmpty.setText(current
                    ? "Tap Add expense below to log your first one. "
                    + "It takes a few seconds."
                    : "Use the arrows above to check another month.");
        }
    }

    private void applyStatus(ExpenseAnalytics analytics, ExpenseBudget budget) {
        int color;
        String label;

        if (!budget.hasMonthlyBudget()) {
            tvStatus.setBackgroundResource(R.drawable.bg_role_pill);
            color = ContextCompat.getColor(this, R.color.text_secondary);
            label = "No budget";
        } else if (analytics.isOverBudget()) {
            tvStatus.setBackgroundResource(R.drawable.bg_pill_danger);
            color = ContextCompat.getColor(this, R.color.danger);
            label = "Over budget";
        } else if (analytics.hasReachedBudget()) {
            tvStatus.setBackgroundResource(R.drawable.bg_pill_danger);
            color = ContextCompat.getColor(this, R.color.danger);
            label = "Budget used up";
        } else if (analytics.getPercentUsed() >= 80) {
            tvStatus.setBackgroundResource(R.drawable.bg_role_pill);
            color = ContextCompat.getColor(this, R.color.credits_gold);
            label = "Watch out";
        } else {
            tvStatus.setBackgroundResource(R.drawable.bg_pill_success);
            color = ContextCompat.getColor(this, R.color.success);
            label = "On track";
        }

        tvStatus.setTextColor(color);
        tvStatus.setText(label);
        progress.setIndicatorColor(color);
    }

    private boolean isInMonth(Timestamp timestamp, int year, int month) {
        if (timestamp == null) {
            return false;
        }
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(timestamp.toDate().getTime());
        return cal.get(Calendar.YEAR) == year
                && cal.get(Calendar.MONTH) == month;
    }

    private void openExpense(Expense expense) {
        Intent intent = new Intent(this, AddExpenseActivity.class);
        intent.putExtra(AddExpenseActivity.EXTRA_ID, expense.getId());
        intent.putExtra(AddExpenseActivity.EXTRA_TITLE, expense.getTitle());
        intent.putExtra(AddExpenseActivity.EXTRA_AMOUNT, expense.getAmount());
        intent.putExtra(AddExpenseActivity.EXTRA_CATEGORY,
                expense.getCategory());
        intent.putExtra(AddExpenseActivity.EXTRA_NOTE, expense.getNote());
        intent.putExtra(AddExpenseActivity.EXTRA_DATE,
                expense.getSpentOnMillis());
        intent.putExtra(AddExpenseActivity.EXTRA_SOURCE,
                expense.getSource());
        intent.putExtra(AddExpenseActivity.EXTRA_SOURCE_ID,
                expense.getSourceId());
        intent.putExtra(AddExpenseActivity.EXTRA_EXCLUDED,
                expense.isExcluded());
        editLauncher.launch(intent);
    }

    /**
     * Deletion is immediate, but until the snackbar goes away the user can
     * put the same row back. Reusing its document id keeps auto-captured
     * rows idempotent if the wallet ever writes that ledger entry again.
     */
    private void showDeletedSnackbar(Intent data) {
        String title = data.getStringExtra(AddExpenseActivity.EXTRA_TITLE);
        String message = title == null || title.trim().isEmpty()
                ? "Expense deleted"
                : "Deleted \"" + title.trim() + "\"";
        Snackbar snackbar = Snackbar.make(
                recyclerView, message, Snackbar.LENGTH_LONG);
        snackbar.setAnchorView(findViewById(R.id.btnAddExpense));
        snackbar.setAction("Undo", v -> restoreDeleted(data));
        snackbar.show();
    }

    private void restoreDeleted(Intent data) {
        if (mAuth.getCurrentUser() == null) {
            return;
        }
        String id = data.getStringExtra(AddExpenseActivity.EXTRA_ID);
        String title = data.getStringExtra(AddExpenseActivity.EXTRA_TITLE);
        long amount = data.getLongExtra(
                AddExpenseActivity.EXTRA_AMOUNT, 0L);
        if (id == null || id.isEmpty() || title == null
                || title.trim().isEmpty() || amount <= 0) {
            Toast.makeText(this, "Could not restore that expense",
                    Toast.LENGTH_LONG).show();
            return;
        }

        final String userId = mAuth.getCurrentUser().getUid();
        Map<String, Object> values = new HashMap<>();
        values.put("userId", userId);
        values.put("title", title.trim());
        values.put("amount", amount);
        values.put("category", ExpenseCategory.sanitize(
                data.getStringExtra(AddExpenseActivity.EXTRA_CATEGORY)));
        String note = data.getStringExtra(AddExpenseActivity.EXTRA_NOTE);
        values.put("note", note != null ? note : "");
        long when = data.getLongExtra(
                AddExpenseActivity.EXTRA_DATE, System.currentTimeMillis());
        values.put("spentOn", new Timestamp(new Date(when)));
        values.put("createdAt", FieldValue.serverTimestamp());

        String source = data.getStringExtra(AddExpenseActivity.EXTRA_SOURCE);
        if (Expense.SOURCE_MARKETPLACE.equals(source)
                || Expense.SOURCE_TRANSFER.equals(source)) {
            values.put("source", source);
            String sourceId = data.getStringExtra(
                    AddExpenseActivity.EXTRA_SOURCE_ID);
            if (sourceId != null && !sourceId.isEmpty()) {
                values.put("sourceId", sourceId);
            }
            values.put("excluded", data.getBooleanExtra(
                    AddExpenseActivity.EXTRA_EXCLUDED, false));
        }

        db.collection("expenses").document(id).set(values)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Expense restored",
                            Toast.LENGTH_SHORT).show();
                    SpendingMonitor.checkForUser(this, userId);
                    load();
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Could not restore: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
    }
}
