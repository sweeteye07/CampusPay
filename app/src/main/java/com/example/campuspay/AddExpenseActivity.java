package com.example.campuspay;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Create or edit one expense. */
public class AddExpenseActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "expenseId";
    public static final String EXTRA_TITLE = "expenseTitle";
    public static final String EXTRA_AMOUNT = "expenseAmount";
    public static final String EXTRA_CATEGORY = "expenseCategory";
    public static final String EXTRA_NOTE = "expenseNote";
    public static final String EXTRA_DATE = "expenseDate";
    public static final String EXTRA_SOURCE = "expenseSource";
    public static final String EXTRA_SOURCE_ID = "expenseSourceId";
    public static final String EXTRA_EXCLUDED = "expenseExcluded";
    public static final String EXTRA_DELETED = "expenseDeleted";

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    private TextInputEditText etAmount;
    private TextInputEditText etTitle;
    private TextInputEditText etNote;
    private ChipGroup chipGroup;
    private TextView tvDate;
    private View autoCaptureCard;
    private TextView tvAutoCaptureDetail;
    private com.google.android.material.checkbox.MaterialCheckBox cbCountInTotals;

    private String expenseId;
    private String autoSource;
    private String autoSourceId;
    private boolean autoCaptured;
    private String selectedCategory = ExpenseCategory.FOOD;
    private long spentOnMillis = System.currentTimeMillis();
    private boolean saving = false;

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_expense);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etAmount = findViewById(R.id.etAmount);
        etTitle = findViewById(R.id.etTitle);
        etNote = findViewById(R.id.etNote);
        chipGroup = findViewById(R.id.chipGroupCategory);
        tvDate = findViewById(R.id.tvSelectedDate);
        autoCaptureCard = findViewById(R.id.cardAutoCapture);
        tvAutoCaptureDetail = findViewById(R.id.tvAutoCaptureDetail);
        cbCountInTotals = findViewById(R.id.cbCountInTotals);

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.toolbarAddExpense);
        toolbar.setNavigationOnClickListener(v -> finish());

        expenseId = getIntent().getStringExtra(EXTRA_ID);
        boolean editing = expenseId != null;

        toolbar.setTitle(editing ? "Edit expense" : "Add expense");
        findViewById(R.id.btnDeleteExpense).setVisibility(
                editing ? View.VISIBLE : View.GONE);

        if (editing) {
            etTitle.setText(getIntent().getStringExtra(EXTRA_TITLE));
            etAmount.setText(String.valueOf(
                    getIntent().getLongExtra(EXTRA_AMOUNT, 0L)));
            etNote.setText(getIntent().getStringExtra(EXTRA_NOTE));
            selectedCategory = ExpenseCategory.sanitize(
                    getIntent().getStringExtra(EXTRA_CATEGORY));
            long when = getIntent().getLongExtra(EXTRA_DATE, 0L);
            if (when > 0) {
                spentOnMillis = when;
            }
            bindAutoCapture();
        }

        buildCategoryChips();
        tvDate.setText(dateFormat.format(new Date(spentOnMillis)));
        findViewById(R.id.btnPickDate).setOnClickListener(v -> pickDate());

        findViewById(R.id.btnSaveExpense).setOnClickListener(v -> save());
        findViewById(R.id.btnDeleteExpense).setOnClickListener(v ->
                confirmDelete());
    }

    /**
     * Wallet-captured rows explain where they came from and let the user
     * decide whether they count as spending (a transfer to a friend may
     * not). Plain manual expenses never show this panel.
     */
    private void bindAutoCapture() {
        autoSource = getIntent().getStringExtra(EXTRA_SOURCE);
        autoSourceId = getIntent().getStringExtra(EXTRA_SOURCE_ID);
        autoCaptured = Expense.SOURCE_MARKETPLACE.equals(autoSource)
                || Expense.SOURCE_TRANSFER.equals(autoSource);
        if (!autoCaptured) {
            return;
        }
        boolean excluded = getIntent().getBooleanExtra(EXTRA_EXCLUDED, false);
        autoCaptureCard.setVisibility(View.VISIBLE);
        cbCountInTotals.setChecked(!excluded);
        tvAutoCaptureDetail.setText(
                Expense.SOURCE_MARKETPLACE.equals(autoSource)
                        ? "This marketplace reward was logged as Shopping "
                        + "automatically. Change the category or amount if "
                        + "the wallet recorded something different."
                        : "This outgoing transfer was logged as Other "
                        + "automatically. Sending credits to a friend is not "
                        + "always spending: untick below to leave it out of "
                        + "your totals.");
    }

    private void buildCategoryChips() {
        chipGroup.removeAllViews();
        String[] keys = ExpenseCategory.keys();
        for (String key : keys) {
            Chip chip = new Chip(this);
            chip.setText(ExpenseCategory.labelOf(key));
            chip.setCheckable(true);
            chip.setTag(key);
            chip.setChecked(key.equals(selectedCategory));
            chip.setOnClickListener(v -> selectedCategory = key);
            chipGroup.addView(chip);
        }
    }

    private void pickDate() {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(spentOnMillis);
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth, 12, 0, 0);
                    picked.set(Calendar.MILLISECOND, 0);
                    spentOnMillis = picked.getTimeInMillis();
                    tvDate.setText(dateFormat.format(new Date(spentOnMillis)));
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH));
        dialog.getDatePicker().setMaxDate(System.currentTimeMillis());
        dialog.show();
    }

    private void save() {
        if (saving) {
            return;
        }
        if (mAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        String title = etTitle.getText() != null
                ? etTitle.getText().toString().trim() : "";
        String amountText = etAmount.getText() != null
                ? etAmount.getText().toString().trim() : "";
        String note = etNote.getText() != null
                ? etNote.getText().toString().trim() : "";

        if (title.isEmpty()) {
            etTitle.setError("Give the expense a name");
            etTitle.requestFocus();
            return;
        }
        if (title.length() > Expense.MAX_TITLE_LENGTH) {
            etTitle.setError("Keep it under 80 characters");
            etTitle.requestFocus();
            return;
        }

        long amount;
        try {
            amount = Long.parseLong(amountText);
        } catch (NumberFormatException e) {
            etAmount.setError("Enter an amount in whole credits");
            etAmount.requestFocus();
            return;
        }
        if (amount <= 0) {
            etAmount.setError("Amount must be greater than zero");
            etAmount.requestFocus();
            return;
        }
        if (amount > Expense.MAX_AMOUNT) {
            etAmount.setError("Amount cannot be more than 1,000,000 credits");
            etAmount.requestFocus();
            return;
        }
        if (note.length() > Expense.MAX_NOTE_LENGTH) {
            etNote.setError("Keep the note under 200 characters");
            etNote.requestFocus();
            return;
        }

        saving = true;

        Map<String, Object> data = new HashMap<>();
        data.put("userId", mAuth.getCurrentUser().getUid());
        data.put("title", title);
        data.put("amount", amount);
        data.put("category", selectedCategory);
        data.put("note", note);
        data.put("spentOn", new Timestamp(new Date(spentOnMillis)));
        if (autoCaptured) {
            // Keep the wallet link intact while editing and store the
            // user's choice about counting this row in spending totals.
            data.put("source", autoSource);
            if (autoSourceId != null && !autoSourceId.isEmpty()) {
                data.put("sourceId", autoSourceId);
            }
            data.put("excluded", !cbCountInTotals.isChecked());
        }

        com.google.android.material.button.MaterialButton save =
                findViewById(R.id.btnSaveExpense);
        save.setEnabled(false);

        if (expenseId == null) {
            data.put("createdAt", FieldValue.serverTimestamp());
            db.collection("expenses").add(data)
                    .addOnSuccessListener(ref -> onSaved("Expense added", save))
                    .addOnFailureListener(e -> onFailed(e, save));
        } else {
            db.collection("expenses").document(expenseId).update(data)
                    .addOnSuccessListener(unused ->
                            onSaved("Expense updated", save))
                    .addOnFailureListener(e -> onFailed(e, save));
        }
    }

    private void onSaved(String message,
                         com.google.android.material.button.MaterialButton save) {
        if (mAuth.getCurrentUser() != null) {
            SpendingMonitor.checkForUser(this,
                    mAuth.getCurrentUser().getUid());
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        finish();
    }

    private void onFailed(Exception e,
                          com.google.android.material.button.MaterialButton save) {
        saving = false;
        save.setEnabled(true);
        Toast.makeText(this, "Could not save: " + e.getMessage(),
                Toast.LENGTH_LONG).show();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Delete expense?")
                .setMessage("This removes it from your spending history.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> delete())
                .show();
    }

    private void delete() {
        if (expenseId == null) {
            return;
        }
        db.collection("expenses").document(expenseId).delete()
                .addOnSuccessListener(unused -> {
                    // Return the saved values so the list can offer Undo
                    // without a second read of the deleted document.
                    Intent result = new Intent();
                    result.putExtras(getIntent());
                    result.putExtra(EXTRA_DELETED, true);
                    setResult(RESULT_OK, result);
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Could not delete: " + e.getMessage(),
                        Toast.LENGTH_LONG).show());
    }
}
