package com.example.myfinance.viewmodel;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.myfinance.data.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TransactionViewModel extends AndroidViewModel {

    private final TransactionDao transactionDao;
    private final LiveData<List<Transaction>> allTransactions;
    private final MutableLiveData<Double> totalIncome = new MutableLiveData<>(0.0);
    private final MutableLiveData<Double> totalExpenses = new MutableLiveData<>(0.0);
    private final MutableLiveData<List<CategoryTotal>> expensesByCategory = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);

    private final ExecutorService executorService = Executors.newSingleThreadExecutor();

    // Статическая переменная для хранения пользовательских категорий
    private static List<String> customCategories = new ArrayList<>();

    // Стандартные категории
    public static final List<String> DEFAULT_CATEGORIES = new ArrayList<>();

    static {
        DEFAULT_CATEGORIES.add("Еда");
        DEFAULT_CATEGORIES.add("Транспорт");
        DEFAULT_CATEGORIES.add("Развлечения");
        DEFAULT_CATEGORIES.add("Жилье");
        DEFAULT_CATEGORIES.add("Здоровье");
        DEFAULT_CATEGORIES.add("Одежда");
        DEFAULT_CATEGORIES.add("Образование");
        DEFAULT_CATEGORIES.add("Другое");
    }

    public static void updateCustomCategories(List<String> categories) {
        customCategories = new ArrayList<>(categories);
    }

    public static List<String> getAllCategories() {
        List<String> allCategories = new ArrayList<>();
        allCategories.addAll(DEFAULT_CATEGORIES);
        allCategories.addAll(customCategories);
        return allCategories;
    }

    public TransactionViewModel(@NonNull Application application) {
        super(application);
        TransactionDatabase database = TransactionDatabase.getDatabase(application);
        transactionDao = database.transactionDao();
        allTransactions = transactionDao.getAllTransactions();

        SharedPreferences prefs = application.getSharedPreferences("theme_pref", Context.MODE_PRIVATE);
        Set<String> savedCategories = prefs.getStringSet("custom_categories", new HashSet<>());
        customCategories.clear();
        customCategories.addAll(savedCategories);

        loadTotals();
        loadCategoryStats();
    }

    public LiveData<List<Transaction>> getAllTransactions() {
        return allTransactions;
    }

    public LiveData<Double> getTotalIncome() {
        return totalIncome;
    }

    public LiveData<Double> getTotalExpenses() {
        return totalExpenses;
    }

    public LiveData<List<CategoryTotal>> getExpensesByCategory() {
        return expensesByCategory;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public void addTransaction(String amountStr, String category, TransactionType type, String note) {
        executorService.execute(() -> {
            isLoading.postValue(true);
            try {
                String cleanAmount = amountStr.replace(",", ".");
                double amountValue = Double.parseDouble(cleanAmount);
                if (amountValue > 0) {
                    Transaction transaction = new Transaction(amountValue, category, type, note);
                    transactionDao.insert(transaction);
                    loadTotalsSync();
                    loadCategoryStatsSync();
                }
            } catch (NumberFormatException e) {
                e.printStackTrace();
            } finally {
                isLoading.postValue(false);
            }
        });
    }

    public void deleteTransaction(Transaction transaction) {
        executorService.execute(() -> {
            transactionDao.delete(transaction);
            loadTotalsSync();
            loadCategoryStatsSync();
        });
    }

    public void updateTransaction(Transaction transaction) {
        if (transaction == null) return;
        executorService.execute(() -> {
            transactionDao.update(transaction);
            loadTotalsSync();
            loadCategoryStatsSync();
        });
    }

    private void loadTotals() {
        executorService.execute(this::loadTotalsSync);
    }

    private void loadTotalsSync() {
        Double income = transactionDao.getTotalIncome();
        Double expenses = transactionDao.getTotalExpenses();

        totalIncome.postValue(income != null ? income : 0.0);
        totalExpenses.postValue(expenses != null ? expenses : 0.0);
    }

    private void loadCategoryStats() {
        executorService.execute(this::loadCategoryStatsSync);
    }

    private void loadCategoryStatsSync() {
        List<CategoryTotal> stats = transactionDao.getExpensesByCategory();
        expensesByCategory.postValue(stats);
    }

    public double getBalance() {
        Double income = totalIncome.getValue();
        Double expenses = totalExpenses.getValue();
        return (income != null ? income : 0.0) - (expenses != null ? expenses : 0.0);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        executorService.shutdown();
    }
}