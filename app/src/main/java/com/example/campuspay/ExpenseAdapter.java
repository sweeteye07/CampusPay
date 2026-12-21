package com.example.campuspay;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** One row per logged expense. */
public class ExpenseAdapter
        extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    public interface OnExpenseClick {
        void onClick(Expense expense);
    }

    private final List<Expense> items = new ArrayList<>();
    private final OnExpenseClick listener;
    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("d MMM yyyy", Locale.getDefault());

    public ExpenseAdapter(OnExpenseClick listener) {
        this.listener = listener;
    }

    public void setItems(List<Expense> expenses) {
        items.clear();
        if (expenses != null) {
            items.addAll(expenses);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent,
                                                int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder,
                                 int position) {
        Expense expense = items.get(position);
        Context context = holder.itemView.getContext();
        boolean excluded = expense.isExcluded();

        holder.tvTitle.setText(expense.getTitle());
        holder.tvAmount.setText("-" + CreditText.number(expense.getAmount()));
        holder.tvExpenseUnit.setText(CreditText.unit(expense.getAmount()));

        int titleFlags = holder.tvTitle.getPaintFlags();
        if (excluded) {
            titleFlags |= Paint.STRIKE_THRU_TEXT_FLAG;
        } else {
            titleFlags &= ~Paint.STRIKE_THRU_TEXT_FLAG;
        }
        holder.tvTitle.setPaintFlags(titleFlags);
        holder.tvTitle.setTextColor(ContextCompat.getColor(context,
                excluded ? R.color.text_secondary : R.color.text_primary));
        holder.tvAmount.setTextColor(ContextCompat.getColor(context,
                excluded ? R.color.text_secondary : R.color.danger));
        holder.itemView.setAlpha(excluded ? 0.68f : 1f);

        StringBuilder meta = new StringBuilder();
        if (excluded) {
            meta.append("Not counted · ");
        }
        String sourceLabel = Expense.sourceLabelOf(expense.getSource());
        if (!sourceLabel.isEmpty()) {
            meta.append(sourceLabel).append(" · ");
        }
        meta.append(ExpenseCategory.labelOf(expense.getCategory()));
        if (expense.getSpentOn() != null) {
            meta.append(" · ").append(dateFormat.format(
                    new Date(expense.getSpentOnMillis())));
        }
        if (!expense.getNote().isEmpty()) {
            meta.append(" · ").append(expense.getNote());
        }
        holder.tvMeta.setText(meta.toString());
        holder.tvInitial.setText(
                ExpenseCategory.initialOf(expense.getCategory()));
        holder.tvInitial.setImportantForAccessibility(
                View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        StringBuilder spoken = new StringBuilder();
        spoken.append(expense.getTitle()).append(", ")
                .append(ExpenseCategory.labelOf(expense.getCategory()))
                .append(", ").append(CreditText.amount(expense.getAmount()));
        if (excluded) {
            spoken.append(", not counted");
        }
        if (expense.getSpentOn() != null) {
            spoken.append(", ").append(dateFormat.format(
                    new Date(expense.getSpentOnMillis())));
        }
        if (!expense.getNote().isEmpty()) {
            spoken.append(", ").append(expense.getNote());
        }
        holder.itemView.setContentDescription(spoken.toString());

        int color = ExpenseCategory.colorOf(expense.getCategory());
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(withAlpha(color, 32));
        holder.tvInitial.setBackground(circle);
        holder.tvInitial.setTextColor(color);
        holder.tvInitial.setAlpha(excluded ? 0.6f : 1f);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onClick(expense);
            }
        });
    }

    private int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        final TextView tvInitial;
        final TextView tvTitle;
        final TextView tvMeta;
        final TextView tvAmount;
        final TextView tvExpenseUnit;

        ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvInitial = itemView.findViewById(R.id.tvExpenseInitial);
            tvTitle = itemView.findViewById(R.id.tvExpenseTitle);
            tvMeta = itemView.findViewById(R.id.tvExpenseMeta);
            tvAmount = itemView.findViewById(R.id.tvExpenseAmount);
            tvExpenseUnit = itemView.findViewById(R.id.tvExpenseUnit);
        }
    }
}
