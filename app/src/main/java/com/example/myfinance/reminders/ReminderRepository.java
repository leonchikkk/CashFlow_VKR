package com.example.myfinance.reminders;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ReminderRepository {
    private static final String PREFS = "reminders_prefs_v2";
    private static final String KEY_JSON = "reminders_json";

    public static List<ReminderModel> load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_JSON, "[]");
        List<ReminderModel> result = new ArrayList<>();

        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) continue;

                long id = obj.optLong("id", 0L);
                String category = obj.optString("category", "");
                double amount = obj.optDouble("amount", 0.0);
                long dateMillis = obj.optLong("dateMillis", -1L);
                int hour = obj.optInt("hour", 0);
                int minute = obj.optInt("minute", 0);
                String note = obj.optString("note", "");

                if (id == 0L) continue;
                result.add(new ReminderModel(id, category, amount, dateMillis, hour, minute, note));
            }
        } catch (JSONException ignored) {
        }

        return result;
    }

    public static void save(Context context, List<ReminderModel> reminders) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONArray arr = new JSONArray();
        if (reminders != null) {
            for (ReminderModel r : reminders) {
                if (r == null) continue;
                JSONObject obj = new JSONObject();
                try {
                    obj.put("id", r.id);
                    obj.put("category", r.category);
                    obj.put("amount", r.amount);
                    obj.put("dateMillis", r.dateMillis);
                    obj.put("hour", r.hour);
                    obj.put("minute", r.minute);
                    obj.put("note", r.note);
                    arr.put(obj);
                } catch (JSONException ignored) {
                }
            }
        }

        prefs.edit().putString(KEY_JSON, arr.toString()).apply();
    }
}

