package com.example.myfinance.data;

import android.graphics.Color;
import java.util.*;

public class CategoryManager {

    private static final int[] COLOR_PALETTE = {
            Color.parseColor("#FF6B6B"),
            Color.parseColor("#4ECDC4"),
            Color.parseColor("#45B7D1"),
            Color.parseColor("#96CEB4"),
            Color.parseColor("#FFEAA7"),
            Color.parseColor("#DDA0DD"),
            Color.parseColor("#98D8C8"),
            Color.parseColor("#F7D794"),
            Color.parseColor("#E77F67"),
            Color.parseColor("#786FA6"),
            Color.parseColor("#63CDDA"),
            Color.parseColor("#F5CD94"),
            Color.parseColor("#C7CEE6"),
            Color.parseColor("#B5EAD7"),
            Color.parseColor("#FFB7B2"),
            Color.parseColor("#C5E0B4"),
            Color.parseColor("#FFD966"),
            Color.parseColor("#A9D6E5"),
            Color.parseColor("#E6B8A2"),
            Color.parseColor("#B39CD0")
    };

    private static final List<CategoryInfo> DEFAULT_CATEGORIES = new ArrayList<>();

    static {
        DEFAULT_CATEGORIES.add(new CategoryInfo("Еда", COLOR_PALETTE[0], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Транспорт", COLOR_PALETTE[1], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Развлечения", COLOR_PALETTE[2], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Жилье", COLOR_PALETTE[3], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Здоровье", COLOR_PALETTE[4], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Одежда", COLOR_PALETTE[5], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Образование", COLOR_PALETTE[6], 0));
        DEFAULT_CATEGORIES.add(new CategoryInfo("Другое", COLOR_PALETTE[7], 0));
    }

    private List<CategoryInfo> customCategories = new ArrayList<>();
    private static CategoryManager instance;

    private CategoryManager() {}

    public static CategoryManager getInstance() {
        if (instance == null) {
            instance = new CategoryManager();
        }
        return instance;
    }

    public List<CategoryInfo> getAllCategories() {
        List<CategoryInfo> all = new ArrayList<>();
        all.addAll(DEFAULT_CATEGORIES);
        all.addAll(customCategories);
        return all;
    }

    public void addCustomCategory(String name, int iconResId) {
        int color = COLOR_PALETTE[(DEFAULT_CATEGORIES.size() + customCategories.size()) % COLOR_PALETTE.length];
        customCategories.add(new CategoryInfo(name, color, iconResId));
    }

    public void removeCustomCategory(String name) {
        customCategories.removeIf(c -> c.getName().equals(name));
    }

    public void updateCustomCategories(List<String> categories) {
        customCategories.clear();
        for (String category : categories) {
            int color = COLOR_PALETTE[(DEFAULT_CATEGORIES.size() + customCategories.size()) % COLOR_PALETTE.length];
            customCategories.add(new CategoryInfo(category, color, 0));
        }
    }

    public List<CategoryInfo> getCustomCategories() {
        return customCategories;
    }

    public CategoryInfo getCategoryInfo(String name) {
        for (CategoryInfo cat : getAllCategories()) {
            if (cat.getName().equals(name)) {
                return cat;
            }
        }
        return null;
    }

    public int getCategoryColor(String name) {
        CategoryInfo info = getCategoryInfo(name);
        return info != null ? info.getColor() : COLOR_PALETTE[0];
    }

    public int getCategoryIcon(String name) {
        CategoryInfo info = getCategoryInfo(name);
        return info != null ? info.getIconResId() : 0;
    }
}