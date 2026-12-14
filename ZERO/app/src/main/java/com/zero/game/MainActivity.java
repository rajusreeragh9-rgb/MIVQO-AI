package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String PREFS = "money_manager_data";
    private static final String KEY_ITEMS = "transactions";
    private final int green = Color.rgb(22, 131, 74);
    private final int dark = Color.rgb(20, 48, 37);
    private final int ink = Color.rgb(31, 41, 35);
    private final int muted = Color.rgb(112, 125, 116);
    private LinearLayout transactionList;
    private TextView balanceText, incomeText, expenseText, emptyText;
    private JSONArray transactions;

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(dark);
        getWindow().setNavigationBarColor(dark);
        getWindow().getDecorView().setSystemUiVisibility(0);
        transactions = loadTransactions();
        buildScreen();
        refresh();
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(246, 248, 246));
        LinearLayout page = column();
        page.setPadding(dp(20), dp(18), dp(20), dp(28));
        scroll.addView(page);

        LinearLayout header = column();
        header.setPadding(dp(20), dp(20), dp(20), dp(22));
        header.setBackground(shape(dark, 22));
        TextView brand = text("MONEY MANAGER", 12, 0xFFB9DCC7, true);
        brand.setLetterSpacing(0.12f);
        header.addView(brand);
        TextView heading = text("Your money,\nyour control.", 27, Color.WHITE, true);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(10);
        header.addView(heading, hp);
        TextView month = text(new SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(new Date()), 13, 0xFFD5E6DA, false);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = dp(9);
        header.addView(month, mp);
        page.addView(header);

        TextView overview = text("OVERVIEW", 12, muted, true);
        overview.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
        op.topMargin = dp(24);
        op.bottomMargin = dp(10);
        page.addView(overview, op);

        LinearLayout balanceCard = column();
        balanceCard.setPadding(dp(18), dp(16), dp(18), dp(18));
        balanceCard.setBackground(shape(Color.WHITE, 18));
        balanceCard.addView(text("TOTAL BALANCE", 11, muted, true));
        balanceText = text("₹0.00", 30, ink, true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(7);
        balanceCard.addView(balanceText, bp);
        LinearLayout.LayoutParams bcp = new LinearLayout.LayoutParams(-1, -2);
        page.addView(balanceCard, bcp);

        LinearLayout totals = row();
        LinearLayout incomeCard = miniCard("INCOME", "₹0.00", 0xFF16834A);
        LinearLayout expenseCard = miniCard("EXPENSE", "₹0.00", 0xFFD65B50);
        incomeText = (TextView) incomeCard.getChildAt(1);
        expenseText = (TextView) expenseCard.getChildAt(1);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
        cp.topMargin = dp(12);
        cp.rightMargin = dp(6);
        totals.addView(incomeCard, cp);
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(0, -2, 1);
        ep.topMargin = dp(12);
        ep.leftMargin = dp(6);
        totals.addView(expenseCard, ep);
        page.addView(totals);

        LinearLayout actionRow = row();
        TextView recent = text("TRANSACTIONS", 12, muted, true);
        recent.setLetterSpacing(0.1f);
        actionRow.addView(recent);
        View spacer = new View(this);
        actionRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        Button add = new Button(this);
        add.setText("+ Add new");
        add.setAllCaps(false);
        add.setTextSize(13);
        add.setTextColor(Color.WHITE);
        add.setPadding(dp(14), 0, dp(14), 0);
        add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        add.setOnClickListener(v -> showAddDialog());
        actionRow.addView(add);
        LinearLayout.LayoutParams arp = new LinearLayout.LayoutParams(-1, -2);
        arp.topMargin = dp(24);
        arp.bottomMargin = dp(10);
        page.addView(actionRow, arp);

        transactionList = column();
        page.addView(transactionList);
        emptyText = text("No transactions yet.\nTap “Add new” to record your first income or expense.", 14, muted, false);
        emptyText.setGravity(Gravity.CENTER);
        emptyText.setPadding(dp(18), dp(30), dp(18), dp(30));
        emptyText.setBackground(shape(Color.WHITE, 16));
        page.addView(emptyText);

        setContentView(scroll);
    }

    private LinearLayout miniCard(String label, String amount, int color) {
        LinearLayout card = column();
        card.setPadding(dp(14), dp(14), dp(12), dp(15));
        card.setBackground(shape(Color.WHITE, 16));
        card.addView(text(label, 10, muted, true));
        TextView value = text(amount, 17, color, true);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(8);
        card.addView(value, vp);
        return card;
    }

    private JSONArray loadTransactions() {
        try {
            String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_ITEMS, "[]");
            return new JSONArray(raw);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void saveTransactions() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_ITEMS, transactions.toString()).apply();
    }

    private void refresh() {
        double income = 0, expense = 0;
        for (int i = 0; i < transactions.length(); i++) {
            JSONObject item = transactions.optJSONObject(i);
            if (item == null) continue;
            double amount = item.optDouble("amount", 0);
            if ("Income".equals(item.optString("type"))) income += amount;
            else expense += amount;
        }
        balanceText.setText(currency(income - expense));
        incomeText.setText(currency(income));
        expenseText.setText(currency(expense));
        transactionList.removeAllViews();
        emptyText.setVisibility(transactions.length() == 0 ? View.VISIBLE : View.GONE);
        for (int i = transactions.length() - 1; i >= 0; i--) {
            JSONObject item = transactions.optJSONObject(i);
            if (item != null) addTransactionRow(item, i);
        }
    }

    private String currency(double value) {
        return "₹" + String.format(Locale.getDefault(), "%,.2f", value);
    }

    private void addTransactionRow(JSONObject item, int index) {
        String type = item.optString("type", "Expense");
        String category = item.optString("category", "Other");
        String note = item.optString("note", "");
        String date = item.optString("date", "");
        double amount = item.optDouble("amount", 0);
        boolean isIncome = "Income".equals(type);

        LinearLayout card = row();
        card.setPadding(dp(14), dp(13), dp(14), dp(13));
        card.setBackground(shape(Color.WHITE, 15));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(8);
        transactionList.addView(card, cardParams);

        TextView icon = text(isIncome ? "+" : "−", 20, isIncome ? green : 0xFFD65B50, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(shape(isIncome ? 0xFFE7F4EB : 0xFFFBECEB, 12));
        card.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout details = column();
        details.setPadding(dp(12), 0, dp(4), 0);
        details.addView(text(category, 14, ink, true));
        String subtitle = note.isEmpty() ? date : note + "  ·  " + date;
        TextView sub = text(subtitle, 11, muted, false);
        sub.setMaxLines(1);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(4);
        details.addView(sub, sp);
        card.addView(details, new LinearLayout.LayoutParams(0, -2, 1));

        TextView amountView = text((isIncome ? "+" : "−") + currency(amount), 14, isIncome ? green : 0xFFD65B50, true);
        amountView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        card.addView(amountView);
        card.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Delete transaction?")
                .setMessage("This transaction will be removed from your history.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, which) -> {
                    JSONArray updated = new JSONArray();
                    for (int j = 0; j < transactions.length(); j++) {
                        if (j != index) updated.put(transactions.opt(j));
                    }
                    transactions = updated;
                    saveTransactions();
                    refresh();
                }).show();
            return true;
        });
    }

    private void showAddDialog() {
        LinearLayout form = column();
        form.setPadding(dp(20), dp(8), dp(20), dp(4));
        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton income = new RadioButton(this);
        income.setText("Income");
        income.setId(View.generateViewId());
        RadioButton expense = new RadioButton(this);
        expense.setText("Expense");
        expense.setId(View.generateViewId());
        expense.setChecked(true);
        typeGroup.addView(income);
        typeGroup.addView(expense);
        form.addView(typeGroup);

        EditText amount = field("Amount (₹)", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        form.addView(amount, fieldParams());
        Spinner categories = new Spinner(this);
        String[] options = {"Food", "Travel", "Shopping", "Bills", "Salary", "Business", "Health", "Entertainment", "Other"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
        categories.setAdapter(adapter);
        LinearLayout.LayoutParams catp = fieldParams();
        catp.topMargin = dp(10);
        form.addView(categories, catp);
        EditText note = field("Note (optional)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams np = fieldParams();
        np.topMargin = dp(10);
        form.addView(note, np);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Add transaction")
            .setView(form)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save", null)
            .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = amount.getText().toString().trim();
            if (raw.isEmpty()) {
                amount.setError("Enter an amount");
                return;
            }
            double value;
            try { value = Double.parseDouble(raw); }
            catch (Exception e) { amount.setError("Enter a valid amount"); return; }
            if (value <= 0 || Double.isInfinite(value) || Double.isNaN(value)) {
                amount.setError("Amount must be greater than zero");
                return;
            }
            JSONObject item = new JSONObject();
            try {
                item.put("type", income.isChecked() ? "Income" : "Expense");
                item.put("amount", value);
                item.put("category", String.valueOf(categories.getSelectedItem()));
                item.put("note", note.getText().toString().trim());
                item.put("date", new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date()));
                item.put("created", System.currentTimeMillis());
                transactions.put(item);
                saveTransactions();
                refresh();
                dialog.dismiss();
            } catch (Exception ignored) { }
        }));
        dialog.show();
    }

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(shape(0xFFF1F4F1, 10));
        return e;
    }

    private LinearLayout.LayoutParams fieldParams() {
        return new LinearLayout.LayoutParams(-1, dp(52));
    }
}
