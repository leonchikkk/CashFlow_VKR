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
import androidx.appcompat.app.AppCompatDelegate;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import com.example.myfinance.data.CategoryInfo;
import com.example.myfinance.data.CategoryManager;
import com.example.myfinance.reminders.ReminderModel;
import com.example.myfinance.reminders.ReminderRepository;
import com.example.myfinance.util.CurrencyConverter;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.button.MaterialButton;
import android.app.DatePickerDialog;
import java.util.*;

public class SettingsActivity extends AppCompatActivity {

    private SharedPreferences sharedPreferences;
    private static final String THEME_PREF = "theme_pref";
    private static final String DARK_MODE = "dark_mode";
    private boolean isDarkMode;

    // Элементы для категорий
    private RecyclerView rvCategories;
    private EditText etNewCategory;
    private Button btnAddCategory;
    private CategoryAdapter categoryAdapter;
    private List<String> customCategories = new ArrayList<>();
    private List<String> defaultCategories = Arrays.asList("Еда", "Транспорт", "Развлечения", "Жилье", "Здоровье", "Одежда", "Образование", "Другое");

    // Элементы для валюты
    private Spinner spinnerCurrency;
    private String[] currencies = {"₽ (Рубль)", "$ (Доллар)", "€ (Евро)", "¥ (Юань)", "₸ (Тенге)"};
    private String[] currencyCodes = {"RUB", "USD", "EUR", "CNY", "KZT"};
    private int lastCurrencyIndex = -1;
    private String currencyCode = "RUB";

    // Элементы для напоминаний (список + форма добавления/редактирования)
    private MaterialButton btnAddReminder;
    private MaterialButton btnSaveReminder;
    private MaterialButton btnCancelReminder;
    private View reminderFormContainer;

    private RecyclerView rvReminders;
    private TextView tvRemindersEmpty;

    private Spinner spinnerReminderCategory;
    private TextInputEditText etReminderAmount;
    private TextInputEditText etReminderNote;

    private Button btnPickTimeReminder;
    private Button btnPickDateReminder;
    private TextView tvReminderTime;
    private TextView tvReminderDate;
    private TextInputEditText etQuickTag;
    private MaterialButton btnAddQuickTag;
    private ChipGroup chipGroupQuickTagsSettings;
    private final Set<String> quickTags = new LinkedHashSet<>();
    private static final String[] DEFAULT_QUICK_TAGS = {"#кафе", "#такси", "#подарок", "#продукты", "#онлайн", "#здоровье"};

    private final List<String> reminderCategoryNames = new ArrayList<>();
    private final List<ReminderModel> reminders = new ArrayList<>();

    private Long editingReminderId = null;
    private long tempReminderDateMillis = -1L;
    private int tempReminderHour = 20;
    private int tempReminderMinute = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        sharedPreferences = getSharedPreferences(THEME_PREF, MODE_PRIVATE);
        isDarkMode = sharedPreferences.getBoolean(DARK_MODE, false);

