package com.example.myfinance.data;

import androidx.room.Entity;
import androidx.room.PrimaryKey;
import java.util.Date;
import java.util.Locale;
import java.text.SimpleDateFormat;

@Entity(tableName = "transactions")
public class Transaction {

    @PrimaryKey(autoGenerate = true)
    private long id;

    private double amount;
    private String category;
    private TransactionType type;
    private long date;
    private String note;

    public Transaction() {
        this.amount = 0;
        this.category = "";
        this.type = TransactionType.EXPENSE;
        this.date = System.currentTimeMillis();
        this.note = "";
    }

    public Transaction(double amount, String category, TransactionType type, String note) {
        this.amount = amount;
        this.category = category;
        this.type = type;
        this.date = System.currentTimeMillis();
        this.note = note != null ? note : "";
    }

    public long getId() { return id; }
    public double getAmount() { return amount; }
    public String getCategory() { return category; }
    public TransactionType getType() { return type; }
    public long getDate() { return date; }
    public String getNote() { return note; }

    // Сеттеры
    public void setId(long id) { this.id = id; }
    public void setAmount(double amount) { this.amount = amount; }
    public void setCategory(String category) { this.category = category; }
    public void setType(TransactionType type) { this.type = type; }
    public void setDate(long date) { this.date = date; }
    public void setNote(String note) { this.note = note; }

    public String getFormattedDate() {
        return getFormattedDateFormatter().format(new Date(date));
    }

    private static SimpleDateFormat getFormattedDateFormatter() {

        return FORMATTER.get();
    }

    private static final ThreadLocal<SimpleDateFormat> FORMATTER = ThreadLocal.withInitial(() ->
            new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
    );
}