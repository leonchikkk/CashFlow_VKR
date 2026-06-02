package com.example.myfinance;

import android.content.Intent;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SearchView;
import androidx.lifecycle.ViewModelProvider;
import androidx.core.view.GravityCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import androidx.drawerlayout.widget.DrawerLayout;
import com.example.myfinance.adapter.TransactionAdapter;
import com.example.myfinance.data.*;
import com.example.myfinance.viewmodel.TransactionViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashSet;
import com.example.myfinance.util.CurrencyConverter;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import com.google.android.material.navigation.NavigationView;

public class MainActivity extends AppCompatActivity {

    private TransactionViewModel viewModel;
    private TransactionAdapter transactionAdapter;
    private CategoryStatsAdapter categoryStatsAdapter;

    private TextView tvBalance, tvIncome, tvExpenses;
    private RecyclerView rvTransactions, rvCategoryStats;
    private LinearLayout layoutStats;
    private ProgressBar progressBar;
    private TabLayout tabLayout;
    private MaterialButton btnIncome, btnExpense;

    private SharedPreferences sharedPreferences;
    private static final String THEME_PREF = "theme_pref";
    private static final String DARK_MODE = "dark_mode";
    private boolean isDarkMode;

    private String currencyCode = "RUB";
    private static final String DRAWER_REOPEN_AFTER_THEME_PREF = "drawer_reopen_after_theme";

    private SearchView searchViewTransactions;
    private String currentSearchQuery = "";
    private List<Transaction> allTransactionsForSearch = new ArrayList<>();

    private ChipGroup chipGroupTypeFilters;
    private TransactionType typeFilter = null; // null = все

    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private ImageButton btnOpenDrawer;

    private Switch switchThemeDrawer;

    private final ExecutorService searchExecutor = Executors.newSingleThreadExecutor();
    private final AtomicLong searchRequestId = new AtomicLong(0);

    private static final int FILTER_DEBOUNCE_MS = 180;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingFilterRunnable;

    private long dateFromMillis = -1L;
    private long dateToMillis = -1L;

    private MaterialButton btnFromDate;
    private MaterialButton btnToDate;
    private TextView tvResetDate;