        initViews();
        setupToolbar();
        // Применяем тему согласно сохраненным настройкам
        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }
        loadCustomCategories();
        loadCurrencySettings();
        loadReminders();
        setupListeners();
        applyThemeColors();
        updateReminderCurrencyLabel();
    }

    private void applyThemeColors() {
        if (isDarkMode) {
            // Темная тема
            btnAddCategory.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary_green)));
            btnAddCategory.setTextColor(Color.WHITE);

            // Серый фон, чтобы блок был заметен на чёрном фоне
            spinnerCurrency.setBackgroundColor(getColor(R.color.dark_card));

            if (tvReminderTime != null) {
                tvReminderTime.setTextColor(getColor(R.color.gray_medium));
            }
            if (tvReminderDate != null) {
                tvReminderDate.setTextColor(getColor(R.color.gray_medium));
            }
        } else {
            // Светлая тема
            btnAddCategory.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(R.color.primary_green)));
            btnAddCategory.setTextColor(Color.WHITE);
            spinnerCurrency.setBackgroundColor(Color.WHITE);

            if (tvReminderTime != null) {
                tvReminderTime.setTextColor(Color.BLACK);
            }
            if (tvReminderDate != null) {
                tvReminderDate.setTextColor(Color.BLACK);
            }
        }
    }

    private void initViews() {
        // Категории
        rvCategories = findViewById(R.id.rvCategories);
        etNewCategory = findViewById(R.id.etNewCategory);
        btnAddCategory = findViewById(R.id.btnAddCategory);

        // Валюта
        spinnerCurrency = findViewById(R.id.spinnerCurrency);

        // Напоминания
        btnAddReminder = findViewById(R.id.btnAddReminder);
        btnSaveReminder = findViewById(R.id.btnSaveReminder);
        btnCancelReminder = findViewById(R.id.btnCancelReminder);
        reminderFormContainer = findViewById(R.id.reminderFormContainer);

        rvReminders = findViewById(R.id.rvReminders);
        tvRemindersEmpty = findViewById(R.id.tvRemindersEmpty);

        spinnerReminderCategory = findViewById(R.id.spinnerReminderCategory);
        etReminderAmount = findViewById(R.id.etReminderAmount);
        etReminderNote = findViewById(R.id.etReminderNote);

        btnPickTimeReminder = findViewById(R.id.btnPickTimeReminder);
        tvReminderTime = findViewById(R.id.tvReminderTime);
        btnPickDateReminder = findViewById(R.id.btnPickDateReminder);
        tvReminderDate = findViewById(R.id.tvReminderDate);
        etQuickTag = findViewById(R.id.etQuickTag);
        btnAddQuickTag = findViewById(R.id.btnAddQuickTag);
        chipGroupQuickTagsSettings = findViewById(R.id.chipGroupQuickTagsSettings);

        // Заполняем spinner категорий для напоминаний
        if (spinnerReminderCategory != null) {
            reminderCategoryNames.clear();
            List<CategoryInfo> reminderCats = CategoryManager.getInstance().getAllCategories();
            for (CategoryInfo ci : reminderCats) {
                if (ci != null && ci.getName() != null) {
                    reminderCategoryNames.add(ci.getName());
                }
            }
            ArrayAdapter<String> adapter = new ArrayAdapter<>(
                    this,
                    android.R.layout.simple_spinner_item,
                    new ArrayList<>(reminderCategoryNames)
            );
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerReminderCategory.setAdapter(adapter);
        }

        // Применяем стили для полей ввода
        if (isDarkMode) {
            etNewCategory.setTextColor(getColor(R.color.gray_medium));
            etNewCategory.setHintTextColor(getColor(R.color.gray_dark));
        } else {
            etNewCategory.setTextColor(Color.BLACK);
            etNewCategory.setHintTextColor(Color.parseColor("#888888"));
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

    // ==================== КАТЕГОРИИ ====================
    private void loadCustomCategories() {
        Set<String> savedCategories = sharedPreferences.getStringSet("custom_categories", new HashSet<>());
        customCategories.clear();
        customCategories.addAll(savedCategories);
        setupCategoryList();
    }

    private void saveCustomCategories() {
        Set<String> set = new HashSet<>(customCategories);
        sharedPreferences.edit().putStringSet("custom_categories", set).apply();
        CategoryManager.getInstance().updateCustomCategories(customCategories);
    }

    private void setupCategoryList() {
        rvCategories.setLayoutManager(new LinearLayoutManager(this));
        categoryAdapter = new CategoryAdapter();
        rvCategories.setAdapter(categoryAdapter);
        rvCategories.setHasFixedSize(true);
        if (rvCategories.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvCategories.getItemAnimator()).setSupportsChangeAnimations(false);
        }
    }

    private void addNewCategory() {
        String newCategory = etNewCategory.getText().toString().trim();

        if (newCategory.isEmpty()) {
            Toast.makeText(this, "Введите название категории", Toast.LENGTH_SHORT).show();
            return;
        }

        if (defaultCategories.contains(newCategory) || customCategories.contains(newCategory)) {
            Toast.makeText(this, "Такая категория уже существует", Toast.LENGTH_SHORT).show();
            return;
        }

        customCategories.add(newCategory);
        saveCustomCategories();
        categoryAdapter.notifyDataSetChanged();
        etNewCategory.setText("");
        Toast.makeText(this, "Категория \"" + newCategory + "\" добавлена", Toast.LENGTH_SHORT).show();
    }

    private void deleteCategory(String category, int position) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Удаление категории")
                .setMessage("Вы уверены, что хотите удалить категорию \"" + category + "\"?")
                .setPositiveButton("Удалить", (dialog, which) -> {
                    customCategories.remove(category);
                    saveCustomCategories();
                    categoryAdapter.notifyItemRemoved(position);
                    Toast.makeText(this, "Категория удалена", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    // ==================== ВАЛЮТА ====================
    private void loadCurrencySettings() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, currencies);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerCurrency.setAdapter(adapter);

        int currencyIndex = sharedPreferences.getInt("currency_index", 0);
        spinnerCurrency.setSelection(currencyIndex);
        lastCurrencyIndex = currencyIndex;
        currencyCode = sharedPreferences.getString("currency_code", "RUB");

        spinnerCurrency.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                sharedPreferences.edit()
                        .putInt("currency_index", position)
                        .putString("currency_code", currencyCodes[position])
                        .apply();

                // Toast показываем только при реальном ручном изменении пользователем.
                if (position != lastCurrencyIndex) {
                    currencyCode = currencyCodes[position];
                    updateReminderCurrencyLabel();
                    if (remindersAdapter != null) remindersAdapter.notifyDataSetChanged();
                    Toast.makeText(SettingsActivity.this, "Валюта изменена", Toast.LENGTH_SHORT).show();
                    lastCurrencyIndex = position;
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    // ==================== НАПОМИНАНИЯ ====================
    private static final int REMINDERS_MAX = 10;

    private RemindersAdapter remindersAdapter;

    private void loadReminders() {
        reminders.clear();
        reminders.addAll(ReminderRepository.load(this));
        if (remindersAdapter != null) {
            remindersAdapter.setData(reminders);
        }
        updateRemindersEmptyState();
    }

    private void updateRemindersEmptyState() {
        if (tvRemindersEmpty == null) return;
        tvRemindersEmpty.setVisibility(reminders.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void setReminderFormVisible(boolean visible) {
        if (reminderFormContainer == null) return;
        reminderFormContainer.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (btnAddReminder != null) btnAddReminder.setVisibility(visible ? View.GONE : View.VISIBLE);
    }

    private void clearReminderForm() {
        editingReminderId = null;
        tempReminderDateMillis = -1L;
        tempReminderHour = 20;
        tempReminderMinute = 0;

        if (spinnerReminderCategory != null && !reminderCategoryNames.isEmpty()) {
            spinnerReminderCategory.setSelection(0);
        }
        if (etReminderAmount != null) etReminderAmount.setText("");
        if (etReminderNote != null) etReminderNote.setText("");

        updateReminderTimeLabel();
        updateReminderDateLabel();
    }

    private void fillReminderForm(ReminderModel reminder) {
        if (reminder == null) return;
        editingReminderId = reminder.id;
        tempReminderDateMillis = reminder.dateMillis;
        tempReminderHour = reminder.hour;
        tempReminderMinute = reminder.minute;

        if (spinnerReminderCategory != null) {
            int idx = reminderCategoryNames.indexOf(reminder.category);
            if (idx >= 0) spinnerReminderCategory.setSelection(idx);
        }
        if (etReminderAmount != null) {
            double converted = CurrencyConverter.convertRubTo(reminder.amount, currencyCode);
            etReminderAmount.setText(String.format(Locale.getDefault(), "%.2f", converted));
        }
        if (etReminderNote != null) etReminderNote.setText(reminder.note != null ? reminder.note : "");

        updateReminderTimeLabel();
        updateReminderDateLabel();
    }

    private void updateReminderTimeLabel() {
        if (tvReminderTime == null) return;
        String timeString = String.format(Locale.getDefault(), "%02d:%02d", tempReminderHour, tempReminderMinute);
        tvReminderTime.setText("Выбранное время: " + timeString);
    }

    private void updateReminderDateLabel() {
        if (tvReminderDate == null) return;
        if (tempReminderDateMillis <= 0) {
            tvReminderDate.setText("Выбранная дата: --.--.----");
            return;
        }
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        tvReminderDate.setText("Выбранная дата: " + sdf.format(new java.util.Date(tempReminderDateMillis)));
    }

    private void showTimePickerDialog() {
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(tempReminderHour)
                .setMinute(tempReminderMinute)
                .setTitleText("Выберите время")
                .build();

        picker.addOnPositiveButtonClickListener(v -> {
            tempReminderHour = picker.getHour();
            tempReminderMinute = picker.getMinute();
            updateReminderTimeLabel();
        });

        picker.show(getSupportFragmentManager(), "reminder_time_picker");
    }

    private void showDatePickerDialog() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        if (tempReminderDateMillis > 0) cal.setTimeInMillis(tempReminderDateMillis);

        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, y, m, d) -> {
                    java.util.Calendar picked = java.util.Calendar.getInstance();
                    picked.set(y, m, d, 0, 0, 0);
                    picked.set(java.util.Calendar.MILLISECOND, 0);
                    tempReminderDateMillis = picked.getTimeInMillis();
                    updateReminderDateLabel();
                },
                cal.get(java.util.Calendar.YEAR),
                cal.get(java.util.Calendar.MONTH),
                cal.get(java.util.Calendar.DAY_OF_MONTH)
        );

        dialog.show();
    }

    private void saveReminderFromForm() {
        if (reminders.size() >= REMINDERS_MAX && editingReminderId == null) {
            Toast.makeText(this, "Максимум напоминаний: " + REMINDERS_MAX, Toast.LENGTH_SHORT).show();
            return;
        }

        String category = null;
        if (spinnerReminderCategory != null && spinnerReminderCategory.getSelectedItem() != null) {
            category = spinnerReminderCategory.getSelectedItem().toString();
        }
        String amountStr = etReminderAmount != null && etReminderAmount.getText() != null
                ? etReminderAmount.getText().toString().trim()
                : "";
        String note = etReminderNote != null && etReminderNote.getText() != null
                ? etReminderNote.getText().toString().trim()
                : "";

        if (category == null || category.trim().isEmpty()) {
            Toast.makeText(this, "Выберите категорию", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amountStr.isEmpty()) {
            Toast.makeText(this, "Введите сумму", Toast.LENGTH_SHORT).show();
            return;
        }
        if (tempReminderDateMillis <= 0) {
            Toast.makeText(this, "Выберите дату", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountStr.replace(",", "."));
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Сумма некорректна", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amount < 0) amount = 0;
        double amountRub = CurrencyConverter.convertToRub(amount, currencyCode);

        if (editingReminderId == null) {
            long id = System.currentTimeMillis();
            ReminderModel newR = new ReminderModel(id, category, amountRub, tempReminderDateMillis, tempReminderHour, tempReminderMinute, note);
            reminders.add(0, newR);
        } else {
            for (int i = 0; i < reminders.size(); i++) {
                ReminderModel r = reminders.get(i);
                if (r != null && r.id == editingReminderId) {
                    reminders.set(i, new ReminderModel(r.id, category, amountRub, tempReminderDateMillis, tempReminderHour, tempReminderMinute, note));
                    break;
                }
            }
        }

        ReminderRepository.save(this, reminders);
        loadReminders();
        setReminderFormVisible(false);
        clearReminderForm();
    }

    private void deleteReminderById(long id) {
        for (int i = 0; i < reminders.size(); i++) {
            ReminderModel r = reminders.get(i);
            if (r != null && r.id == id) {
                reminders.remove(i);
                break;
            }
        }
        ReminderRepository.save(this, reminders);
        loadReminders();
    }

    private String reminderSummary(ReminderModel r) {
        if (r == null) return "";
        double amountConverted = CurrencyConverter.convertRubTo(r.amount, currencyCode);
        String amountText = CurrencyConverter.getCurrencyFormatter(currencyCode).format(amountConverted);
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
        String date = r.dateMillis > 0 ? sdf.format(new java.util.Date(r.dateMillis)) : "--.--.----";
        String time = String.format(Locale.getDefault(), "%02d:%02d", r.hour, r.minute);
        return r.category + "\n" +
                amountText + "\n" +
                date + " • " + time + "\n" +
                (r.note != null && !r.note.isEmpty() ? ("Заметка: " + r.note) : "Заметка: (нет)");
    }

    private void showReminderItemDialog(ReminderModel r) {
        if (r == null) return;
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Напоминание")
                .setMessage(reminderSummary(r))
                .setPositiveButton("Редактировать", (d, w) -> {
                    fillReminderForm(r);
                    setReminderFormVisible(true);
                })
                .setNeutralButton("Удалить", (d, w) -> {
                    deleteReminderById(r.id);
                })
                .setNegativeButton("Закрыть", null)
                .show();
    }

    private class RemindersAdapter extends RecyclerView.Adapter<RemindersAdapter.ViewHolder> {
        private List<ReminderModel> data = new ArrayList<>();

        void setData(List<ReminderModel> newData) {
            data = newData != null ? newData : new ArrayList<>();
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_reminder, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            ReminderModel r = position < data.size() ? data.get(position) : null;
            if (r == null) return;

            double amountConverted = CurrencyConverter.convertRubTo(r.amount, currencyCode);
            String amountText = CurrencyConverter.getCurrencyFormatter(currencyCode).format(amountConverted);
            String title = r.category + " • " + amountText;
            holder.tvTitle.setText(title);

            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd.MM.yyyy", Locale.getDefault());
            String date = r.dateMillis > 0 ? sdf.format(new java.util.Date(r.dateMillis)) : "--.--.----";
            String time = String.format(Locale.getDefault(), "%02d:%02d", r.hour, r.minute);
            holder.tvDateTime.setText(date + " • " + time);

            String note = r.note != null ? r.note : "";
            holder.tvNote.setText(note.isEmpty() ? "Заметка..." : note);

            holder.itemView.setOnClickListener(v -> showReminderItemDialog(r));
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvDateTime;
            TextView tvNote;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvReminderTitle);
                tvDateTime = itemView.findViewById(R.id.tvReminderDateTime);
                tvNote = itemView.findViewById(R.id.tvReminderNotePreview);
            }
        }
    }

    private void updateReminderCurrencyLabel() {
        if (etReminderAmount == null) return;
        java.text.NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
        String symbol = nf.getCurrency() != null ? nf.getCurrency().getSymbol(Locale.getDefault()) : currencyCode;
        etReminderAmount.setHint("Сумма напоминания (" + symbol + ")");
    }

    @Override
    protected void onResume() {
        super.onResume();
        String newCurrency = sharedPreferences.getString("currency_code", "RUB");
        if (newCurrency == null || newCurrency.isEmpty()) newCurrency = "RUB";
        if (!newCurrency.equals(currencyCode)) {
            currencyCode = newCurrency;
            updateReminderCurrencyLabel();
            if (remindersAdapter != null) remindersAdapter.notifyDataSetChanged();
            if (editingReminderId != null && etReminderAmount != null && etReminderAmount.getText() != null) {
                // Если пользователь редактирует форму - перерисуем сумму из RUB текущего элемента
                for (ReminderModel r : reminders) {
                    if (r != null && r.id == editingReminderId) {
                        fillReminderForm(r);
                        break;
                    }
                }
            }
        }
    }

    // ==================== СЛУШАТЕЛИ ====================
    private void setupListeners() {
        // Категории
        btnAddCategory.setOnClickListener(v -> addNewCategory());

        // Напоминания
        if (rvReminders != null) {
            rvReminders.setLayoutManager(new LinearLayoutManager(this));
            remindersAdapter = new RemindersAdapter();
            rvReminders.setAdapter(remindersAdapter);
            remindersAdapter.setData(reminders);
            rvReminders.setHasFixedSize(true);
            if (rvReminders.getItemAnimator() instanceof SimpleItemAnimator) {
                ((SimpleItemAnimator) rvReminders.getItemAnimator()).setSupportsChangeAnimations(false);
            }
        }

        if (btnAddReminder != null) {
            btnAddReminder.setOnClickListener(v -> {
                clearReminderForm();
                setReminderFormVisible(true);
                tempReminderDateMillis = java.util.Calendar.getInstance().getTimeInMillis();
                updateReminderDateLabel();
            });
        }

        if (btnCancelReminder != null) {
            btnCancelReminder.setOnClickListener(v -> {
                setReminderFormVisible(false);
                clearReminderForm();
            });
        }

        if (btnSaveReminder != null) {
            btnSaveReminder.setOnClickListener(v -> saveReminderFromForm());
        }

        if (btnPickTimeReminder != null) {
            btnPickTimeReminder.setOnClickListener(v -> showTimePickerDialog());
        }
        if (btnPickDateReminder != null) {
            btnPickDateReminder.setOnClickListener(v -> showDatePickerDialog());
        }
        if (btnAddQuickTag != null) {
            btnAddQuickTag.setOnClickListener(v -> addQuickTag());
        }
        loadQuickTags();
    }

    private void loadQuickTags() {
        quickTags.clear();
        Set<String> saved = sharedPreferences.getStringSet("quick_tags", null);
        if (saved != null && !saved.isEmpty()) {
            quickTags.addAll(saved);
        } else {
            quickTags.addAll(Arrays.asList(DEFAULT_QUICK_TAGS));
        }
        renderQuickTags();
    }

    private void addQuickTag() {
        if (etQuickTag == null) return;
        String tag = etQuickTag.getText() != null ? etQuickTag.getText().toString().trim() : "";
        if (tag.isEmpty()) return;
        if (!tag.startsWith("#")) tag = "#" + tag;
        if (quickTags.contains(tag)) {
            Toast.makeText(this, "Тег уже есть", Toast.LENGTH_SHORT).show();
            return;
        }
        quickTags.add(tag);
        saveQuickTags();
        etQuickTag.setText("");
        renderQuickTags();
    }

    private void saveQuickTags() {
        sharedPreferences.edit().putStringSet("quick_tags", new LinkedHashSet<>(quickTags)).apply();
    }

    private void renderQuickTags() {
        if (chipGroupQuickTagsSettings == null) return;
        chipGroupQuickTagsSettings.removeAllViews();
        for (String tag : quickTags) {
            Chip chip = new Chip(this);
            chip.setText(tag);
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                quickTags.remove(tag);
                saveQuickTags();
                renderQuickTags();
            });
            chipGroupQuickTagsSettings.addView(chip);
        }
    }

    // ==================== АДАПТЕР ДЛЯ КАТЕГОРИЙ ====================
    private class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_category_setting, parent, false);

            if (isDarkMode) {
                MaterialCardView cardView = (MaterialCardView) view;
                cardView.setCardBackgroundColor(getColor(R.color.dark_card));
            } else {
                MaterialCardView cardView = (MaterialCardView) view;
                cardView.setCardBackgroundColor(Color.WHITE);
            }

            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String category;
            boolean isDefault;

            if (position < defaultCategories.size()) {
                category = defaultCategories.get(position);
                isDefault = true;
            } else {
                int customIndex = position - defaultCategories.size();
                if (customIndex < customCategories.size()) {
                    category = customCategories.get(customIndex);
                    isDefault = false;
                } else {
                    return;
                }
            }

            holder.tvCategoryName.setText(category);

            if (isDarkMode) {
                holder.tvCategoryName.setTextColor(getColor(R.color.gray_medium));
                if (isDefault) {
                    holder.tvDefaultHint.setTextColor(getColor(R.color.gray_dark));
                }
                holder.btnDelete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        getColor(R.color.red_expense)));
            } else {
                holder.tvCategoryName.setTextColor(Color.BLACK);
                if (isDefault) {
                    holder.tvDefaultHint.setTextColor(Color.parseColor("#666666"));
                }
                holder.btnDelete.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                        getColor(R.color.red_expense)));
            }

            if (isDefault) {
                holder.btnDelete.setVisibility(View.GONE);
                holder.tvDefaultHint.setVisibility(View.VISIBLE);
            } else {
                holder.btnDelete.setVisibility(View.VISIBLE);
                holder.tvDefaultHint.setVisibility(View.GONE);
                final int deletePosition = position - defaultCategories.size();
                holder.btnDelete.setOnClickListener(v -> deleteCategory(category, deletePosition));
            }
        }

        @Override
        public int getItemCount() {
            return defaultCategories.size() + customCategories.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvCategoryName;
            Button btnDelete;
            TextView tvDefaultHint;

            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
                btnDelete = itemView.findViewById(R.id.btnDeleteCategory);
                tvDefaultHint = itemView.findViewById(R.id.tvDefaultHint);
            }
        }
    }
}