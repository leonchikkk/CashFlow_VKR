package com.example.myfinance.util;

import java.util.Currency;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.text.NumberFormat;

/**
 * Конвертер отображения: предполагаем, что суммы в БД хранятся в RUB,
 * а выбранная пользователем валюта нужна только для UI.
 */
public class CurrencyConverter {

    // Курс: "сколько рублей за 1 единицу валюты"
    private static final Map<String, Double> RUB_PER_1 = new HashMap<>();

    static {
        RUB_PER_1.put("RUB", 1.0);
        RUB_PER_1.put("USD", 79.07);
        RUB_PER_1.put("EUR", 91.39);
        RUB_PER_1.put("KZT", 0.161);
        RUB_PER_1.put("CNY", 11.5);
    }

    public static String normalizeCode(String currencyCode) {
        String code = currencyCode != null ? currencyCode.trim().toUpperCase(Locale.getDefault()) : "RUB";
        if (!RUB_PER_1.containsKey(code)) return "RUB";
        return code;
    }

    public static double convertRubTo(double amountInRub, String targetCurrencyCode) {
        String code = normalizeCode(targetCurrencyCode);
        double rateRubPer1 = RUB_PER_1.get(code);
        if (rateRubPer1 <= 0) rateRubPer1 = 1.0;
        // amountInRub = amountTarget * rateRubPer1 => amountTarget = amountInRub / rateRubPer1
        return amountInRub / rateRubPer1;
    }

    public static double convertToRub(double amountInTargetCurrency, String sourceCurrencyCode) {
        String code = normalizeCode(sourceCurrencyCode);
        double rateRubPer1 = RUB_PER_1.get(code);
        if (rateRubPer1 <= 0) rateRubPer1 = 1.0;
        return amountInTargetCurrency * rateRubPer1;
    }

    public static NumberFormat getCurrencyFormatter(String targetCurrencyCode) {
        String code = normalizeCode(targetCurrencyCode);
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.getDefault());
        try {
            nf.setCurrency(Currency.getInstance(code));
        } catch (Exception ignored) {
            // Если по какой-то причине валюта не поддерживается — остаёмся на дефолтном форматтере.
        }
        return nf;
    }
}

