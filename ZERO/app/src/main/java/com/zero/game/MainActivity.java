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
import java.util.Calendar;

public class MainActivity extends Activity {
    private static final String PREFS = "money_manager_data";
    private static final String KEY_ITEMS = "transactions";
    private static final String KEY_CASH_OPEN = "cash_opening";
    private static final String KEY_BANK_OPEN = "bank_opening";
    private final int green = 0xFF16834A, dark = 0xFF102D22, ink = 0xFF17251D, muted = 0xFF829087;
    private JSONArray transactions;
    private TextView totalText, cashText, bankText, incomeText, expenseText, emptyText;
    private LinearLayout transactionList;

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable bg(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private LinearLayout vertical() { LinearLayout l = new LinearLayout(this); l.setOrientation(1); return l; }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(0); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private String money(double v) { return "₹" + String.format(Locale.getDefault(), "%,.2f", v); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(dark); getWindow().setNavigationBarColor(dark);
        transactions = load(); build(); refresh();
    }
    private JSONArray load() {
        try { return new JSONArray(getSharedPreferences(PREFS, 0).getString(KEY_ITEMS, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    private void save() { getSharedPreferences(PREFS, 0).edit().putString(KEY_ITEMS, transactions.toString()).apply(); }
    private double opening(String key) { return getSharedPreferences(PREFS, 0).getFloat(key, 0f); }
    private void setOpening(String key, double value) { getSharedPreferences(PREFS, 0).edit().putFloat(key, (float)value).apply(); }

    private void build() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(0xFFF2F6F3);
        LinearLayout page = vertical(); page.setPadding(dp(16), dp(16), dp(16), dp(32)); scroll.addView(page);

        LinearLayout top = vertical(); top.setPadding(dp(22), dp(22), dp(22), dp(25));
        GradientDrawable hero = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xFF0B241A, 0xFF174D35, 0xFF102D22});
        hero.setCornerRadius(dp(26)); top.setBackground(hero); top.setElevation(dp(7));
        LinearLayout topLine = horizontal();
        TextView brand = label("P E R S O N A L  F I N A N C E", 10, 0xFFB8D8C3, true); topLine.addView(brand);
        View gap = new View(this); topLine.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
        TextView menu = label("⋮", 25, Color.WHITE, true);
        menu.setGravity(Gravity.CENTER);
        menu.setBackground(bg(0xFF28543F, 24));
        menu.setElevation(dp(2));
        menu.setPadding(dp(10), 0, dp(10), 0);
        menu.setMinWidth(dp(42));
        menu.setHeight(dp(42));
        menu.setOnClickListener(v -> showMoreMenu(menu));
        topLine.addView(menu); top.addView(topLine);
        TextView title = label("Money overview", 27, Color.WHITE, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2); tp.topMargin = dp(19); top.addView(title, tp);
        TextView date = label(new SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(new Date()), 12, 0xFFB6C9BD, false);
        LinearLayout.LayoutParams dp1 = new LinearLayout.LayoutParams(-1, -2); dp1.topMargin = dp(5); top.addView(date, dp1);
        TextView totalCaption = label("TOTAL AVAILABLE BALANCE", 10, 0xFFB6C9BD, true);
        LinearLayout.LayoutParams tc = new LinearLayout.LayoutParams(-1, -2); tc.topMargin = dp(24); top.addView(totalCaption, tc);
        totalText = label("₹0.00", 32, Color.WHITE, true);
        LinearLayout.LayoutParams tv = new LinearLayout.LayoutParams(-1, -2); tv.topMargin = dp(5); top.addView(totalText, tv);
        page.addView(top);

        LinearLayout sectionHead = horizontal();
        TextView accountsTitle = label("MY ACCOUNTS", 11, muted, true); accountsTitle.setLetterSpacing(.12f); sectionHead.addView(accountsTitle);
        View spacer = new View(this); sectionHead.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        TextView edit = label("SET OPENING BALANCE", 10, green, true); edit.setOnClickListener(v -> openingDialog()); sectionHead.addView(edit);
        LinearLayout.LayoutParams sh = new LinearLayout.LayoutParams(-1, -2); sh.topMargin = dp(23); sh.bottomMargin = dp(10); page.addView(sectionHead, sh);

        LinearLayout accounts = horizontal();
        accounts.addView(accountCard("CASH IN HAND", "₹0.00", "Cash", 0xFF16834A), weightParams(1, 7));
        accounts.addView(space(dp(10)), new LinearLayout.LayoutParams(dp(10), 1));
        accounts.addView(accountCard("BANK BALANCE", "₹0.00", "Bank", 0xFF3978C5), weightParams(1, 0));
        page.addView(accounts);

        TextView activity = label("MONTHLY ACTIVITY", 11, muted, true); activity.setLetterSpacing(.12f);
        LinearLayout.LayoutParams ah = new LinearLayout.LayoutParams(-1, -2); ah.topMargin = dp(24); ah.bottomMargin = dp(10); page.addView(activity, ah);
        LinearLayout stats = horizontal();
        LinearLayout inc = statCard("TOTAL INCOME", "₹0.00", 0xFF16834A);
        LinearLayout exp = statCard("TOTAL EXPENSE", "₹0.00", 0xFFD45C50);
        incomeText = (TextView)inc.getChildAt(1); expenseText = (TextView)exp.getChildAt(1);
        stats.addView(inc, weightParams(1, 7)); stats.addView(space(dp(10)), new LinearLayout.LayoutParams(dp(10), 1)); stats.addView(exp, weightParams(1, 0));
        page.addView(stats);

        LinearLayout txHead = horizontal();
        TextView txTitle = label("RECENT TRANSACTIONS", 11, muted, true); txTitle.setLetterSpacing(.1f); txHead.addView(txTitle);
        View txGap = space(1); txHead.addView(txGap, new LinearLayout.LayoutParams(0, 1, 1));
        Button calc = new Button(this); calc.setText("Calculator"); calc.setAllCaps(false); calc.setTextSize(12); calc.setTypeface(Typeface.DEFAULT, Typeface.BOLD); calc.setTextColor(green); calc.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE7F2EA)); calc.setOnClickListener(v -> calculatorDialog()); txHead.addView(calc);
        Button add = new Button(this); add.setText("+ Add"); add.setAllCaps(false); add.setTextSize(13); add.setTypeface(Typeface.DEFAULT, Typeface.BOLD); add.setTextColor(Color.WHITE);
        add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green)); add.setOnClickListener(v -> addDialog()); txHead.addView(add);
        LinearLayout.LayoutParams th = new LinearLayout.LayoutParams(-1, -2); th.topMargin = dp(24); th.bottomMargin = dp(10); page.addView(txHead);
        transactionList = vertical(); page.addView(transactionList);
        emptyText = label("No transactions yet\nAdd income or expense to get started.", 13, muted, false);
        emptyText.setGravity(Gravity.CENTER); emptyText.setPadding(dp(15), dp(28), dp(15), dp(28)); emptyText.setBackground(bg(Color.WHITE, 17)); emptyText.setElevation(dp(2)); page.addView(emptyText);
        TextView hint = label("Tip: Long-press a transaction to delete it.", 11, muted, false);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2); hp.topMargin = dp(12); page.addView(hint, hp);
        setContentView(scroll);
    }
    private View space(int w) { View v = new View(this); return v; }
    private LinearLayout.LayoutParams weightParams(float w, int right) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, w); p.rightMargin = dp(right); return p;
    }
    private LinearLayout accountCard(String heading, String amount, String account, int accent) {
        LinearLayout c = vertical(); c.setPadding(dp(15), dp(17), dp(12), dp(18));
        c.setBackground(bg(Color.WHITE, 19)); c.setElevation(dp(3));
        TextView marker = label(account.equals("Cash") ? "◉  CASH WALLET" : "▣  BANK ACCOUNT", 10, accent, true); c.addView(marker);
        TextView h = label(heading, 9, muted, true); LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2); hp.topMargin = dp(11); c.addView(h, hp);
        TextView value = label(amount, 18, ink, true); LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2); vp.topMargin = dp(5); c.addView(value, vp);
        if (account.equals("Cash")) cashText = value; else bankText = value;
        return c;
    }
    private LinearLayout statCard(String heading, String amount, int color) {
        LinearLayout c = vertical(); c.setPadding(dp(15), dp(16), dp(12), dp(17));
        c.setBackground(bg(Color.WHITE, 18)); c.setElevation(dp(3));
        c.addView(label(heading, 9, muted, true));
        TextView v = label(amount, 17, color, true); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(8); c.addView(v, p); return c;
    }
    private void refresh() {
        double income = 0, expense = 0, cash = opening(KEY_CASH_OPEN), bank = opening(KEY_BANK_OPEN);
        for (int i=0;i<transactions.length();i++) {
            JSONObject o = transactions.optJSONObject(i); if (o == null) continue;
            double a = o.optDouble("amount", 0); boolean inc = "Income".equals(o.optString("type"));
            String account = o.optString("account", "Cash");
            if (inc) income += a; else expense += a;
            if ("Bank".equals(account)) bank += inc ? a : -a; else cash += inc ? a : -a;
        }
        cashText.setText(money(cash)); bankText.setText(money(bank)); totalText.setText(money(cash + bank));
        incomeText.setText(money(income)); expenseText.setText(money(expense));
        transactionList.removeAllViews(); emptyText.setVisibility(transactions.length() == 0 ? View.VISIBLE : View.GONE);
        for (int i=transactions.length()-1;i>=0;i--) { JSONObject o=transactions.optJSONObject(i); if(o!=null) transactionRow(o,i); }
    }
    private void transactionRow(JSONObject o, int index) {
        boolean inc = "Income".equals(o.optString("type")); String account = o.optString("account","Cash");
        LinearLayout card = horizontal(); card.setPadding(dp(14), dp(14), dp(14), dp(14)); card.setBackground(bg(Color.WHITE, 17)); card.setElevation(dp(2));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2); cp.bottomMargin=dp(8); transactionList.addView(card,cp);
        TextView icon=label(inc?"+":"−",20,inc?green:0xFFD45C50,true); icon.setGravity(Gravity.CENTER);
        icon.setBackground(bg(inc?0xFFE8F4EC:0xFFFBECEB,12)); card.addView(icon,new LinearLayout.LayoutParams(dp(40),dp(40)));
        LinearLayout details=vertical(); details.setPadding(dp(11),0,dp(5),0);
        details.addView(label(o.optString("category","Other"),14,ink,true));
        TextView sub=label(o.optString("note","").isEmpty()?o.optString("date",""):o.optString("note")+" · "+o.optString("date",""),10,muted,false);
        sub.setMaxLines(1); sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(4); details.addView(sub,sp);
        TextView accountTag=label(account.equals("Bank")?"BANK":"CASH",9,account.equals("Bank")?0xFF3978C5:green,true);
        LinearLayout.LayoutParams at=new LinearLayout.LayoutParams(-1,-2); at.topMargin=dp(4); details.addView(accountTag,at);
        card.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        TextView amount=label((inc?"+":"−")+money(o.optDouble("amount",0)),13,inc?green:0xFFD45C50,true); card.addView(amount);
        card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle("Delete transaction?").setMessage("This will update your account balance.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{JSONArray a=new JSONArray();for(int j=0;j<transactions.length();j++)if(j!=index)a.put(transactions.opt(j));transactions=a;save();refresh();}).show();return true;});
    }

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add("▤   Monthly Report");
        popup.getMenu().add("◎   Monthly Savings Target");
        popup.getMenu().add("↗   കടത്തിന്റെ കണക്ക്");
        popup.getMenu().add("◈   Set Opening Balance");
        popup.getMenu().add("⌗   Calculator");
        popup.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            if (title.contains("Monthly Report")) monthlyReport(0);
            else if (title.contains("Monthly Savings Target")) savingsGoalDialog();
            else if (title.contains("കടത്തിന്റെ കണക്ക്")) debtListDialog();
            else if (title.contains("Set Opening Balance")) openingDialog();
            else if (title.contains("Calculator")) calculatorDialog();
            return true;
        });
        popup.show();
    }

    private void monthlyReport(int monthOffset) {
        Calendar month = Calendar.getInstance();
        month.add(Calendar.MONTH, monthOffset);
        final int selectedYear = month.get(Calendar.YEAR);
        final int selectedMonth = month.get(Calendar.MONTH);
        String monthName = new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.getTime());

        double income = 0, expense = 0, cashIncome = 0, cashExpense = 0, bankIncome = 0, bankExpense = 0;
        int count = 0;
        for (int i = 0; i < transactions.length(); i++) {
            JSONObject o = transactions.optJSONObject(i);
            if (o == null) continue;
            long time = o.optLong("created", 0);
            if (time <= 0) {
                try { time = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).parse(o.optString("date", "")).getTime(); }
                catch (Exception ignored) { continue; }
            }
            Calendar transactionDate = Calendar.getInstance();
            transactionDate.setTimeInMillis(time);
            if (transactionDate.get(Calendar.YEAR) != selectedYear || transactionDate.get(Calendar.MONTH) != selectedMonth) continue;

            double amount = o.optDouble("amount", 0);
            boolean isIncome = "Income".equals(o.optString("type"));
            boolean isBank = "Bank".equals(o.optString("account", "Cash"));
            if (isIncome) {
                income += amount;
                if (isBank) bankIncome += amount; else cashIncome += amount;
            } else {
                expense += amount;
                if (isBank) bankExpense += amount; else cashExpense += amount;
            }
            count++;
        }

        double net = income - expense;
        LinearLayout report = vertical();
        report.setPadding(dp(18), dp(8), dp(18), dp(8));
        report.setBackgroundColor(0xFFF5F7F5);

        LinearLayout monthNav = horizontal();
        Button previous = new Button(this);
        previous.setText("‹");
        previous.setTextSize(20);
        previous.setMinWidth(dp(48));
        Button next = new Button(this);
        next.setText("›");
        next.setTextSize(20);
        next.setMinWidth(dp(48));
        TextView monthLabel = label(monthName, 16, ink, true);
        monthLabel.setGravity(Gravity.CENTER);
        monthNav.addView(previous);
        monthNav.addView(monthLabel, new LinearLayout.LayoutParams(0, -2, 1));
        monthNav.addView(next);
        report.addView(monthNav);

        report.addView(reportLine("Total income", money(income), green));
        report.addView(reportLine("Total expense", money(expense), 0xFFD45C50));
        report.addView(reportLine("Net savings", money(net), net >= 0 ? green : 0xFFD45C50));
        report.addView(reportLine("Transactions", String.valueOf(count), ink));
        TextView accountsHeading = label("ACCOUNT BREAKDOWN", 10, muted, true);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.topMargin = dp(14);
        headingParams.bottomMargin = dp(5);
        report.addView(accountsHeading, headingParams);
        report.addView(reportLine("Cash income", money(cashIncome), green));
        report.addView(reportLine("Cash expense", money(cashExpense), 0xFFD45C50));
        report.addView(reportLine("Bank income", money(bankIncome), green));
        report.addView(reportLine("Bank expense", money(bankExpense), 0xFFD45C50));

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Monthly Report")
            .setView(report)
            .setNegativeButton("Close", null)
            .create();

        previous.setOnClickListener(v -> { dialog.dismiss(); monthlyReport(monthOffset - 1); });
        next.setOnClickListener(v -> {
            if (monthOffset < 0) { dialog.dismiss(); monthlyReport(monthOffset + 1); }
            else Toast.makeText(this, "Future monthly reports are not available.", Toast.LENGTH_SHORT).show();
        });
        dialog.show();
    }

    private View reportLine(String heading, String value, int valueColor) {
        LinearLayout row = horizontal();
        row.setPadding(dp(4), dp(9), dp(4), dp(9));
        TextView left = label(heading, 13, muted, false);
        TextView right = label(value, 14, valueColor, true);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(right);
        View line = new View(this);
        line.setBackgroundColor(0xFFE5EBE6);
        LinearLayout wrap = vertical();
        wrap.addView(row);
        wrap.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        return wrap;
    }

    private static final double MONTHLY_SAVINGS_TARGET = 8200.0;

    private String savingsKey() {
        return "savings_goal_" + new SimpleDateFormat("yyyy_MM", Locale.US).format(new Date());
    }

    private double savedThisMonth() {
        return getSharedPreferences(PREFS, 0).getFloat(savingsKey(), 0f);
    }

    private void addToSavings(double amount) {
        getSharedPreferences(PREFS, 0).edit()
            .putFloat(savingsKey(), (float)(savedThisMonth() + amount)).apply();
    }

    private void subtractFromSavings(double amount) {
        getSharedPreferences(PREFS, 0).edit()
            .putFloat(savingsKey(), (float)Math.max(0, savedThisMonth() - amount)).apply();
    }

    private double accountBalance(String accountName) {
        double balance = opening("Bank".equals(accountName) ? KEY_BANK_OPEN : KEY_CASH_OPEN);
        for (int i = 0; i < transactions.length(); i++) {
            JSONObject item = transactions.optJSONObject(i);
            if (item == null || !accountName.equals(item.optString("account", "Cash"))) continue;
            double amount = item.optDouble("amount", 0);
            boolean isIncome = "Income".equals(item.optString("type"));
            balance += isIncome ? amount : -amount;
        }
        return balance;
    }

    private int daysLeftInMonth() {
        Calendar c = Calendar.getInstance();
        int last = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        return Math.max(1, last - c.get(Calendar.DAY_OF_MONTH) + 1);
    }

    private void savingsGoalDialog() {
        double saved = savedThisMonth();
        double remaining = Math.max(0, MONTHLY_SAVINGS_TARGET - saved);
        int days = daysLeftInMonth();
        double daily = remaining / days;

        LinearLayout box = vertical();
        box.setPadding(dp(18), dp(10), dp(18), dp(8));
        box.setBackgroundColor(0xFFF5F7F5);
        TextView target = label("MONTHLY TARGET  ·  ₹8,200", 13, muted, true);
        box.addView(target);
        TextView progressText = label(money(saved) + " saved", 25, green, true);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(10); box.addView(progressText, pp);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(8200);
        progress.setProgress((int)Math.min(8200, saved));
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(green));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDCE7DE));
        LinearLayout.LayoutParams bar = new LinearLayout.LayoutParams(-1, dp(12));
        bar.topMargin = dp(10); bar.bottomMargin = dp(12); box.addView(progress, bar);

        box.addView(reportLine("Amount remaining", money(remaining), 0xFFD45C50));
        box.addView(reportLine("Days left (including today)", String.valueOf(days), ink));
        box.addView(reportLine("Save per day from now", money(daily), green));

        Button add = new Button(this);
        add.setText("＋  Add savings");
        add.setAllCaps(false);
        add.setTextColor(Color.WHITE);
        add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, dp(48));
        ap.topMargin = dp(14); box.addView(add, ap);

        Button withdraw = new Button(this);
        withdraw.setText("−  Withdraw savings");
        withdraw.setAllCaps(false);
        withdraw.setTextColor(0xFFD45C50);
        withdraw.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFBECEB));
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, dp(48));
        wp.topMargin = dp(7); box.addView(withdraw, wp);

        Button split = new Button(this);
        split.setText("Split today's income");
        split.setAllCaps(false);
        split.setTextColor(green);
        split.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE4F0E7));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(48));
        sp.topMargin = dp(7); box.addView(split, sp);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle("Monthly savings plan")
            .setView(box)
            .setNegativeButton("Close", null)
            .create();

        add.setOnClickListener(v -> {
            LinearLayout saveForm = vertical();
            saveForm.setPadding(dp(20), dp(8), dp(20), dp(4));
            EditText amount = input("എത്ര രൂപ സേവ് ചെയ്യണം? (₹)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            saveForm.addView(amount, new LinearLayout.LayoutParams(-1, dp(52)));
            Spinner sourceAccount = new Spinner(this);
            String[] accountOptions = {"Cash in hand", "Bank account"};
            sourceAccount.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, accountOptions));
            LinearLayout.LayoutParams sourceParams = new LinearLayout.LayoutParams(-1, dp(48));
            sourceParams.topMargin = dp(8);
            saveForm.addView(sourceAccount, sourceParams);
            new AlertDialog.Builder(this).setTitle("Add to monthly savings")
                .setView(saveForm).setNegativeButton("Cancel", null)
                .setPositiveButton("Add", (d, w) -> {
                    try {
                        double value = Double.parseDouble(amount.getText().toString().trim());
                        if (value <= 0 || Double.isNaN(value) || Double.isInfinite(value)) throw new Exception();
                        String accountValue = sourceAccount.getSelectedItemPosition() == 0 ? "Cash" : "Bank";
                        double available = accountBalance(accountValue);
                        if (value > available + 0.009) {
                            amount.setError("ഈ അക്കൗണ്ടിൽ മതിയായ ബാലൻസ് ഇല്ല: " + money(available));
                            return;
                        }
                        JSONObject savingTransaction = new JSONObject();
                        String dateValue = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date());
                        savingTransaction.put("type", "Expense");
                        savingTransaction.put("amount", value);
                        savingTransaction.put("account", accountValue);
                        savingTransaction.put("category", "Savings");
                        savingTransaction.put("note", "Monthly savings");
                        savingTransaction.put("date", dateValue);
                        savingTransaction.put("created", System.currentTimeMillis());
                        transactions.put(savingTransaction);
                        save();
                        addToSavings(value);
                        refresh();
                        dialog.dismiss();
                        savingsGoalDialog();
                    } catch (Exception e) {
                        Toast.makeText(this, "Enter a valid amount.", Toast.LENGTH_SHORT).show();
                    }
                }).show();
        });

        withdraw.setOnClickListener(v -> {
            LinearLayout withdrawForm = vertical();
            withdrawForm.setPadding(dp(20), dp(8), dp(20), dp(4));
            EditText amount = input("എത്ര രൂപ പിൻവലിക്കണം? (₹)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            withdrawForm.addView(amount, new LinearLayout.LayoutParams(-1, dp(52)));
            Spinner destinationAccount = new Spinner(this);
            String[] accountOptions = {"Cash in hand", "Bank account"};
            destinationAccount.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, accountOptions));
            LinearLayout.LayoutParams destinationParams = new LinearLayout.LayoutParams(-1, dp(48));
            destinationParams.topMargin = dp(8);
            withdrawForm.addView(destinationAccount, destinationParams);
            new AlertDialog.Builder(this).setTitle("Withdraw savings")
                .setMessage("Available savings: " + money(savedThisMonth()))
                .setView(withdrawForm).setNegativeButton("Cancel", null)
                .setPositiveButton("Withdraw", (d, w) -> {
                    try {
                        double value = Double.parseDouble(amount.getText().toString().trim());
                        double currentSavings = savedThisMonth();
                        if (value <= 0 || Double.isNaN(value) || Double.isInfinite(value)) throw new Exception();
                        if (value > currentSavings + 0.009) {
                            amount.setError("സേവിംഗ്സിൽ ഇത്രയും തുകയില്ല: " + money(currentSavings));
                            return;
                        }
                        String destination = destinationAccount.getSelectedItemPosition() == 0 ? "Cash" : "Bank";
                        JSONObject withdrawal = new JSONObject();
                        String dateValue = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date());
                        withdrawal.put("type", "Income");
                        withdrawal.put("amount", value);
                        withdrawal.put("account", destination);
                        withdrawal.put("category", "Savings Withdrawal");
                        withdrawal.put("note", "Savings withdrawn");
                        withdrawal.put("date", dateValue);
                        withdrawal.put("created", System.currentTimeMillis());
                        transactions.put(withdrawal);
                        save();
                        subtractFromSavings(value);
                        refresh();
                        dialog.dismiss();
                        savingsGoalDialog();
                    } catch (Exception e) {
                        Toast.makeText(this, "Enter a valid amount.", Toast.LENGTH_SHORT).show();
                    }
                }).show();
        });

        split.setOnClickListener(v -> dailyIncomeSplitDialog(daily, dialog));
        dialog.show();
    }

    private void dailyIncomeSplitDialog(double suggestedSaving, AlertDialog goalDialog) {
        EditText income = input("Today's total income (₹)",
            InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new AlertDialog.Builder(this).setTitle("Split today's income")
            .setMessage("Based on your remaining monthly target, try to save " + money(suggestedSaving) + " today. Enter today's income to calculate the split.")
            .setView(income).setNegativeButton("Back", null)
            .setPositiveButton("Calculate", (d, w) -> {
                try {
                    double total = Double.parseDouble(income.getText().toString().trim());
                    if (total < 0 || Double.isNaN(total) || Double.isInfinite(total)) throw new Exception();
                    double save = Math.min(total, suggestedSaving);
                    double expenseBudget = total - save;
                    new AlertDialog.Builder(this).setTitle("Today's income plan")
                        .setMessage("Today's income: " + money(total) +
                            "\n\nPut aside for savings: " + money(save) +
                            "\nAvailable for expenses: " + money(expenseBudget) +
                            "\n\nAdd the actual amount you save using 'Add savings' to update your monthly progress.")
                        .setPositiveButton("OK", null).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Enter a valid income amount.", Toast.LENGTH_SHORT).show();
                }
            }).show();
    }

    private void calculatorDialog() {
        LinearLayout panel = vertical();
        panel.setPadding(dp(18), dp(12), dp(18), dp(12));
        panel.setBackgroundColor(0xFFF5F7F5);
        EditText display = input("0", InputType.TYPE_CLASS_TEXT | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        display.setTextSize(26);
        display.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        display.setTextColor(ink);
        display.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        display.setSingleLine(true);
        display.setKeyListener(null);
        display.setText("0");
        LinearLayout.LayoutParams displayParams = new LinearLayout.LayoutParams(-1, dp(66));
        displayParams.bottomMargin = dp(12);
        panel.addView(display, displayParams);

        String[][] keys = {
            {"C", "⌫", "%", "÷"},
            {"7", "8", "9", "×"},
            {"4", "5", "6", "−"},
            {"1", "2", "3", "+"},
            {"±", "0", ".", "="}
        };
        final StringBuilder expression = new StringBuilder();
        for (String[] line : keys) {
            LinearLayout r = horizontal();
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(54));
            rowParams.bottomMargin = dp(7);
            for (String key : line) {
                Button b = new Button(this);
                b.setText(key);
                b.setAllCaps(false);
                b.setTextSize(18);
                boolean action = "÷×−+%=".contains(key) || "C".equals(key) || "⌫".equals(key) || "±".equals(key);
                b.setTextColor("=".equals(key) ? Color.WHITE : action ? green : ink);
                b.setBackgroundTintList(android.content.res.ColorStateList.valueOf("=".equals(key) ? green : Color.WHITE));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -1, 1);
                bp.leftMargin = dp(3); bp.rightMargin = dp(3);
                r.addView(b, bp);
                b.setOnClickListener(v -> {
                    String current = expression.toString();
                    if ("C".equals(key)) {
                        expression.setLength(0); display.setText("0");
                    } else if ("⌫".equals(key)) {
                        if (expression.length() > 0) expression.deleteCharAt(expression.length() - 1);
                        display.setText(expression.length() == 0 ? "0" : expression.toString());
                    } else if ("=".equals(key)) {
                        try {
                            double result = new CalculatorParser(expression.toString()).parse();
                            if (Double.isNaN(result) || Double.isInfinite(result)) throw new Exception();
                            String out = (Math.abs(result - Math.rint(result)) < 0.000000001)
                                ? String.valueOf((long)Math.rint(result))
                                : String.format(Locale.US, "%.8f", result).replaceAll("0+$", "").replaceAll("\\.$", "");
                            expression.setLength(0); expression.append(out); display.setText(out);
                        } catch (Exception ex) {
                            display.setText("Error"); expression.setLength(0);
                        }
                    } else if ("±".equals(key)) {
                        if (expression.length() == 0) return;
                        try {
                            double n = Double.parseDouble(expression.toString());
                            expression.setLength(0); expression.append(-n); display.setText(expression.toString());
                        } catch (Exception ignored) { }
                    } else if ("%".equals(key)) {
                        if (expression.length() == 0) return;
                        try {
                            double n = Double.parseDouble(expression.toString()) / 100.0;
                            expression.setLength(0); expression.append(n); display.setText(expression.toString());
                        } catch (Exception ignored) { }
                    } else {
                        expression.append(key);
                        display.setText(expression.toString());
                    }
                });
            }
            panel.addView(r, rowParams);
        }
        new AlertDialog.Builder(this).setTitle("Quick calculator").setView(panel)
            .setNegativeButton("Close", null).show();
    }

    private static class CalculatorParser {
        private final String input;
        private int pos = 0;
        CalculatorParser(String input) { this.input = input.replace("×", "*").replace("÷", "/").replace("−", "-").replace(" ", ""); }
        double parse() {
            if (input.length() == 0) throw new IllegalArgumentException("Empty");
            double value = expression();
            if (pos != input.length()) throw new IllegalArgumentException("Invalid");
            return value;
        }
        private double expression() {
            double value = term();
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == '+') { pos++; value += term(); }
                else if (c == '-') { pos++; value -= term(); }
                else break;
            }
            return value;
        }
        private double term() {
            double value = factor();
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (c == '*') { pos++; value *= factor(); }
                else if (c == '/') { pos++; double d = factor(); if (d == 0) throw new ArithmeticException(); value /= d; }
                else break;
            }
            return value;
        }
        private double factor() {
            if (pos < input.length() && (input.charAt(pos) == '+' || input.charAt(pos) == '-')) {
                char sign = input.charAt(pos++); double v = factor(); return sign == '-' ? -v : v;
            }
            int start = pos;
            boolean dot = false;
            while (pos < input.length()) {
                char c = input.charAt(pos);
                if (Character.isDigit(c)) pos++;
                else if (c == '.' && !dot) { dot = true; pos++; }
                else break;
            }
            if (start == pos) throw new IllegalArgumentException("Number expected");
            return Double.parseDouble(input.substring(start, pos));
        }
    }

    private EditText input(String hint, int type) {
        EditText e=new EditText(this);e.setSingleLine(true);e.setTextSize(15);e.setHint(hint);e.setInputType(type);e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setBackground(bg(0xFFF0F4F1,10));return e;
    }
    private void openingDialog() {
        LinearLayout form=vertical();form.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText cash=input("Cash currently in hand (₹)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText bank=input("Current bank balance (₹)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        cash.setText(String.valueOf(opening(KEY_CASH_OPEN))); bank.setText(String.valueOf(opening(KEY_BANK_OPEN)));
        form.addView(cash,new LinearLayout.LayoutParams(-1,dp(52)));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(52));bp.topMargin=dp(10);form.addView(bank,bp);
        new AlertDialog.Builder(this).setTitle("Set starting balances").setMessage("Enter the balances you already have. These are starting amounts, not transactions.").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            try { double c=Double.parseDouble(cash.getText().toString().trim());double b=Double.parseDouble(bank.getText().toString().trim());if(c<0||b<0)throw new Exception();setOpening(KEY_CASH_OPEN,c);setOpening(KEY_BANK_OPEN,b);refresh(); }
            catch(Exception e){Toast.makeText(this,"Enter valid non-negative balances.",Toast.LENGTH_LONG).show();}
        }).show();
    }

    private JSONArray loadDebts() {
        try { return new JSONArray(getSharedPreferences(PREFS, 0).getString("debts", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }
    private void saveDebts(JSONArray debts) {
        getSharedPreferences(PREFS, 0).edit().putString("debts", debts.toString()).apply();
    }
    private JSONArray debts = null;
    private JSONArray getDebts() { if (debts == null) debts = loadDebts(); return debts; }

    private void debtListDialog() {
        JSONArray all = getDebts();
        LinearLayout list = vertical();
        list.setPadding(dp(16), dp(8), dp(16), dp(8));
        double lentOutstanding = 0, borrowedOutstanding = 0;
        int lentCount = 0, borrowedCount = 0;
        for (int i=0;i<all.length();i++) {
            JSONObject debt = all.optJSONObject(i);
            if (debt == null) continue;
            double remaining = debt.optDouble("remaining", debt.optDouble("amount", 0));
            boolean borrowed = "BORROWED".equals(debt.optString("direction", "LENT"));
            if (remaining > 0.009) {
                if (borrowed) { borrowedOutstanding += remaining; borrowedCount++; }
                else { lentOutstanding += remaining; lentCount++; }
            }
        }
        TextView lentSummary = label("നിങ്ങൾ കൊടുത്ത കടം  ·  " + money(lentOutstanding) + "   (" + lentCount + " open)", 13, green, true);
        lentSummary.setPadding(0, dp(8), 0, dp(5)); list.addView(lentSummary);
        TextView borrowedSummary = label("നിങ്ങൾ വാങ്ങിയ കടം  ·  " + money(borrowedOutstanding) + "   (" + borrowedCount + " open)", 13, 0xFF3978C5, true);
        borrowedSummary.setPadding(0, dp(5), 0, dp(14)); list.addView(borrowedSummary);
        if (all.length() == 0) {
            TextView empty = label("ഇതുവരെ കടം രേഖപ്പെടുത്തിയിട്ടില്ല.\nപുതിയ ഇടപാടിൽ കടത്തിന്റെ വിഭാഗം തിരഞ്ഞെടുക്കുക.", 13, muted, false);
            empty.setPadding(0, dp(18), 0, dp(18)); list.addView(empty);
        }
        for (int i=0;i<all.length();i++) {
            JSONObject debt = all.optJSONObject(i); if (debt == null) continue;
            String person = debt.optString("person", "Unknown");
            double amount = debt.optDouble("amount", 0);
            double remaining = debt.optDouble("remaining", amount);
            boolean borrowed = "BORROWED".equals(debt.optString("direction", "LENT"));
            String direction = borrowed ? "കടം വാങ്ങിയത്" : "കടം കൊടുത്തത്";
            LinearLayout row = vertical();
            row.setPadding(dp(13), dp(12), dp(13), dp(12));
            row.setBackground(bg(Color.WHITE, 14)); row.setElevation(dp(1));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2); rp.bottomMargin = dp(8); list.addView(row, rp);
            row.addView(label(direction + "  ·  " + person, 14, ink, true));
            row.addView(label("ആദ്യത്തെ തുക: " + money(amount), 11, muted, false));
            String balanceLabel = borrowed ? "നിങ്ങൾ ഈ വ്യക്തിക്ക് കൊടുക്കാനുള്ളത്: " : "ഈ വ്യക്തിയിൽ നിന്ന് നിങ്ങൾക്ക് കിട്ടാനുള്ളത്: ";
            row.addView(label(balanceLabel + money(remaining), 14, remaining > 0.009 ? (borrowed ? 0xFFD45C50 : green) : green, true));
            row.addView(label(debt.optString("date", "") + "  ·  " + debt.optString("account", "Cash"), 10, muted, false));
            if (remaining <= 0.009) row.addView(label("മുഴുവനായി തീർന്നു", 10, green, true));
            else if (remaining < amount - 0.009) row.addView(label("ഭാഗികമായി തീർന്നു", 10, 0xFFB7791F, true));
        }
        ScrollView scroll = new ScrollView(this); scroll.addView(list);
        new AlertDialog.Builder(this).setTitle("കടത്തിന്റെ കണക്ക്").setView(scroll)
            .setPositiveButton("Close", null).show();
    }


    private String categoryInternalName(String shown) {
        switch (shown) {
            case "ഭക്ഷണം": return "Food";
            case "യാത്ര": return "Travel";
            case "ഷോപ്പിംഗ്": return "Shopping";
            case "ബില്ലുകൾ": return "Bills";
            case "ആരോഗ്യം": return "Health";
            case "വിനോദം": return "Entertainment";
            case "പണം മാറ്റിയത്": return "Transfer";
            case "കടം കൊടുത്തത്": return "Debt";
            case "കടം തിരികെ കൊടുത്തത്": return "Debt Returned";
            case "ശമ്പളം": return "Salary";
            case "ബിസിനസ്": return "Business";
            case "കടം വാങ്ങിയത്": return "Debt Received";
            case "കടം തിരികെ കിട്ടിയത്": return "Debt Repaid";
            case "മറ്റുള്ളവ": return "Other";
            default: return shown;
        }
    }

    private void addDialog() {
        LinearLayout form=vertical();form.setPadding(dp(20),dp(8),dp(20),dp(4));
        RadioGroup types=new RadioGroup(this);types.setOrientation(0);
        RadioButton income=new RadioButton(this);income.setText("Income");income.setId(View.generateViewId());
        RadioButton expense=new RadioButton(this);expense.setText("Expense");expense.setId(View.generateViewId());expense.setChecked(true);
        types.addView(income);types.addView(expense);form.addView(types);
        EditText amount=input("Amount (₹)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(52));p.topMargin=dp(8);form.addView(amount,p);
        Spinner account=new Spinner(this);String[] accounts={"Cash in hand","Bank account"};
        account.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,accounts));
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,dp(48));ap.topMargin=dp(9);form.addView(account,ap);

        Spinner category=new Spinner(this);
        String[] expenseCategories={"ഭക്ഷണം","യാത്ര","ഷോപ്പിംഗ്","ബില്ലുകൾ","ആരോഗ്യം","വിനോദം","പണം മാറ്റിയത്","കടം കൊടുത്തത്","കടം തിരികെ കൊടുത്തത്","മറ്റുള്ളവ"};
        String[] incomeCategories={"ശമ്പളം","ബിസിനസ്","കടം വാങ്ങിയത്","കടം തിരികെ കിട്ടിയത്","മറ്റുള്ളവ"};
        category.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,expenseCategories));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(48));cp.topMargin=dp(7);form.addView(category,cp);

        EditText person=input("വ്യക്തിയുടെ പേര്",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams personParams=new LinearLayout.LayoutParams(-1,dp(52));personParams.topMargin=dp(7);form.addView(person,personParams);
        person.setVisibility(View.GONE);

        Spinner debtPicker=new Spinner(this);
        LinearLayout.LayoutParams debtParams=new LinearLayout.LayoutParams(-1,dp(48));debtParams.topMargin=dp(7);form.addView(debtPicker,debtParams);
        debtPicker.setVisibility(View.GONE);

        EditText note=input("Note (optional)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,dp(52));np.topMargin=dp(7);form.addView(note,np);

        final java.util.ArrayList<String> debtIds = new java.util.ArrayList<>();
        Runnable updateSpecialFields = () -> {
            boolean isIncome = income.isChecked();
            String selected = category.getSelectedItem() == null ? "" : categoryInternalName(String.valueOf(category.getSelectedItem()));
            boolean isNewDebt = (!isIncome && "Debt".equals(selected)) || (isIncome && "Debt Received".equals(selected));
            boolean isSettlement = (isIncome && "Debt Repaid".equals(selected)) || (!isIncome && "Debt Returned".equals(selected));
            boolean settlementOfBorrowed = !isIncome && "Debt Returned".equals(selected);
            person.setVisibility(isNewDebt ? View.VISIBLE : View.GONE);
            debtPicker.setVisibility(isSettlement ? View.VISIBLE : View.GONE);
            if (isSettlement) {
                debtIds.clear();
                java.util.ArrayList<String> labels = new java.util.ArrayList<>();
                JSONArray all = getDebts();
                for (int i=0;i<all.length();i++) {
                    JSONObject d = all.optJSONObject(i); if (d == null) continue;
                    double rem = d.optDouble("remaining", d.optDouble("amount",0));
                    boolean isBorrowedRecord = "BORROWED".equals(d.optString("direction", "LENT"));
                    if (rem > 0.009 && isBorrowedRecord == settlementOfBorrowed) {
                        debtIds.add(d.optString("id"));
                        labels.add(d.optString("person") + " · " + money(rem) + " ബാക്കി");
                    }
                }
                if (labels.isEmpty()) labels.add("ബാക്കി കടമില്ല");
                debtPicker.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,labels));
            }
        };
        category.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) { updateSpecialFields.run(); }
            public void onNothingSelected(android.widget.AdapterView<?> parent) { updateSpecialFields.run(); }
        });
        types.setOnCheckedChangeListener((group, checkedId) -> {
            String[] options=checkedId==income.getId()?incomeCategories:expenseCategories;
            category.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,options));
            updateSpecialFields.run();
        });

        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("New transaction").setView(form)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",null).create();
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            double value;
            try { value=Double.parseDouble(amount.getText().toString().trim()); if(value<=0||Double.isInfinite(value)||Double.isNaN(value))throw new Exception(); }
            catch(Exception e){amount.setError("Enter a valid amount");return;}
            boolean isIncome = income.isChecked();
            String selectedCategory = categoryInternalName(String.valueOf(category.getSelectedItem()));
            JSONObject o=new JSONObject();
            try {
                String accountValue=account.getSelectedItemPosition()==0?"Cash":"Bank";
                String dateValue=new SimpleDateFormat("dd MMM yyyy",Locale.getDefault()).format(new Date());
                boolean newLentDebt = !isIncome && "Debt".equals(selectedCategory);
                boolean newBorrowedDebt = isIncome && "Debt Received".equals(selectedCategory);
                boolean settleLentDebt = isIncome && "Debt Repaid".equals(selectedCategory);
                boolean settleBorrowedDebt = !isIncome && "Debt Returned".equals(selectedCategory);
                if (newLentDebt || newBorrowedDebt) {
                    String otherPerson=person.getText().toString().trim();
                    if (otherPerson.isEmpty()) { person.setError("വ്യക്തിയുടെ പേര് നൽകുക"); return; }
                    String debtId=String.valueOf(System.currentTimeMillis());
                    JSONObject debt=new JSONObject();
                    debt.put("id",debtId); debt.put("person",otherPerson); debt.put("amount",value);
                    debt.put("remaining",value); debt.put("account",accountValue); debt.put("date",dateValue);
                    debt.put("direction",newBorrowedDebt ? "BORROWED" : "LENT");
                    getDebts().put(debt); saveDebts(getDebts()); o.put("debtId",debtId);
                }
                if (settleLentDebt || settleBorrowedDebt) {
                    if (debtIds.isEmpty() || debtPicker.getSelectedItemPosition()<0 || debtPicker.getSelectedItemPosition()>=debtIds.size()) {
                        Toast.makeText(this,"തിരഞ്ഞെടുക്കാൻ ബാക്കി കടമില്ല.",Toast.LENGTH_SHORT).show(); return;
                    }
                    String debtId=debtIds.get(debtPicker.getSelectedItemPosition());
                    JSONObject selectedDebt=null;
                    for(int i=0;i<getDebts().length();i++){JSONObject d=getDebts().optJSONObject(i);if(d!=null&&debtId.equals(d.optString("id"))){selectedDebt=d;break;}}
                    if(selectedDebt==null){Toast.makeText(this,"കടത്തിന്റെ രേഖ കണ്ടെത്താനായില്ല.",Toast.LENGTH_SHORT).show();return;}
                    boolean selectedIsBorrowed = "BORROWED".equals(selectedDebt.optString("direction", "LENT"));
                    if (selectedIsBorrowed != settleBorrowedDebt) {
                        Toast.makeText(this,"ശരിയായ കടത്തിന്റെ രേഖ തിരഞ്ഞെടുക്കുക.",Toast.LENGTH_SHORT).show(); return;
                    }
                    double remaining=selectedDebt.optDouble("remaining",selectedDebt.optDouble("amount",0));
                    if(value>remaining+0.009){amount.setError("ബാക്കിയുള്ള കടത്തേക്കാൾ കൂടുതൽ തുക നൽകാനാവില്ല: "+money(remaining));return;}
                    double newRemaining = Math.max(0, remaining - value);
                    if (newRemaining <= 0.009) {
                        JSONArray debtRecords = getDebts();
                        for (int i = debtRecords.length() - 1; i >= 0; i--) {
                            JSONObject record = debtRecords.optJSONObject(i);
                            if (record != null && debtId.equals(record.optString("id"))) {
                                debtRecords.remove(i);
                                break;
                            }
                        }
                    } else {
                        selectedDebt.put("remaining", newRemaining);
                        selectedDebt.put("lastPaid", dateValue);
                    }
                    saveDebts(getDebts()); o.put("debtId",debtId);
                }
                o.put("type",isIncome?"Income":"Expense"); o.put("amount",value);
                o.put("account",accountValue); o.put("category",selectedCategory);
                o.put("note",note.getText().toString().trim()); o.put("date",dateValue);
                o.put("created",System.currentTimeMillis()); transactions.put(o); save(); refresh(); dialog.dismiss();
            } catch(Exception ignored) { Toast.makeText(this,"Could not save transaction.",Toast.LENGTH_SHORT).show(); }
        }));
        dialog.show();
    }

}