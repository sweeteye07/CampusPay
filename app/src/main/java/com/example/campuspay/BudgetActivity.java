package com.example.campuspay;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monthly budget editor: one overall cap plus optional per-category caps.
 * Empty fields mean "no budget" for that bucket.
 */
public class BudgetActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextInputEditText etMonthlyBudget;
    private final Map<String, TextInputEditText> categoryInputs =
            new LinkedHashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarBudget);
        toolbar.setNavigationOnClickListener(v -> finish());

        etMonthlyBudget = findViewById(R.id.etMonthlyBudget);

        LinearLayout container = findViewById(R.id.containerCategoryBudgets);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (String key : ExpenseCategory.keys()) {
            View row = inflater.inflate(R.layout.item_budget_input,
                    container, false);
            com.google.android.material.textfield.TextInputLayout layout =
                    row.findViewById(R.id.tilCategoryBudget);
            TextInputEditText input =
                    row.findViewById(R.id.etCategoryBudget);
            layout.setHint(ExpenseCategory.labelOf(key) + " limit");
            categoryInputs.put(key, input);
            container.addView(row);
        }

        findViewById(R.id.btnSaveBudget).setOnClickListener(v -> save());
        load();
    }

    private void load() {
        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }
        db.collection("budgets")
                .document(mAuth.getCurrentUser().getUid())
                .get()
                .addOnSuccessListener(doc -> {
                    ExpenseBudget budget = ExpenseBudget.fromDocument(doc);
                    if (budget.hasMonthlyBudget()) {
                        etMonthlyBudget.setText(String.valueOf(
                                budget.getMonthlyBudget()));
                    }
                    for (Map.Entry<String, TextInputEditText> entry
                            : categoryInputs.entrySet()) {
                        long cap = budget.budgetFor(entry.getKey());
                        if (cap > 0) {
                            entry.getValue().setText(String.valueOf(cap));
                        }
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Could not load budget: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
    }

    private void save() {
        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        long monthly = parseOrZero(etMonthlyBudget);
        if (monthly < 0) {
            etMonthlyBudget.setError("Enter a whole number, or leave empty");
            return;
        }
        if (monthly > ExpenseBudget.MAX_BUDGET) {
            etMonthlyBudget.setError("Up to 1,000,000 credits");
            return;
        }

        Map<String, Long> categories = new HashMap<>();
        for (Map.Entry<String, TextInputEditText> entry
                : categoryInputs.entrySet()) {
            long value = parseOrZero(entry.getValue());
            if (value < 0) {
                entry.getValue().setError("Whole credits only");
                return;
            }
            if (value > ExpenseBudget.MAX_BUDGET) {
                entry.getValue().setError("Up to 1,000,000 credits");
                return;
            }
            if (value > 0) {
                categories.put(entry.getKey(), value);
            }
        }

        List<String> warnings = ExpenseBudget.consistencyWarnings(
                monthly, categories);
        if (!warnings.isEmpty()) {
            StringBuilder message = new StringBuilder();
            for (String warning : warnings) {
                if (message.length() > 0) {
                    message.append("\n\n");
                }
                message.append(warning);
            }
            message.append("\n\nYou can still save this budget as it is.");
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Check your budget")
                    .setMessage(message.toString())
                    .setNegativeButton("Review", null)
                    .setPositiveButton("Save anyway",
                            (dialog, which) ->
                                    persistBudget(monthly, categories))
                    .show();
            return;
        }
        persistBudget(monthly, categories);
    }

    private void persistBudget(long monthly, Map<String, Long> categories) {
        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("monthlyBudget", monthly);
        data.put("categoryBudgets", categories);
        data.put("updatedAt", FieldValue.serverTimestamp());

        com.google.android.material.button.MaterialButton save =
                findViewById(R.id.btnSaveBudget);
        save.setEnabled(false);

        db.collection("budgets")
                .document(mAuth.getCurrentUser().getUid())
                .set(data)
                .addOnSuccessListener(unused -> {
                    SpendingMonitor.checkForUser(this,
                            mAuth.getCurrentUser().getUid());
                    Toast.makeText(this, "Budget saved",
                            Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    save.setEnabled(true);
                    Toast.makeText(this,
                            "Could not save budget: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    /** Empty means 0; invalid text means -1 so the caller can flag it. */
    private long parseOrZero(TextInputEditText input) {
        String raw = input.getText() != null
                ? input.getText().toString().trim() : "";
        if (raw.isEmpty()) {
            return 0L;
        }
        try {
            long value = Long.parseLong(raw);
            return value >= 0 ? value : -1L;
        } catch (NumberFormatException e) {
            return -1L;
        }
    }
}
