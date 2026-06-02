package com.example.myfinance;

import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.SimpleItemAnimator;
import com.example.myfinance.util.CurrencyConverter;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GoalsActivity extends AppCompatActivity {
    private SharedPreferences prefs;
    private TextInputEditText etGoalName;
    private TextInputEditText etGoalAmount;
    private TextInputEditText etGoalSaved;
    private TextView tvGoalDeadline;
    private TextView tvGoalsEmpty;
    private RecyclerView rvGoals;
    private GoalsAdapter goalsAdapter;
    private long goalDeadlineMillis = -1L;
    private String currencyCode = "RUB";
    private final List<GoalItem> goals = new ArrayList<>();
    private Long editingGoalId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_goals);
        prefs = getSharedPreferences("theme_pref", MODE_PRIVATE);
        currencyCode = CurrencyConverter.normalizeCode(prefs.getString("currency_code", "RUB"));
        initViews();
        setupToolbar();
        loadGoals();
    }

    private void initViews() {
        etGoalName = findViewById(R.id.etGoalName);
        etGoalAmount = findViewById(R.id.etGoalAmount);
        etGoalSaved = findViewById(R.id.etGoalSaved);
        tvGoalDeadline = findViewById(R.id.tvGoalDeadline);
        tvGoalsEmpty = findViewById(R.id.tvGoalsEmpty);
        rvGoals = findViewById(R.id.rvGoals);
        MaterialButton btnPickGoalDate = findViewById(R.id.btnPickGoalDate);
        MaterialButton btnSaveGoal = findViewById(R.id.btnSaveGoal);
        btnPickGoalDate.setOnClickListener(v -> pickDeadline());
        btnSaveGoal.setOnClickListener(v -> saveGoal());
        rvGoals.setLayoutManager(new LinearLayoutManager(this));
        goalsAdapter = new GoalsAdapter();
        rvGoals.setAdapter(goalsAdapter);
        rvGoals.setHasFixedSize(true);
        if (rvGoals.getItemAnimator() instanceof SimpleItemAnimator) {
            ((SimpleItemAnimator) rvGoals.getItemAnimator()).setSupportsChangeAnimations(false);
        }
    }

    private void setupToolbar() {
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> {
            finish();
            overridePendingTransition(0, 0);
        });
    }

    private void pickDeadline() {
        Calendar c = Calendar.getInstance();
        if (goalDeadlineMillis > 0) c.setTimeInMillis(goalDeadlineMillis);
        DatePickerDialog dialog = new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    Calendar picked = Calendar.getInstance();
                    picked.set(year, month, dayOfMonth, 23, 59, 59);
                    goalDeadlineMillis = picked.getTimeInMillis();
                    tvGoalDeadline.setText("Срок: " + new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(goalDeadlineMillis)));
                    goalsAdapter.notifyDataSetChanged();
                },
                c.get(Calendar.YEAR),
                c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH)
        );
        dialog.show();
    }

    private void saveGoal() {
        String name = etGoalName.getText() != null ? etGoalName.getText().toString().trim() : "";
        String amountText = etGoalAmount.getText() != null ? etGoalAmount.getText().toString().trim() : "";
        String savedText = etGoalSaved.getText() != null ? etGoalSaved.getText().toString().trim() : "";
        if (name.isEmpty()) {
            Toast.makeText(this, "Введите название цели", Toast.LENGTH_SHORT).show();
            return;
        }
        if (amountText.isEmpty()) {
            Toast.makeText(this, "Введите сумму цели", Toast.LENGTH_SHORT).show();
            return;
        }
        if (goalDeadlineMillis <= 0) {
            Toast.makeText(this, "Выберите срок цели", Toast.LENGTH_SHORT).show();
            return;
        }
        double targetRub;
        double savedRub;
        try {
            double targetLocal = Double.parseDouble(amountText.replace(",", "."));
            double savedLocal = savedText.isEmpty() ? 0.0 : Double.parseDouble(savedText.replace(",", "."));
            targetRub = CurrencyConverter.convertToRub(targetLocal, currencyCode);
            savedRub = CurrencyConverter.convertToRub(Math.max(0, savedLocal), currencyCode);
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Введите корректные суммы", Toast.LENGTH_SHORT).show();
            return;
        }
        if (targetRub <= 0) {
            Toast.makeText(this, "Сумма цели должна быть больше 0", Toast.LENGTH_SHORT).show();
            return;
        }
        savedRub = Math.min(savedRub, targetRub);

        long id = editingGoalId != null ? editingGoalId : System.currentTimeMillis();
        boolean updated = false;
        for (int i = 0; i < goals.size(); i++) {
            if (goals.get(i).id == id) {
                goals.set(i, new GoalItem(id, name, targetRub, savedRub, goalDeadlineMillis));
                updated = true;
                break;
            }
        }
        if (!updated) goals.add(0, new GoalItem(id, name, targetRub, savedRub, goalDeadlineMillis));
        saveGoals();
        clearGoalForm();
        goalsAdapter.notifyDataSetChanged();
        updateEmptyState();
        Toast.makeText(this, "Цель сохранена", Toast.LENGTH_SHORT).show();
    }

    private void loadGoals() {
        goals.clear();
        String json = prefs.getString("goals_json", "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;
                goals.add(new GoalItem(
                        obj.optLong("id", System.currentTimeMillis() + i),
                        obj.optString("name", ""),
                        obj.optDouble("targetRub", 0.0),
                        obj.optDouble("savedRub", 0.0),
                        obj.optLong("deadline", -1L)
                ));
            }
        } catch (Exception ignored) {
        }
        goalsAdapter.notifyDataSetChanged();
        updateEmptyState();
    }

    private void saveGoals() {
        JSONArray arr = new JSONArray();
        for (GoalItem g : goals) {
            JSONObject obj = new JSONObject();
            try {
                obj.put("id", g.id);
                obj.put("name", g.name);
                obj.put("targetRub", g.targetRub);
                obj.put("savedRub", g.savedRub);
                obj.put("deadline", g.deadlineMillis);
                arr.put(obj);
            } catch (Exception ignored) {
            }
        }
        prefs.edit().putString("goals_json", arr.toString()).apply();
    }

    private void updateEmptyState() {
        if (tvGoalsEmpty == null) return;
        tvGoalsEmpty.setVisibility(goals.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void clearGoalForm() {
        editingGoalId = null;
        etGoalName.setText("");
        etGoalAmount.setText("");
        etGoalSaved.setText("");
        goalDeadlineMillis = -1L;
        tvGoalDeadline.setText("Срок: не выбран");
    }

    private double getNeedPerMonthRub(GoalItem goal) {
        double remaining = Math.max(0, goal.targetRub - goal.savedRub);
        long now = System.currentTimeMillis();
        if (goal.deadlineMillis <= now) return remaining;
        long daysLeft = Math.max(1L, (goal.deadlineMillis - now) / (24L * 60L * 60L * 1000L));
        long monthsLeft = Math.max(1L, (long) Math.ceil(daysLeft / 30.0));
        return remaining / monthsLeft;
    }

    private void showGoalDialog(GoalItem goal) {
        if (goal == null) return;
        NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
        double needMonthRub = getNeedPerMonthRub(goal);
        double remainingRub = Math.max(0, goal.targetRub - goal.savedRub);
        String deadline = goal.deadlineMillis > 0
                ? new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(goal.deadlineMillis))
                : "--.--.----";
        String message = goal.name + "\n" +
                "Цель: " + nf.format(CurrencyConverter.convertRubTo(goal.targetRub, currencyCode)) + "\n" +
                "Отложено: " + nf.format(CurrencyConverter.convertRubTo(goal.savedRub, currencyCode)) + "\n" +
                "Осталось: " + nf.format(CurrencyConverter.convertRubTo(remainingRub, currencyCode)) + "\n" +
                "Срок: " + deadline + "\n" +
                "Нужно откладывать: " + nf.format(CurrencyConverter.convertRubTo(needMonthRub, currencyCode)) + " / мес";

        new MaterialAlertDialogBuilder(this)
                .setTitle("Цель")
                .setMessage(message)
                .setPositiveButton("Редактировать", (d, w) -> {
                    editingGoalId = goal.id;
                    goalDeadlineMillis = goal.deadlineMillis;
                    etGoalName.setText(goal.name);
                    etGoalAmount.setText(String.format(Locale.getDefault(), "%.2f", CurrencyConverter.convertRubTo(goal.targetRub, currencyCode)));
                    etGoalSaved.setText(String.format(Locale.getDefault(), "%.2f", CurrencyConverter.convertRubTo(goal.savedRub, currencyCode)));
                    if (goalDeadlineMillis > 0) {
                        tvGoalDeadline.setText("Срок: " + new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(goalDeadlineMillis)));
                    }
                })
                .setNeutralButton("Удалить", (d, w) -> {
                    for (int i = 0; i < goals.size(); i++) {
                        if (goals.get(i).id == goal.id) {
                            goals.remove(i);
                            break;
                        }
                    }
                    saveGoals();
                    goalsAdapter.notifyDataSetChanged();
                    updateEmptyState();
                })
                .setNegativeButton("Закрыть", null)
                .show();
    }

    private static class GoalItem {
        long id;
        String name;
        double targetRub;
        double savedRub;
        long deadlineMillis;

        GoalItem(long id, String name, double targetRub, double savedRub, long deadlineMillis) {
            this.id = id;
            this.name = name;
            this.targetRub = targetRub;
            this.savedRub = savedRub;
            this.deadlineMillis = deadlineMillis;
        }
    }

    private class GoalsAdapter extends RecyclerView.Adapter<GoalsAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_goal, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            GoalItem goal = goals.get(position);
            NumberFormat nf = CurrencyConverter.getCurrencyFormatter(currencyCode);
            holder.tvTitle.setText(goal.name);
            holder.tvTarget.setText("Цель: " + nf.format(CurrencyConverter.convertRubTo(goal.targetRub, currencyCode)));
            holder.tvSaved.setText("Отложено: " + nf.format(CurrencyConverter.convertRubTo(goal.savedRub, currencyCode)));
            String date = goal.deadlineMillis > 0
                    ? new SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(new Date(goal.deadlineMillis))
                    : "--.--.----";
            holder.tvDeadline.setText("Срок: " + date);
            double needMonthRub = getNeedPerMonthRub(goal);
            holder.tvNeedMonth.setText("Нужно откладывать: " +
                    nf.format(CurrencyConverter.convertRubTo(needMonthRub, currencyCode)) + " / мес");
            holder.itemView.setOnClickListener(v -> showGoalDialog(goal));
            holder.btnAddToGoal.setOnClickListener(v -> showAddToGoalDialog(goal));
        }

        @Override
        public int getItemCount() {
            return goals.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView tvTitle;
            TextView tvTarget;
            TextView tvSaved;
            TextView tvDeadline;
            TextView tvNeedMonth;
            MaterialButton btnAddToGoal;
            ViewHolder(@NonNull View itemView) {
                super(itemView);
                tvTitle = itemView.findViewById(R.id.tvGoalTitle);
                tvTarget = itemView.findViewById(R.id.tvGoalTarget);
                tvSaved = itemView.findViewById(R.id.tvGoalSaved);
                tvDeadline = itemView.findViewById(R.id.tvGoalDeadlineItem);
                tvNeedMonth = itemView.findViewById(R.id.tvGoalNeedPerMonth);
                btnAddToGoal = itemView.findViewById(R.id.btnAddToGoal);
            }
        }
    }

    private void showAddToGoalDialog(GoalItem goal) {
        if (goal == null) return;
        final TextInputEditText etAdd = new TextInputEditText(this);
        etAdd.setHint("Сумма пополнения");
        etAdd.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new MaterialAlertDialogBuilder(this)
                .setTitle("Добавить сумму в цель")
                .setView(etAdd)
                .setPositiveButton("Добавить", (d, w) -> {
                    String txt = etAdd.getText() != null ? etAdd.getText().toString().trim() : "";
                    if (txt.isEmpty()) return;
                    try {
                        double local = Double.parseDouble(txt.replace(",", "."));
                        if (local <= 0) return;
                        double addRub = CurrencyConverter.convertToRub(local, currencyCode);
                        goal.savedRub = Math.min(goal.targetRub, goal.savedRub + addRub);
                        saveGoals();
                        goalsAdapter.notifyDataSetChanged();
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }
}
