package com.example.myfinance.data;

public class CategoryInfo {
    private String name;
    private int color;
    private int iconResId;

    public CategoryInfo(String name, int color, int iconResId) {
        this.name = name;
        this.color = color;
        this.iconResId = iconResId;
    }

    public String getName() {
        return name;
    }

    public int getColor() {
        return color;
    }

    public int getIconResId() {
        return iconResId;
    }

    public void setIconResId(int iconResId) {
        this.iconResId = iconResId;
    }
}