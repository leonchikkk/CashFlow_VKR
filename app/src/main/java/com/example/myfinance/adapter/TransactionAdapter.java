package com.example.myfinance.adapter;

import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;
import com.example.myfinance.R;
import com.example.myfinance.data.Transaction;
import com.example.myfinance.data.TransactionType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.example.myfinance.util.CurrencyConverter;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder> {

    private List<Transaction> transactions;
    private final OnItemClickListener listener;
    private final ExecutorService diffExecutor = Executors.newSingleThreadExecutor();
    private final AtomicLong diffRequestId = new AtomicLong(0);

    private String currencyCode = "RUB";
    private final Map<String, NumberFormat> currencyFormatCache = new HashMap<>();

    public interface OnItemClickListener {
        void onItemClick(Transaction transaction);

        // Возвращает true, если событие обработано (чтобы не срабатывало дальше).
        boolean onItemLongClick(Transaction transaction);
    }

    public TransactionAdapter(List<Transaction> transactions, OnItemClickListener listener) {
        this.transactions = transactions != null ? transactions : new ArrayList<>();
        this.listener = listener;
    }

    public void setCurrencyCode(String currencyCode) {
        String normalized = currencyCode != null ? currencyCode : "RUB";
        if (normalized.equals(this.currencyCode)) return;
        this.currencyCode = normalized;
        notifyDataSetChanged();
    }

    private NumberFormat getCurrencyFormat() {
        NumberFormat cached = currencyFormatCache.get(currencyCode);
        if (cached != null) return cached;

        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.getDefault());
        try {
            nf.setCurrency(Currency.getInstance(currencyCode));
        } catch (Exception ignored) {
            // Если код валюты неизвестен — оставляем дефолтную валюту форматтера.
        }

        currencyFormatCache.put(currencyCode, nf);
        return nf;
    }

    @NonNull
    @Override
    public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false);
        return new TransactionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {
        Transaction transaction = transactions.get(position);
        holder.bind(transaction, listener);
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    public void updateTransactions(List<Transaction> newTransactions) {
        final List<Transaction> safeNewTransactions =
                newTransactions != null ? new ArrayList<>(newTransactions) : new ArrayList<>();

        final long requestId = diffRequestId.incrementAndGet();
        final List<Transaction> oldList = this.transactions;
        final List<Transaction> newList = safeNewTransactions;

        diffExecutor.execute(() -> {
            DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldList.size();
                }

                @Override
                public int getNewListSize() {
                    return newList.size();
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    return oldList.get(oldItemPosition).getId() == newList.get(newItemPosition).getId();
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    Transaction oldItem = oldList.get(oldItemPosition);
                    Transaction newItem = newList.get(newItemPosition);

                    if (oldItem.getAmount() != newItem.getAmount()) return false;
                    if (oldItem.getDate() != newItem.getDate()) return false;
                    if (oldItem.getType() != newItem.getType()) return false;
                    if (oldItem.getCategory() != null ? !oldItem.getCategory().equals(newItem.getCategory()) : newItem.getCategory() != null) {
                        return false;
                    }
                    String oldNote = oldItem.getNote();
                    String newNote = newItem.getNote();
                    return oldNote != null ? oldNote.equals(newNote) : newNote == null;
                }
            });

            new Handler(Looper.getMainLooper()).post(() -> {
                if (diffRequestId.get() != requestId) return;
                transactions = newList;
                diffResult.dispatchUpdatesTo(TransactionAdapter.this);
            });
        });
    }

    public void shutdown() {
        diffExecutor.shutdownNow();
    }

    class TransactionViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvCategory;
        private final TextView tvAmount;
        private final TextView tvNote;
        private final TextView tvDate;

        public TransactionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvNote = itemView.findViewById(R.id.tvNote);
            tvDate = itemView.findViewById(R.id.tvDate);
        }

        public void bind(final Transaction transaction, final OnItemClickListener listener) {
            tvCategory.setText(transaction.getCategory());

            String amountText;
            NumberFormat format = getCurrencyFormat();
            double convertedAmount = CurrencyConverter.convertRubTo(transaction.getAmount(), currencyCode);

            if (transaction.getType() == TransactionType.INCOME) {
                amountText = "+" + format.format(convertedAmount);
                tvAmount.setTextColor(tvAmount.getContext().getColor(R.color.green_income));
            } else {
                amountText = "-" + format.format(convertedAmount);
                tvAmount.setTextColor(tvAmount.getContext().getColor(R.color.red_expense));
            }
            tvAmount.setText(amountText);

            if (transaction.getNote() != null && !transaction.getNote().isEmpty()) {
                tvNote.setText(transaction.getNote());
                tvNote.setVisibility(View.VISIBLE);
            } else {
                tvNote.setVisibility(View.GONE);
            }

            tvDate.setText(transaction.getFormattedDate());

            itemView.setOnClickListener(v -> listener.onItemClick(transaction));
            itemView.setOnLongClickListener(v -> listener.onItemLongClick(transaction));
        }
    }
}