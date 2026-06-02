package com.example.myfinance.reminders;

public class ReminderModel {
    public long id;
    public String category;
    public double amount;
    public long dateMillis; // start of day (local time)
    public int hour;
    public int minute;
    public String note;

    public ReminderModel(long id, String category, double amount, long dateMillis, int hour, int minute, String note) {
        this.id = id;
        this.category = category;
        this.amount = amount;
        this.dateMillis = dateMillis;
        this.hour = hour;
        this.minute = minute;
        this.note = note;
    }
}

