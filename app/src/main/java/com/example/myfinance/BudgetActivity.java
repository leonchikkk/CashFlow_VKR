package com.example.myfinance;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import com.example.myfinance.data.*;
import com.example.myfinance.util.CurrencyConverter;
import com.example.myfinance.viewmodel.TransactionViewModel;
import java.text.NumberFormat;
import java.util.*;

public class BudgetActivity extends AppCompatActivity {

    private TransactionViewModel viewModel;
    private EditText etMonthlyBudget;
    private TextView tvMonthlyBudgetLabel;
    private RecyclerView rvCategoryLimits;
    private TextView tvTotalProgress;
    private TextView tvBudgetForecast;
    private ProgressBar progressTotalBudget;
    private CategoryLimitAdapter adapter;
    private SharedPreferences prefs;
    private SharedPreferences themePrefs;

    private List<String> categories = Arrays.asList("Еда", "Транспорт", "Развлечения", "Жилье", "Здоровье", "Одежда", "Образование", "Другое");
    private Map<String, Double> categorySpent = new HashMap<>();

    private boolean isDarkMode;
    private static final String THEME_PREF = "theme_pref";
    private static final String DARK_MODE = "dark_mode";
    private String currencyCode = "RUB";
    private final Set<String> sentAlerts = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_budget);

        // Загружаем настройки темы
        themePrefs = getSharedPreferences(THEME_PREF, MODE_PRIVATE);
        isDarkMode = themePrefs.getBoolean(DARK_MODE, false);

        prefs = getSharedPreferences("budget_prefs", MODE_PRIVATE);
        currencyCode = themePrefs.getString("currency_code", "RUB");
        viewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

        initViews();
        setupToolbar();
        loadBudget();
        observeData();

        // Применяем цвета в зависимости от темы
        applyThemeColors();
    }

    private void applyThemeColors() {
        if (isDarkMode) {
            // Для TextInputLayout background рисуется автоматически, задаём только текст
            etMonthlyBudget.setTextColor(Color.WHITE);
            etMonthlyBudget.setHintTextColor(Color.parseColor("#888888"));

            tvTotalProgress.setTextColor(Color.WHITE);
        } else {
            // Для TextInputLayout background рисуется автоматически, задаём только текст
            etMonthlyBudget.setTextColor(Color.BLACK);
            etMonthlyBudget.setHintTextColor(Color.parseColor("#888888"));

            tvTotalProgress.setTextColor(Color.BLACK);
        }
    }

    private void initViews() {
        etMonthlyBudget = findViewById(R.id.etMonthlyBudget);
        tvMonthlyBudgetLabel = findViewById(R.id.tvMonthlyBudgetLabel);
        rvCategoryLimits = findViewById(R.id.rvCategoryLimits);
        tvTotalProgress = findViewById(R.id.tvTotalProgress);
        tvBudgetForecast = findViewById(R.id.tvBudgetForecast);
        progressTotalBudget = findViewById(R.id.progressTotalBudget);

        Button btnSaveBudget = findViewById(R.id.btnSaveBudget);
        btnSaveBudget.setOnClickListener(v -> saveBudget());

        rvCategoryLimits.setLayoutManager(new LinearLayoutManager(this));
        adapter = new CategoryLimitAdapter();
        rvCategoryLimits.setAdapter(adapter);
        rvCategoryLimits.setHasFixedSize(true);
        if (rvCategoryLimits.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvCategoryLimits.getItemAnimator()).setSupportsChangeAnimations(false);
        }
    }

    private void setupToolbar() {
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            if (isDarkMode) {
                getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_back_white);
            } else {
                getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_back_black);
            }
        }
        toolbar.setNavigationOnClickListener(v -> {
            finish();
            overridePendingTransition(0, 0);
        });
    }

    private void loadBudget() {
        if (prefs != null) {
            double monthlyBudgetRub = prefs.getFloat("monthly_budget", 0);
            double monthlyBudget = CurrencyConverter.convertRubTo(monthlyBudgetRub, currencyCode);
            etMonthlyBudget.setText(monthlyBudget > 0 ? String.format(Locale.getDefault(), "%.2f", monthlyBudget) : "");
        }
        updateBudgetCurrencyLabels();
    }

    private void saveBudget() {
        try {
            String budgetText = etMonthlyBudget.getText().toString();
            if (budgetText.isEmpty()) {
                Toast.makeText(this, "Введите сумму бюджета", Toast.LENGTH_SHORT).show();
                return;
            }

            double monthlyBudgetInSelected = Double.parseDouble(budgetText.replace(",", "."));
            double monthlyBudget = CurrencyConverter.convertToRub(monthlyBudgetInSelected, currencyCode);

            if (prefs != null) {
                SharedPreferences.Editor editor = prefs.edit();
                editor.putFloat("monthly_budget", (float) monthlyBudget);

                if (adapter != null) {
                    Map<String, Double> limits = adapter.getLimits();
                    for (Map.Entry<String, Double> entry : limits.entrySet()) {
                        if (entry.getKey() != null) {
                            editor.putFloat("limit_" + entry.getKey(), (float) entry.getValue().doubleValue());
                        }
                    }
                }

                editor.apply();

                Toast.makeText(this, "Бюджет сохранен", Toast.LENGTH_SHORT).show();
                updateTotalProgress();
                if (adapter != null) {
                    adapter.notifyDataSetChanged();
                }
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Введите корректную сумму", Toast.LENGTH_SHORT).show();
        }
    }

    private void observeData() {
        viewModel.getAllTransactions().observe(this, transactions -> {
            categorySpent.clear();
            if (transactions != null) {
                for (Transaction t : transactions) {
                    if (t.getType() == TransactionType.EXPENSE) {
                        double spent = categorySpent.getOrDefault(t.getCategory(), 0.0);
                        categorySpent.put(t.getCategory(), spent + t.getAmount());
                    }
                }
            }
            if (adapter != null) {
                adapter.updateData(categorySpent);
            }
            checkLimitAlerts();
        });

        viewModel.getTotalExpenses().observe(this, totalExpenses -> updateTotalProgress());
    }

    private void updateTotalProgress() {
        if (prefs == null) return;

        double monthlyBudget = prefs.getFloat("monthly_budget", 0); // хранится в RUB
        Double totalExpensesObj = viewModel.getTotalExpenses().getValue();
        double totalExpenses = totalExpensesObj != null ? totalExpensesObj : 0;

        if (monthlyBudget > 0) {
            int percent = (int) ((totalExpenses / monthlyBudget) * 100);
            percent = Math.min(percent, 100);
            progressTotalBudget.setProgress(percent);
            tvTotalProgress.setText(String.format(Locale.getDefault(), "Общий прогресс бюджета: %d%%", percent));
            updateForecast(monthlyBudget, totalExpenses);

            if (percent >= 100) {
                tvTotalProgress.setTextColor(getColor(android.R.color.holo_red_dark));
            } else if (percent >= 90) {
                tvTotalProgress.setTextColor(getColor(android.R.color.holo_orange_dark));
            } else {
                tvTotalProgress.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
            }
        } else {
            progressTotalBudget.setProgress(0);
            tvTotalProgress.setText("Общий бюджет не установлен");
            tvTotalProgress.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
            if (tvBudgetForecast != null) tvBudgetForecast.setText("Прогноз: установите бюджет на месяц");
        }
    }

    private void updateForecast(double monthlyBudgetRub, double totalExpensesRub) {
        if (tvBudgetForecast == null) return;
        Calendar now = Calendar.getInstance();
        int day = now.get(Calendar.DAY_OF_MONTH);
        int daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH);
        double dailyAvg = day > 0 ? totalExpensesRub / day : 0;
        double forecastRub = dailyAvg * daysInMonth;
        NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
        String forecast = nf.format(CurrencyConverter.convertRubTo(forecastRub, currencyCode));
        if (forecastRub <= monthlyBudgetRub) {
            tvBudgetForecast.setText("План-факт: по прогнозу хватит. Ожидаемые траты: " + forecast);
            tvBudgetForecast.setTextColor(getColor(R.color.green_income));
        } else {
            tvBudgetForecast.setText("План-факт: возможен перерасход. Ожидаемые траты: " + forecast);
            tvBudgetForecast.setTextColor(getColor(R.color.red_expense));
        }
    }

    private void checkLimitAlerts() {
        if (prefs == null || categorySpent == null) return;
        for (String category : categories) {
            double limitRub = prefs.getFloat("limit_" + category, 0f);
            if (limitRub <= 0) continue;
            double spentRub = categorySpent.getOrDefault(category, 0.0);
            double ratio = spentRub / limitRub;
            if (ratio >= 0.5) maybeSendAlert(category, 50);
            if (ratio >= 0.8) maybeSendAlert(category, 80);
        }
    }

    private void maybeSendAlert(String category, int threshold) {
        Calendar c = Calendar.getInstance();
        String key = category + "_" + threshold + "_" + c.get(Calendar.YEAR) + "_" + c.get(Calendar.MONTH);
        if (sentAlerts.contains(key)) return;
        sentAlerts.add(key);
        Toast.makeText(this, "Напоминание: категория " + category + " достигла " + threshold + "% лимита", Toast.LENGTH_LONG).show();
    }

    private class CategoryLimitAdapter extends RecyclerView.Adapter<CategoryLimitAdapter.ViewHolder> {

        private Map<String, Double> spentMap = new HashMap<>();
        private Map<String, Double> limits = new HashMap<>();

        public CategoryLimitAdapter() {
            if (prefs != null) {
                for (String category : categories) {
                    limits.put(category, (double) prefs.getFloat("limit_" + category, 0));
                }
            }
        }

        public Map<String, Double> getLimits() {
            return limits;
        }

        public void updateData(Map<String, Double> spent) {
            this.spentMap = spent;
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_category_limit, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String category = categories.get(position);
            double limitRub = limits.getOrDefault(category, 0.0);
            double spentRub = spentMap.getOrDefault(category, 0.0);

            double limit = CurrencyConverter.convertRubTo(limitRub, currencyCode);
            double spent = CurrencyConverter.convertRubTo(spentRub, currencyCode);

            NumberFormat format = CurrencyConverter.getCurrencyFormatter(currencyCode);

            holder.tvCategoryName.setText(category);
            holder.etLimit.setText(limit > 0 ? String.format(Locale.getDefault(), "%.2f", limit) : "");
            holder.tvSpent.setText(String.format("Потрачено: %s", format.format(spent)));

            // Применяем цвета в зависимости от темы
            if (isDarkMode) {
                holder.tvCategoryName.setTextColor(Color.WHITE);
                holder.tvSpent.setTextColor(Color.parseColor("#CCCCCC"));
                holder.etLimit.setTextColor(Color.WHITE);
                holder.etLimit.setHintTextColor(Color.parseColor("#888888"));
            } else {
                holder.tvCategoryName.setTextColor(Color.BLACK);
                holder.tvSpent.setTextColor(Color.parseColor("#666666"));
                holder.etLimit.setTextColor(Color.BLACK);
                holder.etLimit.setHintTextColor(Color.parseColor("#888888"));
            }

            if (limit > 0) {
                int percent = (int) ((spent / limit) * 100);
                percent = Math.min(percent, 100);
                holder.progressBar.setProgress(percent);
                final double epsilon = 0.0001;
                boolean isExceeded = spentRub > (limitRub + epsilon);
                boolean isReached = Math.abs(spentRub - limitRub) <= epsilon;

                if (isExceeded) {
                    holder.progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(
                            getColor(android.R.color.holo_red_dark)));
                    holder.tvWarning.setText("⚠️ Лимит превышен!");
                    holder.tvWarning.setVisibility(View.VISIBLE);
                    if (isDarkMode) {
                        holder.tvWarning.setTextColor(Color.parseColor("#FF8888"));
                    }
                } else if (isReached) {
                    holder.progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(
                            getColor(android.R.color.holo_orange_dark)));
                    holder.tvWarning.setText("⚠️ Лимит достигнут");
                    holder.tvWarning.setVisibility(View.VISIBLE);
                    if (isDarkMode) {
                        holder.tvWarning.setTextColor(Color.parseColor("#FFAA66"));
                    }
                } else if (percent >= 80) {
                    holder.progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(
                            getColor(android.R.color.holo_orange_dark)));
                    holder.tvWarning.setText("⚠️ Лимит приближается");
                    holder.tvWarning.setVisibility(View.VISIBLE);
                    if (isDarkMode) {
                        holder.tvWarning.setTextColor(Color.parseColor("#FFAA66"));
                    }
                } else {
                    holder.progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(
                            getColor(R.color.primary_green)));
                    holder.tvWarning.setVisibility(View.GONE);
                }
            } else {
                holder.progressBar.setProgress(0);
                holder.tvWarning.setVisibility(View.GONE);
            }

            holder.etLimit.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus) {
                    try {
                        String text = holder.etLimit.getText().toString();
                        if (!text.isEmpty()) {
                            double newLimitInSelected = Double.parseDouble(text.replace(",", "."));
                            double newLimit = CurrencyConverter.convertToRub(newLimitInSelected, currencyCode);
                            limits.put(category, newLimit);
                        }
                    } catch (NumberFormatException e) {
                        // Игнорируем
                    }
                }
            });
        }

        @Override
        public int getItemCount() {
            return categories.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvCategoryName, tvSpent, tvWarning;
            EditText etLimit;
            ProgressBar progressBar;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
                tvSpent = itemView.findViewById(R.id.tvSpent);
                tvWarning = itemView.findViewById(R.id.tvWarning);
                etLimit = itemView.findViewById(R.id.etLimit);
                progressBar = itemView.findViewById(R.id.progressBar);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        String newCurrencyCode = themePrefs.getString("currency_code", "RUB");
        if (newCurrencyCode == null || newCurrencyCode.isEmpty()) newCurrencyCode = "RUB";
        if (!newCurrencyCode.equals(currencyCode)) {
            currencyCode = newCurrencyCode;
            loadBudget();
            if (adapter != null) adapter.notifyDataSetChanged();
            updateTotalProgress();
        } else {
            updateBudgetCurrencyLabels();
        }
    }

    private void updateBudgetCurrencyLabels() {
        if (tvMonthlyBudgetLabel == null) return;
        NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
        String symbol = nf.getCurrency() != null ? nf.getCurrency().getSymbol(Locale.getDefault()) : currencyCode;
        tvMonthlyBudgetLabel.setText("Общий бюджет на месяц (" + symbol + ")");
        etMonthlyBudget.setHint("Введите сумму (" + symbol + ")");
    }
}