    private final SimpleDateFormat dayMonthFormat = new SimpleDateFormat("dd.MM", Locale.getDefault());
    private static final String[] DEFAULT_QUICK_TAGS = {"#кафе", "#такси", "#подарок", "#продукты", "#онлайн", "#здоровье"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        sharedPreferences = getSharedPreferences(THEME_PREF, MODE_PRIVATE);
        isDarkMode = sharedPreferences.getBoolean(DARK_MODE, false);

        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        applyBrandedToolbarTitle();

        initViews();
        setupViewModel();
        setupRecyclerViews();
        setupListeners();
        setupSearch();
        setupTypeFilters();
        setupDateFilters();
        setupNavigation();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.END)) {
                    closeDrawer();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                    setEnabled(true);
                }
            }
        });

        applyCurrencyFromPrefs();
        observeData();
        showOnboardingIfNeeded();

        if (tabLayout != null) {
            TabLayout.Tab tab0 = tabLayout.getTabAt(0);
            if (tab0 != null) tab0.select();
        }
        applyTabVisibility(0);

        // Если theme-switch был выполнен при открытом drawer — возвращаем его после recreate
        boolean reopenDrawer = sharedPreferences.getBoolean(DRAWER_REOPEN_AFTER_THEME_PREF, false);
        if (reopenDrawer) {
            sharedPreferences.edit().putBoolean(DRAWER_REOPEN_AFTER_THEME_PREF, false).apply();
            if (drawerLayout != null) {
                drawerLayout.post(this::openDrawer);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyCurrencyFromPrefs();
        refreshIncomeExpensesText();
        updateBalance();
        int selectedPos = tabLayout != null ? tabLayout.getSelectedTabPosition() : 0;
        if (selectedPos < 0) selectedPos = 0;
        applyTabVisibility(selectedPos);
        if (selectedPos == 0) {
            updateFilteredTransactions();
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.action_budget) {
            navigateTo(BudgetActivity.class, true);
            return true;
        } else if (id == R.id.action_reports) {
            navigateTo(ReportsActivity.class, true);
            return true;
        } else if (id == R.id.action_goals) {
            navigateTo(GoalsActivity.class, true);
            return true;
        } else if (id == R.id.action_settings) {
            navigateTo(SettingsActivity.class, true);
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void initViews() {
        tvBalance = findViewById(R.id.tvBalance);
        tvIncome = findViewById(R.id.tvIncome);
        tvExpenses = findViewById(R.id.tvExpenses);
        rvTransactions = findViewById(R.id.rvTransactions);
        layoutStats = findViewById(R.id.layoutStats);
        rvCategoryStats = findViewById(R.id.rvCategoryStats);
        progressBar = findViewById(R.id.progressBar);
        tabLayout = findViewById(R.id.tabLayout);
        btnIncome = findViewById(R.id.btnIncome);
        btnExpense = findViewById(R.id.btnExpense);
        searchViewTransactions = findViewById(R.id.searchViewTransactions);
        chipGroupTypeFilters = findViewById(R.id.chipGroupTypeFilters);
        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.navigationView);
        btnOpenDrawer = findViewById(R.id.btnOpenDrawer);

        // Theme switch in drawer header
        if (navigationView != null) {
            try {
                View header = navigationView.getHeaderView(0);
                if (header != null) {
                    switchThemeDrawer = header.findViewById(R.id.switchThemeDrawer);
                }
            } catch (Exception ignored) {
            }
        }

        btnFromDate = findViewById(R.id.btnFromDate);
        btnToDate = findViewById(R.id.btnToDate);
        tvResetDate = findViewById(R.id.tvResetDate);
    }

    private void setupViewModel() {
        viewModel = new ViewModelProvider(this).get(TransactionViewModel.class);
    }

    private void setupRecyclerViews() {
        transactionAdapter = new TransactionAdapter(new ArrayList<>(), new TransactionAdapter.OnItemClickListener() {
            @Override
            public void onItemClick(Transaction transaction) {
                showEditTransactionDialog(transaction);
            }

            @Override
            public boolean onItemLongClick(Transaction transaction) {
                showDeleteDialog(transaction);
                return true;
            }
        });
        rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        rvTransactions.setAdapter(transactionAdapter);
        rvTransactions.setHasFixedSize(true);
        rvTransactions.setItemViewCacheSize(20);
        if (rvTransactions.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvTransactions.getItemAnimator()).setSupportsChangeAnimations(false);
        }

        categoryStatsAdapter = new CategoryStatsAdapter(new ArrayList<>());
        rvCategoryStats.setLayoutManager(new LinearLayoutManager(this));
        rvCategoryStats.setAdapter(categoryStatsAdapter);
        rvCategoryStats.setHasFixedSize(true);
        rvCategoryStats.setItemViewCacheSize(16);
        if (rvCategoryStats.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvCategoryStats.getItemAnimator()).setSupportsChangeAnimations(false);
        }
    }

    private void setupListeners() {
        btnIncome.setOnClickListener(v -> showAddIncomeDialog());
        btnExpense.setOnClickListener(v -> showAddExpenseDialog());
        if (btnOpenDrawer != null) {
            btnOpenDrawer.setOnClickListener(v -> openDrawer());
        }

        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                int pos = tab.getPosition();
                applyTabVisibility(pos);
                if (pos == 0) updateFilteredTransactions();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void observeData() {
        viewModel.getAllTransactions().observe(this, transactions -> {
            if (transactions != null) {
                allTransactionsForSearch = transactions;
                scheduleFilteredUpdate();
            }
        });

        viewModel.getTotalIncome().observe(this, income -> {
            if (income != null) {
                tvIncome.setText(formatCurrency(income));
            }
            updateBalance();
        });

        viewModel.getTotalExpenses().observe(this, expenses -> {
            if (expenses != null) {
                tvExpenses.setText(formatCurrency(expenses));
            }
            updateBalance();
        });

        viewModel.getExpensesByCategory().observe(this, stats -> {
            if (stats != null) {
                categoryStatsAdapter.updateStats(stats);
            }
        });

        viewModel.getIsLoading().observe(this, isLoading -> {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        });
    }

    private void setupSearch() {
        if (searchViewTransactions == null) return;

        searchViewTransactions.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentSearchQuery = query != null ? query : "";
                scheduleFilteredUpdate();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentSearchQuery = newText != null ? newText : "";
                scheduleFilteredUpdate();
                return true;
            }
        });
    }

    private void setupTypeFilters() {
        if (chipGroupTypeFilters == null) return;

        chipGroupTypeFilters.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipFilterIncome) {
                typeFilter = TransactionType.INCOME;
            } else if (checkedId == R.id.chipFilterExpense) {
                typeFilter = TransactionType.EXPENSE;
            } else {
                typeFilter = null; // все
            }
            scheduleFilteredUpdate();
        });
    }

    private void setupDateFilters() {
        if (btnFromDate == null || btnToDate == null || tvResetDate == null) return;

        updateDateButtons();

        btnFromDate.setOnClickListener(v -> showDatePicker(true));
        btnToDate.setOnClickListener(v -> showDatePicker(false));
        tvResetDate.setOnClickListener(v -> {
            dateFromMillis = -1L;
            dateToMillis = -1L;
            updateDateButtons();
            scheduleFilteredUpdate();
        });
    }

    private void updateDateButtons() {
        if (btnFromDate != null) {
            if (dateFromMillis == -1L) {
                btnFromDate.setText("С даты");
            } else {
                btnFromDate.setText("С " + dayMonthFormat.format(new java.util.Date(dateFromMillis)));
            }
        }
        if (btnToDate != null) {
            if (dateToMillis == -1L) {
                btnToDate.setText("По дату");
            } else {
                btnToDate.setText("По " + dayMonthFormat.format(new java.util.Date(dateToMillis)));
            }
        }
    }

    private void showDatePicker(boolean isFrom) {
        Calendar cal = Calendar.getInstance();
        long current = isFrom ? dateFromMillis : dateToMillis;
        if (current != -1L) {
            cal.setTimeInMillis(current);
        }

        int year = cal.get(Calendar.YEAR);
        int month = cal.get(Calendar.MONTH);
        int day = cal.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, y, m, d) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(y, m, d, 0, 0, 0);
                    picked.set(Calendar.MILLISECOND, 0);
                    long start = picked.getTimeInMillis();

                    if (isFrom) {
                        dateFromMillis = start;
                    } else {
                        picked.set(Calendar.HOUR_OF_DAY, 23);
                        picked.set(Calendar.MINUTE, 59);
                        picked.set(Calendar.SECOND, 59);
                        picked.set(Calendar.MILLISECOND, 999);
                        dateToMillis = picked.getTimeInMillis();
                    }

                    if (dateFromMillis != -1L && dateToMillis != -1L && dateFromMillis > dateToMillis) {
                        Calendar end = Calendar.getInstance();
                        end.setTimeInMillis(dateFromMillis);
                        end.set(Calendar.HOUR_OF_DAY, 23);
                        end.set(Calendar.MINUTE, 59);
                        end.set(Calendar.SECOND, 59);
                        end.set(Calendar.MILLISECOND, 999);
                        dateToMillis = end.getTimeInMillis();
                    }

                    updateDateButtons();
                    scheduleFilteredUpdate();
                },
                year,
                month,
                day
        );

        dialog.show();
    }

    private void scheduleFilteredUpdate() {
        if (pendingFilterRunnable != null) {
            mainHandler.removeCallbacks(pendingFilterRunnable);
        }
        pendingFilterRunnable = () -> updateFilteredTransactions();
        mainHandler.postDelayed(pendingFilterRunnable, FILTER_DEBOUNCE_MS);
    }

    private void setupNavigation() {
        if (navigationView == null) return;

        navigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_budget) {
                navigateTo(BudgetActivity.class, true);
            } else if (id == R.id.action_reports) {
                navigateTo(ReportsActivity.class, true);
            } else if (id == R.id.action_goals) {
                navigateTo(GoalsActivity.class, true);
            } else if (id == R.id.action_settings) {
                navigateTo(SettingsActivity.class, true);
            } else {
                return false;
            }
            return true;
        });

        if (switchThemeDrawer != null) {
            switchThemeDrawer.setChecked(isDarkMode);
            switchThemeDrawer.setOnCheckedChangeListener((buttonView, isChecked) -> {
                isDarkMode = isChecked;
                sharedPreferences.edit().putBoolean(DARK_MODE, isChecked).apply();

                if (isChecked) {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                } else {
                    AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                }

                boolean wasOpen = drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.END);
                sharedPreferences.edit().putBoolean(DRAWER_REOPEN_AFTER_THEME_PREF, wasOpen).apply();
                recreate();
            });
        }
    }

    private void openDrawer() {
        if (drawerLayout == null) return;
        if (drawerLayout.isDrawerOpen(GravityCompat.END)) return;
        drawerLayout.openDrawer(GravityCompat.END);
    }

    private void closeDrawer() {
        if (drawerLayout == null) return;
        if (!drawerLayout.isDrawerOpen(GravityCompat.END)) return;
        drawerLayout.closeDrawer(GravityCompat.END);
    }

    /**
     * Отдельные TextView: иначе theme titleTextColor тулбара перекрывает ForegroundColorSpan.
     */
    private void applyBrandedToolbarTitle() {
        ActionBar ab = getSupportActionBar();
        if (ab == null) return;
        ab.setDisplayShowTitleEnabled(false);
        View brand = LayoutInflater.from(this).inflate(R.layout.toolbar_brand_title, null);
        ActionBar.LayoutParams lp = new ActionBar.LayoutParams(
                ActionBar.LayoutParams.WRAP_CONTENT,
                ActionBar.LayoutParams.WRAP_CONTENT,
                Gravity.START | Gravity.CENTER_VERTICAL);
        ab.setCustomView(brand, lp);
        ab.setDisplayShowCustomEnabled(true);
    }

    private void navigateTo(Class<?> targetActivity, boolean closeDrawerFirst) {
        Runnable launch = () -> {
            Intent intent = new Intent(this, targetActivity);
            intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
            startActivity(intent);
            overridePendingTransition(0, 0);
        };
        if (closeDrawerFirst && drawerLayout != null && drawerLayout.isDrawerOpen(GravityCompat.END)) {
            closeDrawer();
            drawerLayout.postDelayed(launch, 90);
        } else {
            launch.run();
        }
    }

    private void updateFilteredTransactions() {
        if (transactionAdapter == null) return;
        if (allTransactionsForSearch == null) allTransactionsForSearch = new ArrayList<>();

        final long requestId = searchRequestId.incrementAndGet();

        final String q = currentSearchQuery != null
                ? currentSearchQuery.trim().toLowerCase(Locale.getDefault())
                : "";
        final TransactionType localTypeFilter = typeFilter;
        final long localDateFrom = dateFromMillis;
        final long localDateTo = dateToMillis;
        final boolean hasDateFrom = localDateFrom != -1L;
        final boolean hasDateTo = localDateTo != -1L;
        final boolean hasTypeFilter = localTypeFilter != null;
        final boolean hasQuery = !q.isEmpty();
        final List<Transaction> snapshot = new ArrayList<>(allTransactionsForSearch);

        searchExecutor.execute(() -> {
            List<Transaction> filtered;

            if (!hasQuery && !hasTypeFilter && !hasDateFrom && !hasDateTo) {
                filtered = snapshot;
            } else {
                filtered = new ArrayList<>();
                for (Transaction t : snapshot) {
                    if (t == null) continue;

                    if (hasTypeFilter && t.getType() != localTypeFilter) continue;

                    long dt = t.getDate();
                    if (hasDateFrom && dt < localDateFrom) continue;
                    if (hasDateTo && dt > localDateTo) continue;

                    if (hasQuery) {
                        String cat = t.getCategory() != null ? t.getCategory().toLowerCase(Locale.getDefault()) : "";
                        String note = t.getNote() != null ? t.getNote().toLowerCase(Locale.getDefault()) : "";
                        if (!(cat.contains(q) || note.contains(q))) continue;
                    }

                    filtered.add(t);
                }
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (searchRequestId.get() != requestId) return;
                if (transactionAdapter == null) return;
                try {
                    transactionAdapter.updateTransactions(filtered);
                } catch (RuntimeException ignored) {
                    // Возможен редкий кейс: адаптер уже остановлен при выходе со страницы.
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (pendingFilterRunnable != null) {
            mainHandler.removeCallbacks(pendingFilterRunnable);
        }
        searchExecutor.shutdownNow();
        if (transactionAdapter != null) {
            transactionAdapter.shutdown();
        }
        if (categoryStatsAdapter != null) {
            categoryStatsAdapter.shutdown();
        }
    }

    private void updateBalance() {
        double balance = viewModel.getBalance();
        tvBalance.setText(formatCurrency(balance));

        int color;
        if (balance > 0) {
            color = getColor(R.color.green_income);
        } else if (balance < 0) {
            color = getColor(R.color.red_expense);
        } else {
            // Нейтральный баланс - используем мягкий серый, чтобы не “кричало”
            color = isDarkMode ? getColor(R.color.gray_medium) : getColor(R.color.gray_dark);
        }
        tvBalance.setTextColor(color);
    }

    private void applyTabVisibility(int tabPosition) {
        boolean isOperationsTab = tabPosition == 0;
        if (rvTransactions != null) {
            rvTransactions.setVisibility(isOperationsTab ? View.VISIBLE : View.GONE);
        }
        if (layoutStats != null) {
            layoutStats.setVisibility(isOperationsTab ? View.GONE : View.VISIBLE);
        }
    }

    private void applyCurrencyFromPrefs() {
        if (sharedPreferences == null) return;
        String newCode = sharedPreferences.getString("currency_code", "RUB");
        if (newCode == null || newCode.trim().isEmpty()) newCode = "RUB";
        if (newCode.equals(currencyCode)) return;
        currencyCode = newCode;

        if (transactionAdapter != null) {
            transactionAdapter.setCurrencyCode(currencyCode);
        }
        if (categoryStatsAdapter != null) {
            categoryStatsAdapter.notifyDataSetChanged();
        }
    }

    private void refreshIncomeExpensesText() {
        if (viewModel == null) return;
        Double income = viewModel.getTotalIncome().getValue();
        Double expenses = viewModel.getTotalExpenses().getValue();
        if (income != null && tvIncome != null) {
            tvIncome.setText(formatCurrency(income));
        }
        if (expenses != null && tvExpenses != null) {
            tvExpenses.setText(formatCurrency(expenses));
        }
    }

    private String formatCurrency(double value) {
        // Храним суммы в RUB, конвертируем для отображения
        double converted = CurrencyConverter.convertRubTo(value, currencyCode);
        NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
        return nf.format(converted);
    }

    private void showAddIncomeDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_income, null);
        TextInputEditText etAmount = dialogView.findViewById(R.id.etAmount);
        TextInputEditText etNote = dialogView.findViewById(R.id.etNote);
        TextView tvError = dialogView.findViewById(R.id.tvError);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Добавить доход")
                .setView(dialogView)
                .setPositiveButton("Сохранить", null)
                .setNegativeButton("Отмена", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setOnClickListener(v -> {
                String amount = etAmount.getText().toString();
                String note = etNote.getText().toString();

                if (amount.isEmpty()) {
                    tvError.setText("Введите сумму");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                try {
                    double amountValue = Double.parseDouble(amount.replace(",", "."));
                    if (amountValue <= 0) {
                        tvError.setText("Сумма должна быть больше 0");
                        tvError.setVisibility(View.VISIBLE);
                        return;
                    }

                    viewModel.addTransaction(amount, "Доход", TransactionType.INCOME, note);
                    dialog.dismiss();

                } catch (NumberFormatException e) {
                    tvError.setText("Введите корректную сумму");
                    tvError.setVisibility(View.VISIBLE);
                }
            });
        });

        dialog.show();
    }

    private void showAddExpenseDialog() {
        showAddExpenseDialogWithPreset(null);
    }

    private void showAddExpenseDialogWithPreset(String presetAmount) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense, null);
        TextInputEditText etAmount = dialogView.findViewById(R.id.etAmount);
        TextInputEditText etNote = dialogView.findViewById(R.id.etNote);
        ChipGroup chipGroup = dialogView.findViewById(R.id.chipGroupCategories);
        ChipGroup chipGroupTags = dialogView.findViewById(R.id.chipGroupTags);
        ChipGroup chipGroupQuickAmounts = dialogView.findViewById(R.id.chipGroupQuickAmounts);
        TextView tvError = dialogView.findViewById(R.id.tvError);
        if (presetAmount != null) etAmount.setText(presetAmount);

        chipGroup.removeAllViews();
        if (chipGroupTags != null) chipGroupTags.removeAllViews();
        if (chipGroupQuickAmounts != null) chipGroupQuickAmounts.removeAllViews();

        List<CategoryInfo> allCategories = CategoryManager.getInstance().getAllCategories();

        for (CategoryInfo category : allCategories) {
            Chip chip = new Chip(this);
            // ChipGroup возвращает selected id только если у дочернего View задан id.
            chip.setId(View.generateViewId());
            chip.setText(category.getName());
            chip.setChipBackgroundColorResource(android.R.color.darker_gray);
            chip.setCheckedIconVisible(false);
            chip.setClickable(true);
            chip.setCheckable(true);
            chip.setChipStrokeWidth(0f);

            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.chip_selected)));
                    chip.setTextColor(getColor(android.R.color.white));
                } else {
                    chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.chip_normal)));
                    chip.setTextColor(getColor(android.R.color.white));
                }
            });

            chipGroup.addView(chip);
        }

        if (chipGroupTags != null) {
            for (String tag : getQuickTags()) {
                Chip chip = new Chip(this);
                chip.setText(tag);
                chip.setCheckable(false);
                chip.setOnClickListener(v -> {
                    String current = etNote.getText() != null ? etNote.getText().toString().trim() : "";
                    if (!current.contains(tag)) {
                        etNote.setText((current + " " + tag).trim());
                        if (etNote.getText() != null) etNote.setSelection(etNote.getText().length());
                    }
                });
                chipGroupTags.addView(chip);
            }
        }
        if (chipGroupQuickAmounts != null) {
            String[] amounts = {"100", "300", "500", "1000"};
            for (String val : amounts) {
                Chip chip = new Chip(this);
                chip.setText(val);
                chip.setCheckable(false);
                chip.setOnClickListener(v -> etAmount.setText(val));
                chipGroupQuickAmounts.addView(chip);
            }
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Добавить расход")
                .setView(dialogView)
                .setPositiveButton("Сохранить", null)
                .setNegativeButton("Отмена", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setOnClickListener(v -> {
                String amount = etAmount.getText().toString();
                String note = etNote.getText().toString();

                int selectedChipId = chipGroup.getCheckedChipId();
                if (selectedChipId == View.NO_ID) {
                    tvError.setText("Выберите категорию");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                if (amount.isEmpty()) {
                    tvError.setText("Введите сумму");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                try {
                    double amountValue = Double.parseDouble(amount.replace(",", "."));
                    if (amountValue <= 0) {
                        tvError.setText("Сумма должна быть больше 0");
                        tvError.setVisibility(View.VISIBLE);
                        return;
                    }

                    Chip selectedChip = dialogView.findViewById(selectedChipId);
                    String category = selectedChip.getText().toString();

                    viewModel.addTransaction(amount, category, TransactionType.EXPENSE, note);
                    dialog.dismiss();

                } catch (NumberFormatException e) {
                    tvError.setText("Введите корректную сумму");
                    tvError.setVisibility(View.VISIBLE);
                }
            });
        });

        dialog.show();
    }

    private void showDeleteDialog(Transaction transaction) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Удаление операции")
                .setMessage("Вы уверены, что хотите удалить эту операцию?")
                .setPositiveButton("Удалить", (dialog, which) -> viewModel.deleteTransaction(transaction))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showEditTransactionDialog(Transaction transaction) {
        if (transaction == null) return;

        if (transaction.getType() == TransactionType.INCOME) {
            showEditIncomeDialog(transaction);
        } else {
            showEditExpenseDialog(transaction);
        }
    }

    private void showEditIncomeDialog(Transaction transaction) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_income, null);
        TextInputEditText etAmount = dialogView.findViewById(R.id.etAmount);
        TextInputEditText etNote = dialogView.findViewById(R.id.etNote);
        TextView tvError = dialogView.findViewById(R.id.tvError);

        tvError.setVisibility(View.GONE);
        etAmount.setText(String.valueOf(transaction.getAmount()));
        etNote.setText(transaction.getNote() != null ? transaction.getNote() : "");

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Редактировать доход")
                .setView(dialogView)
                .setPositiveButton("Сохранить", null)
                .setNeutralButton("Удалить", (d, w) -> viewModel.deleteTransaction(transaction))
                .setNegativeButton("Отмена", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setOnClickListener(v -> {
                String amount = etAmount.getText().toString();
                String note = etNote.getText().toString();

                if (amount.trim().isEmpty()) {
                    tvError.setText("Введите сумму");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                try {
                    double amountValue = Double.parseDouble(amount.replace(",", "."));
                    if (amountValue <= 0) {
                        tvError.setText("Сумма должна быть больше 0");
                        tvError.setVisibility(View.VISIBLE);
                        return;
                    }

                    transaction.setAmount(amountValue);
                    transaction.setCategory("Доход");
                    transaction.setType(TransactionType.INCOME);
                    transaction.setNote(note);
                    viewModel.updateTransaction(transaction);
                    dialog.dismiss();
                } catch (NumberFormatException e) {
                    tvError.setText("Введите корректную сумму");
                    tvError.setVisibility(View.VISIBLE);
                }
            });

            // Красная кнопка удаления
            Button deleteBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (deleteBtn != null) {
                int red = getColor(R.color.red_expense);
                deleteBtn.setTextColor(Color.WHITE);
                // Делаем кнопку “красной” в стиле Material
                try {
                    deleteBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(red));
                    deleteBtn.setBackgroundColor(red);
                    deleteBtn.setAllCaps(false);
                } catch (Exception ignored) {
                }
            }
        });

        dialog.show();
    }

    private void showEditExpenseDialog(Transaction transaction) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_expense_new, null);
        TextInputEditText etAmount = dialogView.findViewById(R.id.etAmount);
        TextInputEditText etNote = dialogView.findViewById(R.id.etNote);
        ChipGroup chipGroup = dialogView.findViewById(R.id.chipGroupCategories);
        ChipGroup chipGroupTags = dialogView.findViewById(R.id.chipGroupTags);
        TextView tvError = dialogView.findViewById(R.id.tvError);

        tvError.setVisibility(View.GONE);
        etAmount.setText(String.valueOf(transaction.getAmount()));
        etNote.setText(transaction.getNote() != null ? transaction.getNote() : "");

        chipGroup.removeAllViews();

        List<CategoryInfo> allCategories = CategoryManager.getInstance().getAllCategories();
        String currentCategory = transaction.getCategory();

        for (CategoryInfo category : allCategories) {
            Chip chip = new Chip(this);
            chip.setId(View.generateViewId());
            chip.setText(category.getName());
            chip.setChipBackgroundColorResource(android.R.color.darker_gray);
            chip.setCheckedIconVisible(false);
            chip.setClickable(true);
            chip.setCheckable(true);
            chip.setChipStrokeWidth(0f);

            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.chip_selected)));
                    chip.setTextColor(getColor(android.R.color.white));
                } else {
                    chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.chip_normal)));
                    chip.setTextColor(getColor(android.R.color.white));
                }
            });

            chipGroup.addView(chip);

            // Предвыбор текущей категории
            if (currentCategory != null && currentCategory.equals(category.getName())) {
                chip.setChecked(true);
            }
        }

        if (chipGroupTags != null) {
            chipGroupTags.removeAllViews();
            for (String tag : getQuickTags()) {
                Chip chip = new Chip(this);
                chip.setText(tag);
                chip.setCheckable(false);
                chip.setOnClickListener(v -> {
                    String current = etNote.getText() != null ? etNote.getText().toString().trim() : "";
                    if (!current.contains(tag)) {
                        etNote.setText((current + " " + tag).trim());
                        if (etNote.getText() != null) etNote.setSelection(etNote.getText().length());
                    }
                });
                chipGroupTags.addView(chip);
            }
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Редактировать или удалить расход")
                .setView(dialogView)
                .setPositiveButton("Сохранить", null)
                .setNeutralButton("Удалить", (d, w) -> viewModel.deleteTransaction(transaction))
                .setNegativeButton("Отмена", null)
                .create();

        dialog.setOnShowListener(dialogInterface -> {
            Button button = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            button.setOnClickListener(v -> {
                String amount = etAmount.getText().toString();
                String note = etNote.getText().toString();

                int selectedChipId = chipGroup.getCheckedChipId();
                if (selectedChipId == View.NO_ID) {
                    tvError.setText("Выберите категорию");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                if (amount.trim().isEmpty()) {
                    tvError.setText("Введите сумму");
                    tvError.setVisibility(View.VISIBLE);
                    return;
                }

                try {
                    double amountValue = Double.parseDouble(amount.replace(",", "."));
                    if (amountValue <= 0) {
                        tvError.setText("Сумма должна быть больше 0");
                        tvError.setVisibility(View.VISIBLE);
                        return;
                    }

                    Chip selectedChip = dialogView.findViewById(selectedChipId);
                    String category = selectedChip.getText().toString();

                    transaction.setAmount(amountValue);
                    transaction.setCategory(category);
                    transaction.setType(TransactionType.EXPENSE);
                    transaction.setNote(note);
                    viewModel.updateTransaction(transaction);
                    dialog.dismiss();
                } catch (NumberFormatException e) {
                    tvError.setText("Введите корректную сумму");
                    tvError.setVisibility(View.VISIBLE);
                }
            });

            // Красная кнопка удаления
            Button deleteBtn = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (deleteBtn != null) {
                int red = getColor(R.color.red_expense);
                deleteBtn.setTextColor(Color.WHITE);
                try {
                    deleteBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(red));
                    deleteBtn.setBackgroundColor(red);
                    deleteBtn.setAllCaps(false);
                } catch (Exception ignored) {
                }
            }
        });

        dialog.show();
    }

    private void showOnboardingIfNeeded() {
        boolean done = sharedPreferences.getBoolean("onboarding_done", false);
        if (done) return;

        final String[] currencyLabels = {"₽ (Рубль)", "$ (Доллар)", "€ (Евро)", "¥ (Юань)", "₸ (Тенге)"};
        final String[] currencyCodes = {"RUB", "USD", "EUR", "CNY", "KZT"};
        final int[] selected = {sharedPreferences.getInt("currency_index", 0)};

        new MaterialAlertDialogBuilder(this)
                .setTitle("Добро пожаловать! Шаг 1/3")
                .setMessage("Выберите основную валюту")
                .setSingleChoiceItems(currencyLabels, selected[0], (d, which) -> selected[0] = which)
                .setPositiveButton("Далее", (d, w) -> {
                    sharedPreferences.edit()
                            .putInt("currency_index", selected[0])
                            .putString("currency_code", currencyCodes[selected[0]])
                            .apply();
                    showOnboardingBudgetStep();
                })
                .setCancelable(false)
                .show();
    }

    private void showOnboardingBudgetStep() {
        final EditText et = new EditText(this);
        et.setHint("Стартовый бюджет на месяц");
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Шаг 2/3")
                .setMessage("Укажите бюджет (можно пропустить)")
                .setView(et)
                .setPositiveButton("Далее", (d, w) -> {
                    String txt = et.getText() != null ? et.getText().toString().trim() : "";
                    if (!txt.isEmpty()) {
                        try {
                            double local = Double.parseDouble(txt.replace(",", "."));
                            String code = sharedPreferences.getString("currency_code", "RUB");
                            double rub = CurrencyConverter.convertToRub(local, code);
                            getSharedPreferences("budget_prefs", MODE_PRIVATE)
                                    .edit()
                                    .putFloat("monthly_budget", (float) rub)
                                    .apply();
                        } catch (Exception ignored) {}
                    }
                    showOnboardingCategoriesStep();
                })
                .setCancelable(false)
                .show();
    }

    private void showOnboardingCategoriesStep() {
        final EditText et = new EditText(this);
        et.setHint("Категории через запятую");
        new MaterialAlertDialogBuilder(this)
                .setTitle("Шаг 3/3")
                .setMessage("Добавьте свои категории (необязательно)")
                .setView(et)
                .setPositiveButton("Готово", (d, w) -> {
                    String txt = et.getText() != null ? et.getText().toString().trim() : "";
                    if (!txt.isEmpty()) {
                        Set<String> set = new LinkedHashSet<>();
                        for (String part : txt.split(",")) {
                            String v = part.trim();
                            if (!v.isEmpty()) set.add(v);
                        }
                        if (!set.isEmpty()) {
                            sharedPreferences.edit().putStringSet("custom_categories", set).apply();
                            CategoryManager.getInstance().updateCustomCategories(new ArrayList<>(set));
                        }
                    }
                    sharedPreferences.edit().putBoolean("onboarding_done", true).apply();
                    Toast.makeText(this, "Настройка завершена", Toast.LENGTH_SHORT).show();
                })
                .setCancelable(false)
                .show();
    }

    private List<String> getQuickTags() {
        Set<String> saved = sharedPreferences.getStringSet("quick_tags", null);
        if (saved == null || saved.isEmpty()) {
            return new ArrayList<>(java.util.Arrays.asList(DEFAULT_QUICK_TAGS));
        }
        return new ArrayList<>(saved);
    }

    // Адаптер для статистики по категориям
    private class CategoryStatsAdapter extends RecyclerView.Adapter<CategoryStatsAdapter.ViewHolder> {

        private List<CategoryTotal> stats;
        private double totalExpenses;
        private final ExecutorService statsDiffExecutor = Executors.newSingleThreadExecutor();
        private final AtomicLong statsRequestId = new AtomicLong(0);

        public CategoryStatsAdapter(List<CategoryTotal> stats) {
            this.stats = stats;
            this.totalExpenses = calculateTotal(stats);
        }

        private double calculateTotal(List<CategoryTotal> stats) {
            double total = 0;
            for (CategoryTotal stat : stats) {
                total += stat.getTotal();
            }
            return total;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_category_stat, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            CategoryTotal stat = stats.get(position);
            holder.bind(stat, totalExpenses);
        }

        @Override
        public int getItemCount() {
            return stats.size();
        }

        public void updateStats(List<CategoryTotal> newStats) {
            List<CategoryTotal> safeNewStats = newStats != null ? newStats : new ArrayList<>();
            final long requestId = statsRequestId.incrementAndGet();
            final List<CategoryTotal> oldList = this.stats;
            final List<CategoryTotal> newList = safeNewStats;

            statsDiffExecutor.execute(() -> {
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
                        CategoryTotal oldItem = oldList.get(oldItemPosition);
                        CategoryTotal newItem = newList.get(newItemPosition);
                        return oldItem.getCategory() != null && oldItem.getCategory().equals(newItem.getCategory());
                    }

                    @Override
                    public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                        CategoryTotal oldItem = oldList.get(oldItemPosition);
                        CategoryTotal newItem = newList.get(newItemPosition);

                        if (oldItem.getCategory() != null ? !oldItem.getCategory().equals(newItem.getCategory()) : newItem.getCategory() != null) {
                            return false;
                        }
                        return Double.compare(oldItem.getTotal(), newItem.getTotal()) == 0;
                    }
                });

                final double newTotalExpenses = calculateTotal(newList);

                MainActivity.this.runOnUiThread(() -> {
                    if (statsRequestId.get() != requestId) return;
                    this.stats = newList;
                    this.totalExpenses = newTotalExpenses;
                    diffResult.dispatchUpdatesTo(CategoryStatsAdapter.this);
                });
            });
        }

        public void shutdown() {
            statsDiffExecutor.shutdownNow();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            private final TextView tvCategoryName;
            private final TextView tvCategoryAmount;
            private final TextView tvCategoryPercent;
            private final ProgressBar progressBar;

            public ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
                tvCategoryAmount = itemView.findViewById(R.id.tvCategoryAmount);
                tvCategoryPercent = itemView.findViewById(R.id.tvCategoryPercent);
                progressBar = itemView.findViewById(R.id.progressBar);
            }

            public void bind(CategoryTotal stat, double total) {
                tvCategoryName.setText(stat.getCategory());
                tvCategoryAmount.setText(formatCurrency(stat.getTotal()));

                int percent = total > 0 ? (int) ((stat.getTotal() / total) * 100) : 0;
                tvCategoryPercent.setText(percent + "%");

                // Цвет текста в зависимости от темы
                if (isDarkMode) {
                    tvCategoryName.setTextColor(getColor(R.color.gray_medium));
                    tvCategoryAmount.setTextColor(getColor(R.color.gray_medium));
                    tvCategoryPercent.setTextColor(getColor(R.color.gray_dark));
                } else {
                    tvCategoryName.setTextColor(Color.BLACK);
                    tvCategoryAmount.setTextColor(Color.BLACK);
                    tvCategoryPercent.setTextColor(getColor(R.color.gray_dark));
                }

                progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(
                        getColor(R.color.primary_green)));
                progressBar.setProgress(percent);
            }
        }
    }
}