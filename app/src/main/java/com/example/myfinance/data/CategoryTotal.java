package com.example.myfinance.data;

import androidx.room.ColumnInfo;

public class CategoryTotal {

    private String category;

    @ColumnInfo(name = "total")
    private double total;

    public CategoryTotal(String category, double total) {
        this.category = category;
        this.total = total;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public double getTotal() { return total; }
    public void setTotal(double total) { this.total = total; }
}