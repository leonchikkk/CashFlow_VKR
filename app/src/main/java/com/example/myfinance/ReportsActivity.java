package com.example.myfinance;

import android.app.DatePickerDialog;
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
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import com.example.myfinance.data.*;
import com.example.myfinance.viewmodel.TransactionViewModel;
import com.github.mikephil.charting.charts.LineChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.example.myfinance.util.CurrencyConverter;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public class ReportsActivity extends AppCompatActivity {

    private TransactionViewModel viewModel;
    private PieChart pieChartExpenses;
    private LineChart lineChartTrend;
    private RecyclerView rvCategoryList;
    private CategoryListAdapter categoryListAdapter;
    private TextView tvReportIncome, tvReportExpenses, tvReportSavings;
    private TextView tvPeriodComparison;
    private Button btnDay, btnWeek, btnMonth, btnYear;
    private Button btnCustomRange;

    // 0 = день, 1 = неделя, 2 = месяц, 3 = год, -1 = кастомный диапазон
    private static final int PERIOD_CUSTOM = -1;
    private int currentPeriod = 1;

    private long customFromMillis = -1L;
    private long customToMillis = -1L;
    private List<Transaction> allTransactions = new ArrayList<>();
    private final ExecutorService reportsExecutor = Executors.newSingleThreadExecutor();
    private final AtomicLong reportsRequestId = new AtomicLong(0);

    private double currentPieTotalExpenses = 0;
    private TextView tvPieSelectedLabel;
    private TextView tvPieSelectedPercent;

    private SharedPreferences sharedPreferences;
    private static final String THEME_PREF = "theme_pref";
    private static final String DARK_MODE = "dark_mode";

    private boolean isDarkMode;

    private String currencyCode = "RUB";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reports);

        sharedPreferences = getSharedPreferences(THEME_PREF, MODE_PRIVATE);
        isDarkMode = sharedPreferences.getBoolean(DARK_MODE, false);

        viewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

        initViews();
        setupToolbar();
        setupButtons();
        observeData();
    }

    private void initViews() {
        pieChartExpenses = findViewById(R.id.pieChartExpenses);
        lineChartTrend = findViewById(R.id.lineChartTrend);
        rvCategoryList = findViewById(R.id.rvCategoryList);
        tvReportIncome = findViewById(R.id.tvReportIncome);
        tvReportExpenses = findViewById(R.id.tvReportExpenses);
        tvReportSavings = findViewById(R.id.tvReportSavings);
        tvPeriodComparison = findViewById(R.id.tvPeriodComparison);
        btnDay = findViewById(R.id.btnDay);
        btnWeek = findViewById(R.id.btnWeek);
        btnMonth = findViewById(R.id.btnMonth);
        btnYear = findViewById(R.id.btnYear);
        btnCustomRange = findViewById(R.id.btnCustomRange);

        // Цвет текста кнопок
        if (btnDay != null) btnDay.setTextColor(Color.WHITE);
        btnWeek.setTextColor(Color.WHITE);
        btnMonth.setTextColor(Color.WHITE);
        btnYear.setTextColor(Color.WHITE);
        if (btnCustomRange != null) {
            btnCustomRange.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
        }

        // Настройка PieChart
        pieChartExpenses.setUsePercentValues(true);
        pieChartExpenses.getDescription().setEnabled(false);
        pieChartExpenses.setExtraOffsets(5, 10, 5, 5);
        pieChartExpenses.setDragDecelerationFrictionCoef(0.95f);
        pieChartExpenses.setCenterText("Расходы");
        pieChartExpenses.setCenterTextSize(16f);

        // Цвет центрального текста в зависимости от темы
        int centerTextColor = isDarkMode ? Color.WHITE : Color.parseColor("#333333");
        pieChartExpenses.setCenterTextColor(centerTextColor);

        pieChartExpenses.setDrawHoleEnabled(true);
        pieChartExpenses.setHoleRadius(40f);
        pieChartExpenses.setTransparentCircleRadius(45f);
        pieChartExpenses.setNoDataText("Нет данных для отображения");
        pieChartExpenses.setUsePercentValues(false);
        pieChartExpenses.setDrawEntryLabels(false);
        pieChartExpenses.setDrawSliceText(false);

        // Диаграмма статичная
        pieChartExpenses.setRotationEnabled(false);
        pieChartExpenses.setRotationAngle(0f);
        pieChartExpenses.setHighlightPerTapEnabled(true);

        // Проценты рядом с диаграммой
        tvPieSelectedLabel = findViewById(R.id.tvPieSelectedLabel);
        tvPieSelectedPercent = findViewById(R.id.tvPieSelectedPercent);
        if (tvPieSelectedLabel != null) tvPieSelectedLabel.setText("Выбрано");
        if (tvPieSelectedPercent != null) tvPieSelectedPercent.setText("");

        pieChartExpenses.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                if (tvPieSelectedLabel == null || tvPieSelectedPercent == null) return;
                if (currentPieTotalExpenses <= 0) {
                    tvPieSelectedPercent.setText("");
                    tvPieSelectedLabel.setText("Выбрано");
                    return;
                }

                if (!(e instanceof PieEntry)) return;

                PieEntry pieEntry = (PieEntry) e;
                double value = pieEntry.getValue();
                int percent = (int) Math.round((value / currentPieTotalExpenses) * 100d);

                String label = pieEntry.getLabel();
                tvPieSelectedLabel.setText(label != null && !label.isEmpty() ? label : "Выбрано");
                tvPieSelectedPercent.setText(percent + "%");
            }

            @Override
            public void onNothingSelected() {
                if (tvPieSelectedLabel != null) tvPieSelectedLabel.setText("Выбрано");
                if (tvPieSelectedPercent != null) tvPieSelectedPercent.setText("");
            }
        });

        // Отключаем легенду
        Legend legend = pieChartExpenses.getLegend();
        legend.setEnabled(false);

        // Настройка LineChart
        lineChartTrend.getDescription().setEnabled(false);
        lineChartTrend.setTouchEnabled(true);
        lineChartTrend.setDragEnabled(true);
        lineChartTrend.setScaleEnabled(true);
        lineChartTrend.setDrawGridBackground(false);
        lineChartTrend.setNoDataText("Нет данных для отображения");

        // Убираем легенду (пропадет "красный квадратик")
        lineChartTrend.getLegend().setEnabled(false);

        XAxis xAxis = lineChartTrend.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setLabelRotationAngle(45f);
        xAxis.setTextSize(10f);
        xAxis.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);

        lineChartTrend.getAxisLeft().setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
        lineChartTrend.getAxisRight().setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);

        // Настройка RecyclerView для списка категорий
        rvCategoryList.setLayoutManager(new LinearLayoutManager(this));
        categoryListAdapter = new CategoryListAdapter();
        rvCategoryList.setAdapter(categoryListAdapter);
        rvCategoryList.setHasFixedSize(true);
        if (rvCategoryList.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvCategoryList.getItemAnimator()).setSupportsChangeAnimations(false);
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

    private void setupButtons() {
        if (btnDay != null) {
            btnDay.setOnClickListener(v -> {
                currentPeriod = 0;
                updatePeriodButtons();
                updateReports();
            });
        }

        if (btnWeek != null) {
            btnWeek.setOnClickListener(v -> {
                currentPeriod = 1;
                updatePeriodButtons();
                updateReports();
            });
        }

        if (btnMonth != null) {
            btnMonth.setOnClickListener(v -> {
                currentPeriod = 2;
                updatePeriodButtons();
                updateReports();
            });
        }

        if (btnYear != null) {
            btnYear.setOnClickListener(v -> {
                currentPeriod = 3;
                updatePeriodButtons();
                updateReports();
            });
        }

        if (btnCustomRange != null) {
            btnCustomRange.setOnClickListener(v -> showCustomRangePicker());
        }

        updatePeriodButtons();
    }

    private void updatePeriodButtons() {
        int activeColor = getColor(R.color.primary_green);
        int inactiveColor = isDarkMode ? getColor(R.color.dark_card) : getColor(android.R.color.darker_gray);

        boolean isCustom = currentPeriod == PERIOD_CUSTOM;

        if (btnDay != null) {
            btnDay.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    (!isCustom && currentPeriod == 0) ? activeColor : inactiveColor));
        }
        if (btnWeek != null) {
            btnWeek.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    (!isCustom && currentPeriod == 1) ? activeColor : inactiveColor));
        }
        if (btnMonth != null) {
            btnMonth.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    (!isCustom && currentPeriod == 2) ? activeColor : inactiveColor));
        }
        if (btnYear != null) {
            btnYear.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    (!isCustom && currentPeriod == 3) ? activeColor : inactiveColor));
        }

        if (btnCustomRange != null) {
            btnCustomRange.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    isCustom ? activeColor : inactiveColor));
        }
    }

    private void showCustomRangePicker() {
        Calendar start = Calendar.getInstance();
        if (customFromMillis > 0) start.setTimeInMillis(customFromMillis);

        int startY = start.get(Calendar.YEAR);
        int startM = start.get(Calendar.MONTH);
        int startD = start.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog fromDialog = new DatePickerDialog(
                this,
                (view, y, m, d) -> {
                    Calendar pickedFrom = Calendar.getInstance();
                    pickedFrom.set(y, m, d, 0, 0, 0);
                    pickedFrom.set(Calendar.MILLISECOND, 0);
                    customFromMillis = pickedFrom.getTimeInMillis();

                    Calendar end = Calendar.getInstance();
                    if (customToMillis > 0) end.setTimeInMillis(customToMillis);
                    else end.setTimeInMillis(customFromMillis);

                    int endY = end.get(Calendar.YEAR);
                    int endM = end.get(Calendar.MONTH);
                    int endD = end.get(Calendar.DAY_OF_MONTH);

                    DatePickerDialog toDialog = new DatePickerDialog(
                            this,
                            (view2, y2, m2, d2) -> {
                                Calendar pickedTo = Calendar.getInstance();
                                pickedTo.set(y2, m2, d2, 23, 59, 59);
                                pickedTo.set(Calendar.MILLISECOND, 999);
                                customToMillis = pickedTo.getTimeInMillis();

                                if (customToMillis < customFromMillis) {
                                    customToMillis = customFromMillis;
                                }

                                currentPeriod = PERIOD_CUSTOM;
                                updatePeriodButtons();
                                updateReports();
                            },
                            endY,
                            endM,
                            endD
                    );

                    toDialog.show();
                },
                startY,
                startM,
                startD
        );

        fromDialog.show();
    }

    private void observeData() {
        viewModel.getAllTransactions().observe(this, transactions -> {
            if (transactions != null) {
                allTransactions = transactions;
                updateReports();
            }
        });
    }

    private void updateReports() {
        long requestId = reportsRequestId.incrementAndGet();

        // Снапшот, чтобы фоновые вычисления не зависели от обновления LiveData
        final List<Transaction> sourceTransactions = allTransactions;
        final int period = currentPeriod;

        // Валюта для отображения
        final String localCurrencyCode = CurrencyConverter.normalizeCode(
                sharedPreferences.getString("currency_code", "RUB")
        );
        currencyCode = localCurrencyCode;

        final long endDate;
        final long startDate;

        if (period == PERIOD_CUSTOM) {
            startDate = customFromMillis > 0 ? customFromMillis : 0L;
            endDate = customToMillis > 0 ? customToMillis : System.currentTimeMillis();
        } else {
            Calendar cal = Calendar.getInstance();
            endDate = System.currentTimeMillis();
            switch (period) {
                case 0: // день
                    cal.add(Calendar.DAY_OF_MONTH, -1);
                    startDate = cal.getTimeInMillis();
                    break;
                case 1: // неделя
                    cal.add(Calendar.DAY_OF_MONTH, -7);
                    startDate = cal.getTimeInMillis();
                    break;
                case 2: // месяц
                    cal.add(Calendar.MONTH, -1);
                    startDate = cal.getTimeInMillis();
                    break;
                case 3: // год
                    cal.add(Calendar.YEAR, -1);
                    startDate = cal.getTimeInMillis();
                    break;
                default:
                    cal.add(Calendar.MONTH, -1);
                    startDate = cal.getTimeInMillis();
            }
        }

        reportsExecutor.execute(() -> {
            List<Transaction> snapshot = new ArrayList<>(sourceTransactions);
            boolean isYear = period == 3;
            // Для года группируем по месяцам, чтобы:
            // 1) не получать сотни точек
            // 2) не смешивать одинаковые "dd.MM" из разных лет
            SimpleDateFormat periodSdf = new SimpleDateFormat(
                    isYear ? "MM.yyyy" : "dd.MM",
                    Locale.getDefault()
            );

            double income = 0;
            double expenses = 0;
            double previousExpenses = 0;
            Map<String, Double> categoryMap = new LinkedHashMap<>();
            Map<String, Double> periodExpenses = new HashMap<>();
            Map<String, Long> periodKeyEpoch = new HashMap<>();
            long periodLength = Math.max(1L, endDate - startDate + 1L);
            long prevStart = startDate - periodLength;
            long prevEnd = startDate - 1L;

            for (Transaction t : snapshot) {
                long txDate = t.getDate();
                if (txDate < startDate || txDate > endDate) continue;

                if (t.getType() == TransactionType.INCOME) {
                    income += t.getAmount();
                    continue;
                }

                double amount = t.getAmount();
                expenses += amount;
                categoryMap.put(
                        t.getCategory(),
                        categoryMap.getOrDefault(t.getCategory(), 0.0) + amount
                );

                String periodKey = periodSdf.format(new Date(txDate));
                periodExpenses.put(
                        periodKey,
                        periodExpenses.getOrDefault(periodKey, 0.0) + amount
                );

                // Чтобы отсортировать подписи хронологически, а не лексикографически
                Long existingEpoch = periodKeyEpoch.get(periodKey);
                if (existingEpoch == null || txDate < existingEpoch) {
                    periodKeyEpoch.put(periodKey, txDate);
                }
            }

            for (Transaction t : snapshot) {
                long txDate = t.getDate();
                if (txDate < prevStart || txDate > prevEnd) continue;
                if (t.getType() == TransactionType.EXPENSE) {
                    previousExpenses += t.getAmount();
                }
            }

            List<Map.Entry<String, Double>> sortedEntries = new ArrayList<>(categoryMap.entrySet());
            sortedEntries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

            Map<String, Double> sortedCategoryMap = new LinkedHashMap<>();
            for (Map.Entry<String, Double> entry : sortedEntries) {
                sortedCategoryMap.put(entry.getKey(), entry.getValue());
            }

            List<String> categoryNamesForColors = new ArrayList<>(sortedCategoryMap.keySet());
            categoryNamesForColors.sort(String.CASE_INSENSITIVE_ORDER);
            Map<String, Integer> categoryColors = generateDistinctCategoryColors(categoryNamesForColors);

            double savings = income - expenses;
            List<String> sortedPeriodKeys = new ArrayList<>(periodExpenses.keySet());
            sortedPeriodKeys.sort((a, b) -> Long.compare(
                    periodKeyEpoch.getOrDefault(a, 0L),
                    periodKeyEpoch.getOrDefault(b, 0L)
            ));

            final double finalIncome = CurrencyConverter.convertRubTo(income, localCurrencyCode);
            final double finalExpenses = CurrencyConverter.convertRubTo(expenses, localCurrencyCode);
            final double finalSavings = CurrencyConverter.convertRubTo(savings, localCurrencyCode);

            final Map<String, Double> finalSortedCategoryMap = new LinkedHashMap<>();
            for (Map.Entry<String, Double> e : sortedCategoryMap.entrySet()) {
                finalSortedCategoryMap.put(e.getKey(), CurrencyConverter.convertRubTo(e.getValue(), localCurrencyCode));
            }

            final Map<String, Integer> finalCategoryColors = categoryColors;

            final Map<String, Double> finalPeriodExpenses = new HashMap<>();
            for (Map.Entry<String, Double> e : periodExpenses.entrySet()) {
                finalPeriodExpenses.put(e.getKey(), CurrencyConverter.convertRubTo(e.getValue(), localCurrencyCode));
            }
            final List<String> finalSortedPeriodKeys = sortedPeriodKeys;
            final double finalPreviousExpenses = CurrencyConverter.convertRubTo(previousExpenses, localCurrencyCode);

            // Переходим в UI-поток и применяем результат, если задача актуальна
            runOnUiThread(() -> {
                if (reportsRequestId.get() != requestId) return;
                if (isFinishing() || isDestroyed()) return;

                NumberFormat format = CurrencyConverter.getCurrencyFormatter(localCurrencyCode);
                tvReportIncome.setText(format.format(finalIncome));
                tvReportExpenses.setText(format.format(finalExpenses));
                tvReportSavings.setText(format.format(finalSavings));

                // Цвет текста в зависимости от темы
                int textColorPrimary = isDarkMode ? Color.WHITE : Color.BLACK;
                int textColorSecondary = isDarkMode ? Color.parseColor("#CCCCCC") : Color.parseColor("#666666");

                tvReportIncome.setTextColor(getColor(R.color.green_income));
                tvReportExpenses.setTextColor(getColor(R.color.red_expense));

                if (finalSavings >= 0) {
                    tvReportSavings.setTextColor(getColor(R.color.green_income));
                } else {
                    tvReportSavings.setTextColor(getColor(R.color.red_expense));
                }

                updatePieChart(finalSortedCategoryMap, finalExpenses, finalCategoryColors);
                updateCategoryList(finalSortedCategoryMap, finalExpenses, textColorPrimary, textColorSecondary, finalCategoryColors);
                updateLineChart(finalPeriodExpenses, finalSortedPeriodKeys);
                updateComparison(finalExpenses, finalPreviousExpenses, localCurrencyCode);
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        reportsExecutor.shutdownNow();
    }

    private void updatePieChart(Map<String, Double> categoryMap, double totalExpenses, Map<String, Integer> categoryColors) {
        if (totalExpenses == 0) {
            pieChartExpenses.clear();
            pieChartExpenses.setCenterText("Нет данных о расходах");
            pieChartExpenses.invalidate();
            return;
        }

        currentPieTotalExpenses = totalExpenses;

        ArrayList<PieEntry> entries = new ArrayList<>();
        ArrayList<Integer> colors = new ArrayList<>();

        for (Map.Entry<String, Double> entry : categoryMap.entrySet()) {
            float value = entry.getValue().floatValue();
            if (value <= 0f) continue;

            entries.add(new PieEntry(value, entry.getKey()));
            colors.add(categoryColors.getOrDefault(entry.getKey(), Color.GRAY));
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setColors(colors);
        dataSet.setValueTextSize(0f);
        dataSet.setDrawValues(false);
        dataSet.setSliceSpace(2f);
        dataSet.setSelectionShift(5f);
        dataSet.setDrawIcons(false);

        PieData data = new PieData(dataSet);
        pieChartExpenses.setData(data);

        // Устанавливаем цвет центрального круга (дырки)
        // В зависимости от темы: черный в светлой, белый в темной
        int holeColor;
        if (isDarkMode) {
            holeColor = Color.BLACK;  // В темной теме черный круг
        } else {
            holeColor = Color.WHITE;  // В светлой теме белый круг
        }
        pieChartExpenses.setHoleColor(holeColor);

        int centerTextColor = isDarkMode ? Color.WHITE : Color.parseColor("#333333");
        pieChartExpenses.setCenterTextColor(centerTextColor);
        pieChartExpenses.setCenterText("Расходы\n" +
                CurrencyConverter.getCurrencyFormatter(currencyCode).format(totalExpenses));
        pieChartExpenses.setCenterTextSize(14f);
        pieChartExpenses.invalidate();
    }

    private void updateCategoryList(Map<String, Double> categoryMap, double totalExpenses, int textColorPrimary, int textColorSecondary, Map<String, Integer> categoryColors) {
        List<CategoryItem> categoryItems = new ArrayList<>();

        for (Map.Entry<String, Double> entry : categoryMap.entrySet()) {
            int percent = totalExpenses > 0 ? (int) ((entry.getValue() / totalExpenses) * 100) : 0;
            int color = categoryColors.getOrDefault(entry.getKey(), Color.GRAY);

            categoryItems.add(new CategoryItem(
                    entry.getKey(),
                    entry.getValue(),
                    percent,
                    color,
                    textColorPrimary,
                    textColorSecondary
            ));
        }

        categoryListAdapter.updateData(categoryItems);
    }

    private void updateLineChart(Map<String, Double> periodExpenses, List<String> sortedKeys) {
        ArrayList<Entry> entries = new ArrayList<>();
        for (int i = 0; i < sortedKeys.size(); i++) {
            String key = sortedKeys.get(i);
            double total = periodExpenses.getOrDefault(key, 0.0);
            entries.add(new Entry(i, (float) total));
        }

        if (entries.isEmpty()) {
            lineChartTrend.clear();
            lineChartTrend.setNoDataText("Нет данных для отображения");
            lineChartTrend.invalidate();
            return;
        }

        LineDataSet dataSet = new LineDataSet(entries, "");
        dataSet.setColor(getColor(R.color.red_expense));
        dataSet.setValueTextColor(isDarkMode ? Color.WHITE : getColor(R.color.red_expense));
        dataSet.setCircleColor(getColor(R.color.red_expense));
        dataSet.setLineWidth(2f);
        dataSet.setCircleRadius(4f);
        dataSet.setValueTextSize(10f);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(getColor(R.color.red_expense));
        dataSet.setFillAlpha(50);

        LineData lineData = new LineData(dataSet);
        lineChartTrend.setData(lineData);

        XAxis xAxis = lineChartTrend.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(sortedKeys));
        xAxis.setLabelRotationAngle(45f);
        xAxis.setTextSize(10f);
        xAxis.setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);

        lineChartTrend.getAxisLeft().setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
        lineChartTrend.getAxisRight().setTextColor(isDarkMode ? Color.WHITE : Color.BLACK);
        // легенда отключена, но значения текста/цвета задавать не обязательно

        lineChartTrend.invalidate();
    }

    private void updateComparison(double current, double previous, String code) {
        if (tvPeriodComparison == null) return;
        if (previous <= 0) {
            tvPeriodComparison.setText("Недостаточно данных для сравнения с прошлым периодом");
            return;
        }
        double diff = current - previous;
        double pct = (diff / previous) * 100.0;
        NumberFormat nf = CurrencyConverter.getCurrencyFormatter(code);
        String direction = diff >= 0 ? "выше" : "ниже";
        tvPeriodComparison.setText(String.format(
                Locale.getDefault(),
                "Текущий период %s прошлого на %.1f%% (%s)",
                direction,
                Math.abs(pct),
                nf.format(Math.abs(diff))
        ));
        tvPeriodComparison.setTextColor(diff >= 0 ? getColor(R.color.red_expense) : getColor(R.color.green_income));
    }

    private Map<String, Integer> generateDistinctCategoryColors(List<String> categoryNames) {
        Map<String, Integer> result = new HashMap<>();
        Set<Integer> usedColors = new HashSet<>();

        for (String name : categoryNames) {
            int baseHue = Math.abs(name.hashCode()) % 360;
            int hue = baseHue;
            int chosenColor = 0;

            for (int attempt = 0; attempt < 360; attempt++) {
                // Яркие цвета (светлый "вид") без повторов в рамках текущего набора категорий.
                float[] hsv = new float[] { hue, 0.65f, 0.95f };
                chosenColor = Color.HSVToColor(hsv);

                if (!usedColors.contains(chosenColor)) {
                    usedColors.add(chosenColor);
                    break;
                }

                hue = (hue + 37) % 360;
            }

            result.put(name, chosenColor);
        }

        return result;
    }

    private static class CategoryItem {
        String name;
        double amount;
        int percent;
        int color;
        int textColorPrimary;
        int textColorSecondary;

        CategoryItem(String name, double amount, int percent, int color, int textColorPrimary, int textColorSecondary) {
            this.name = name;
            this.amount = amount;
            this.percent = percent;
            this.color = color;
            this.textColorPrimary = textColorPrimary;
            this.textColorSecondary = textColorSecondary;
        }
    }

    private class CategoryListAdapter extends RecyclerView.Adapter<CategoryListAdapter.ViewHolder> {

        private List<CategoryItem> items = new ArrayList<>();

        CategoryListAdapter() {}

        void updateData(List<CategoryItem> newItems) {
            List<CategoryItem> safeNewItems = newItems != null ? newItems : new ArrayList<>();
            final List<CategoryItem> oldList = this.items;
            final List<CategoryItem> newList = safeNewItems;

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
                    CategoryItem oldItem = oldList.get(oldItemPosition);
                    CategoryItem newItem = newList.get(newItemPosition);
                    return oldItem.name != null && oldItem.name.equals(newItem.name);
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    CategoryItem oldItem = oldList.get(oldItemPosition);
                    CategoryItem newItem = newList.get(newItemPosition);

                    if (Double.compare(oldItem.amount, newItem.amount) != 0) return false;
                    if (oldItem.percent != newItem.percent) return false;
                    if (oldItem.color != newItem.color) return false;
                    if (oldItem.textColorPrimary != newItem.textColorPrimary) return false;
                    if (oldItem.textColorSecondary != newItem.textColorSecondary) return false;
                    return true;
                }
            });

            this.items = newList;
            diffResult.dispatchUpdatesTo(this);
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_category_report, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            CategoryItem item = items.get(position);

            NumberFormat format = CurrencyConverter.getCurrencyFormatter(currencyCode);

            holder.tvCategoryName.setText(item.name);
            holder.tvCategoryName.setTextColor(item.textColorPrimary);
            holder.tvCategoryName.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);

            holder.tvCategoryAmount.setText(format.format(item.amount));
            holder.tvCategoryAmount.setTextColor(item.textColorPrimary);

            holder.tvCategoryPercent.setText(item.percent + "%");
            holder.tvCategoryPercent.setTextColor(item.textColorSecondary);

            // Цветной индикатор
            holder.viewColorIndicator.setBackgroundColor(item.color);
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            View viewColorIndicator;
            TextView tvCategoryName;
            TextView tvCategoryAmount;
            TextView tvCategoryPercent;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                viewColorIndicator = itemView.findViewById(R.id.viewColorIndicator);
                tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
                tvCategoryAmount = itemView.findViewById(R.id.tvCategoryAmount);
                tvCategoryPercent = itemView.findViewById(R.id.tvCategoryPercent);
            }
        }
    }

}