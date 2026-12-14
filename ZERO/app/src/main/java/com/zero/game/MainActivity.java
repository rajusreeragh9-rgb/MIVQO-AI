package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(22, 131, 74);
    private static final int DARK = Color.rgb(20, 48, 37);
    private static final int BG = Color.rgb(246, 248, 246);
    private static final int MUTED = Color.rgb(105, 119, 110);
    private android.content.SharedPreferences prefs;
    private LinearLayout root, content, nav;
    private String currentPage = "Dashboard";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("mivqo_admin", MODE_PRIVATE);
        getWindow().setStatusBarColor(DARK);
        getWindow().setNavigationBarColor(DARK);
        showAuth();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private JSONArray products() { try { return new JSONArray(prefs.getString("products", "[]")); } catch(Exception e) { return new JSONArray(); } }
    private JSONArray orders() { try { return new JSONArray(prefs.getString("orders", "[]")); } catch(Exception e) { return new JSONArray(); } }
    private void saveArray(String key, JSONArray a) { prefs.edit().putString(key, a.toString()).apply(); }
    private String hash(String s) {
        try {
            byte[] b = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder out = new StringBuilder();
            for(byte x:b) out.append(String.format("%02x", x));
            return out.toString();
        } catch(Exception e) { return s; }
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private GradientDrawableLike shape(int color, int radius) {
        return new GradientDrawableLike(color, dp(radius));
    }
    private static class GradientDrawableLike extends android.graphics.drawable.GradientDrawable {
        GradientDrawableLike(int color, int radius) { setColor(color); setCornerRadius(radius); }
    }
    private LinearLayout vertical() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v, int all) { v.setPadding(dp(all),dp(all),dp(all),dp(all)); }
    private LinearLayout.LayoutParams lp(int w,int h) { return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h)); }

    private void showAuth() {
        LinearLayout page = vertical(); page.setGravity(Gravity.CENTER); page.setPadding(dp(28),dp(30),dp(28),dp(30)); page.setBackgroundColor(BG);
        TextView brand = text("MIVQO", 32, GREEN, true); brand.setGravity(Gravity.CENTER); page.addView(brand);
        TextView sub = text("ADMIN PANEL", 12, MUTED, true); sub.setLetterSpacing(.18f); sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = lp(-1,-2); sp.topMargin=dp(5); page.addView(sub,sp);
        View gap = new View(this); page.addView(gap,lp(1,34));
        boolean setup = prefs.getString("pin_hash", null)==null;
        TextView title = text(setup ? "Create your admin PIN" : "Welcome back", 21, DARK, true); title.setGravity(Gravity.CENTER); page.addView(title);
        TextView hint = text(setup ? "Set a 4–8 digit PIN to protect this panel." : "Enter your admin PIN to continue.", 14, MUTED, false); hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp=lp(-1,-2); hp.topMargin=dp(8); page.addView(hint,hp);
        EditText pin = new EditText(this); pin.setSingleLine(true); pin.setGravity(Gravity.CENTER); pin.setTextSize(22); pin.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD); pin.setHint("••••"); pin.setLetterSpacing(.25f);
        LinearLayout.LayoutParams pp=lp(-1,56); pp.topMargin=dp(24); page.addView(pin,pp);
        EditText confirm = new EditText(this);
        if(setup) { confirm.setSingleLine(true); confirm.setGravity(Gravity.CENTER); confirm.setTextSize(18); confirm.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD); confirm.setHint("Confirm PIN"); LinearLayout.LayoutParams cp=lp(-1,54); cp.topMargin=dp(10); page.addView(confirm,cp); }
        Button go = new Button(this); go.setText(setup ? "Create PIN" : "Unlock Admin"); go.setAllCaps(false); go.setTextColor(Color.WHITE); go.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN));
        LinearLayout.LayoutParams gp=lp(-1,52); gp.topMargin=dp(20); page.addView(go,gp);
        go.setOnClickListener(v -> {
            String p=pin.getText().toString().trim();
            if(setup) {
                if(p.length()<4 || p.length()>8) { toast("PIN must contain 4 to 8 digits."); return; }
                if(!p.equals(confirm.getText().toString().trim())) { toast("PINs do not match."); return; }
                prefs.edit().putString("pin_hash",hash(p)).apply(); showAuth();
            } else {
                if(hash(p).equals(prefs.getString("pin_hash",""))) showDashboard();
                else toast("Incorrect PIN.");
            }
        });
        setContentView(page);
    }

    private void showDashboard() { currentPage="Dashboard"; buildShell(); showHome(); }
    private void buildShell() {
        root=vertical(); root.setBackgroundColor(BG);
        LinearLayout header=horizontal(); header.setBackgroundColor(DARK); header.setPadding(dp(20),dp(17),dp(20),dp(17));
        LinearLayout names=vertical(); TextView logo=text("MIVQO",22,Color.WHITE,true); TextView label=text("ADMIN PANEL",10,0xFFB8D8C4,true); label.setLetterSpacing(.15f); names.addView(logo); names.addView(label); header.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        TextView lock=text("LOCK",12,Color.WHITE,true); lock.setPadding(dp(12),dp(10),dp(4),dp(10)); lock.setOnClickListener(v->showAuth()); header.addView(lock); root.addView(header);
        content=vertical(); ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true); scroll.addView(content); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        nav=horizontal(); nav.setBackgroundColor(Color.WHITE); nav.setPadding(dp(6),dp(7),dp(6),dp(7));
        addNav("Home","Dashboard"); addNav("Products","Products"); addNav("Orders","Orders"); addNav("Settings","Settings");
        root.addView(nav,lp(-1,64)); setContentView(root);
    }
    private void addNav(String label,String page) {
        LinearLayout item=vertical(); item.setGravity(Gravity.CENTER); TextView t=text(label,11,page.equals(currentPage)?GREEN:MUTED,true); t.setGravity(Gravity.CENTER);
        item.addView(t); item.setOnClickListener(v->{ currentPage=page; buildShell(); if(page.equals("Dashboard"))showHome(); else if(page.equals("Products"))showProducts(); else if(page.equals("Orders"))showOrders(); else showSettings(); });
        nav.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void heading(String title,String subtitle) {
        TextView h=text(title,24,DARK,true); LinearLayout.LayoutParams p=lp(-1,-2); p.topMargin=dp(22); content.addView(h,p);
        TextView s=text(subtitle,13,MUTED,false); LinearLayout.LayoutParams q=lp(-1,-2); q.topMargin=dp(5); content.addView(s,q);
    }
    private LinearLayout card() {
        LinearLayout c=vertical(); c.setPadding(dp(16),dp(16),dp(16),dp(16)); c.setBackground(shape(Color.WHITE,16));
        LinearLayout.LayoutParams p=lp(-1,-2); p.topMargin=dp(12); content.addView(c,p); return c;
    }
    private void showHome() {
        content.setPadding(dp(18),dp(2),dp(18),dp(18)); heading("Dashboard","Your store overview");
        JSONArray ps=products(), os=orders(); int pending=0;
        for(int i=0;i<os.length();i++) if("Pending".equals(os.optJSONObject(i).optString("status"))) pending++;
        statCard("TOTAL PRODUCTS",String.valueOf(ps.length()),"Products saved on this device");
        statCard("TOTAL ORDERS",String.valueOf(os.length()),"Orders entered in this admin app");
        statCard("PENDING ORDERS",String.valueOf(pending),"Orders waiting for processing");
        LinearLayout c=card(); c.addView(text("Quick actions",17,DARK,true));
        actionButton(c,"＋  Add a product",()->productDialog(-1));
        actionButton(c,"＋  Add an order",()->orderDialog());
        LinearLayout note=card(); note.addView(text("Local storage",15,DARK,true));
        TextView n=text("Products and orders are stored on this phone only. This version does not connect to the MIVQO website or receive customer orders automatically.",13,MUTED,false); n.setPadding(0,dp(8),0,0); note.addView(n);
    }
    private void statCard(String label,String value,String detail) {
        LinearLayout c=card(); c.addView(text(label,11,MUTED,true)); TextView v=text(value,30,DARK,true); LinearLayout.LayoutParams p=lp(-1,-2); p.topMargin=dp(5); c.addView(v,p); TextView d=text(detail,12,MUTED,false); c.addView(d);
    }
    private void actionButton(LinearLayout parent,String label,Runnable action) {
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextColor(GREEN); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFEAF4ED));
        LinearLayout.LayoutParams p=lp(-1,48); p.topMargin=dp(10); parent.addView(b,p); b.setOnClickListener(v->action.run());
    }
    private void showProducts() {
        content.setPadding(dp(18),dp(2),dp(18),dp(18)); heading("Products","Manage your product list");
        Button add=new Button(this); add.setText("+ Add product"); add.setAllCaps(false); add.setTextColor(Color.WHITE); add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN)); LinearLayout.LayoutParams ap=lp(-1,50); ap.topMargin=dp(16); content.addView(add,ap); add.setOnClickListener(v->productDialog(-1));
        JSONArray a=products();
        if(a.length()==0) emptyState("No products yet","Add your first product to start building your catalogue.");
        for(int i=0;i<a.length();i++) {
            JSONObject p=a.optJSONObject(i); if(p==null)continue;
            final int index=i; LinearLayout c=card(); LinearLayout row=horizontal(); LinearLayout info=vertical(); info.addView(text(p.optString("name","Untitled product"),16,DARK,true)); info.addView(text("₹"+p.optString("price","0")+"  •  Stock: "+p.optString("stock","0"),13,MUTED,false)); row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            TextView edit=text("EDIT",11,GREEN,true); edit.setPadding(dp(10),dp(12),dp(5),dp(12)); edit.setOnClickListener(v->productDialog(index)); row.addView(edit);
            TextView del=text("DELETE",11,0xFFB33B3B,true); del.setPadding(dp(8),dp(12),0,dp(12)); del.setOnClickListener(v->confirmDeleteProduct(index)); row.addView(del); c.addView(row);
            if(!p.optString("description","").isEmpty()) { TextView desc=text(p.optString("description"),12,MUTED,false); LinearLayout.LayoutParams d=lp(-1,-2); d.topMargin=dp(8); c.addView(desc,d); }
        }
    }
    private void emptyState(String title,String message) {
        LinearLayout c=card(); c.setGravity(Gravity.CENTER); TextView t=text(title,16,DARK,true); t.setGravity(Gravity.CENTER); c.addView(t); TextView m=text(message,13,MUTED,false); m.setGravity(Gravity.CENTER); LinearLayout.LayoutParams p=lp(-1,-2); p.topMargin=dp(6); c.addView(m,p);
    }
    private EditText field(LinearLayout box,String hint,String value,int type) {
        EditText e=new EditText(this); e.setSingleLine(type!=InputType.TYPE_CLASS_TEXT); e.setTextSize(15); e.setHint(hint); e.setInputType(type); if(value!=null)e.setText(value);
        LinearLayout.LayoutParams p=lp(-1,52); p.topMargin=dp(5); box.addView(e,p); return e;
    }
    private void productDialog(int index) {
        JSONObject old=index>=0?products().optJSONObject(index):null;
        LinearLayout form=vertical(); form.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText name=field(form,"Product name",old==null?"":old.optString("name"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText price=field(form,"Price (₹)",old==null?"":old.optString("price"),InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText stock=field(form,"Stock quantity",old==null?"":old.optString("stock"),InputType.TYPE_CLASS_NUMBER);
        EditText desc=field(form,"Description (optional)",old==null?"":old.optString("description"),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new AlertDialog.Builder(this).setTitle(index<0?"Add product":"Edit product").setView(form)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
                if(name.getText().toString().trim().isEmpty()){toast("Enter a product name.");return;}
                JSONArray a=products(); JSONObject p=old==null?new JSONObject():old;
                try { p.put("name",name.getText().toString().trim()); p.put("price",price.getText().toString().trim().isEmpty()?"0":price.getText().toString().trim()); p.put("stock",stock.getText().toString().trim().isEmpty()?"0":stock.getText().toString().trim()); p.put("description",desc.getText().toString().trim()); if(old==null)a.put(p); saveArray("products",a); currentPage="Products"; buildShell(); showProducts(); }
                catch(Exception e){toast("Could not save product.");}
            }).show();
    }
    private void confirmDeleteProduct(int index) {
        new AlertDialog.Builder(this).setTitle("Delete product?").setMessage("This product will be removed from this device.")
            .setNegativeButton("Cancel",null).setPositiveButton("Delete",(d,w)->{JSONArray a=products(); a.remove(index); saveArray("products",a); buildShell(); showProducts();}).show();
    }
    private void showOrders() {
        content.setPadding(dp(18),dp(2),dp(18),dp(18)); heading("Orders","Track orders entered in this app");
        Button add=new Button(this); add.setText("+ Add order"); add.setAllCaps(false); add.setTextColor(Color.WHITE); add.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN)); LinearLayout.LayoutParams p=lp(-1,50); p.topMargin=dp(16); content.addView(add,p); add.setOnClickListener(v->orderDialog());
        JSONArray a=orders(); if(a.length()==0)emptyState("No orders yet","Orders will appear here after you add them manually.");
        for(int i=0;i<a.length();i++) {
            JSONObject o=a.optJSONObject(i); if(o==null)continue; final int index=i;
            LinearLayout c=card(); c.addView(text(o.optString("customer","Customer"),16,DARK,true));
            TextView detail=text(o.optString("item","Order")+"  •  ₹"+o.optString("amount","0"),13,MUTED,false); LinearLayout.LayoutParams dp1=lp(-1,-2); dp1.topMargin=dp(5); c.addView(detail,dp1);
            LinearLayout row=horizontal(); TextView status=text("Status: "+o.optString("status","Pending"),12,GREEN,true); row.addView(status,new LinearLayout.LayoutParams(0,-2,1));
            Button update=new Button(this); update.setText("Update"); update.setAllCaps(false); update.setTextSize(11); update.setOnClickListener(v->cycleOrderStatus(index)); row.addView(update); c.addView(row);
        }
    }
    private void orderDialog() {
        LinearLayout form=vertical(); form.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText customer=field(form,"Customer name","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText item=field(form,"Product / order details","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText amount=field(form,"Amount (₹)","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new AlertDialog.Builder(this).setTitle("Add order manually").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            if(customer.getText().toString().trim().isEmpty()){toast("Enter customer name.");return;}
            try { JSONObject o=new JSONObject(); o.put("customer",customer.getText().toString().trim()); o.put("item",item.getText().toString().trim()); o.put("amount",amount.getText().toString().trim().isEmpty()?"0":amount.getText().toString().trim()); o.put("status","Pending"); JSONArray a=orders(); a.put(o); saveArray("orders",a); currentPage="Orders"; buildShell(); showOrders(); }
            catch(Exception e){toast("Could not save order.");}
        }).show();
    }
    private void cycleOrderStatus(int index) {
        JSONArray a=orders(); JSONObject o=a.optJSONObject(index); if(o==null)return;
        String s=o.optString("status","Pending"); String next=s.equals("Pending")?"Processing":s.equals("Processing")?"Shipped":s.equals("Shipped")?"Delivered":"Pending";
        try{o.put("status",next); saveArray("orders",a); buildShell(); showOrders();}catch(Exception e){toast("Could not update order.");}
    }
    private void showSettings() {
        content.setPadding(dp(18),dp(2),dp(18),dp(18)); heading("Settings","Admin app preferences");
        LinearLayout c=card(); c.addView(text("Security",16,DARK,true)); actionButton(c,"Change admin PIN",()->changePin());
        LinearLayout info=card(); info.addView(text("About MIVQO Admin",16,DARK,true)); TextView t=text("Version 1.0\nStandalone admin panel\nData is saved locally on this device.",13,MUTED,false); t.setPadding(0,dp(8),0,0); info.addView(t);
        LinearLayout danger=card(); danger.addView(text("Data management",16,DARK,true)); actionButton(danger,"Clear all local data",()->new AlertDialog.Builder(this).setTitle("Clear all data?").setMessage("This permanently deletes all products and orders saved in this app.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{prefs.edit().remove("products").remove("orders").apply();buildShell();showSettings();}).show());
    }
    private void changePin() {
        LinearLayout form=vertical(); form.setPadding(dp(20),dp(8),dp(20),dp(4));
        EditText old=field(form,"Current PIN","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        EditText fresh=field(form,"New PIN (4–8 digits)","",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this).setTitle("Change admin PIN").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{
            String a=old.getText().toString(),b=fresh.getText().toString();
            if(!hash(a).equals(prefs.getString("pin_hash",""))){toast("Current PIN is incorrect.");return;}
            if(b.length()<4||b.length()>8){toast("New PIN must be 4 to 8 digits.");return;}
            prefs.edit().putString("pin_hash",hash(b)).apply(); toast("PIN updated.");
        }).show();
    }
    private void toast(String s) { Toast.makeText(this,s,Toast.LENGTH_SHORT).show(); }
    @Override public void onBackPressed() { if(!"Dashboard".equals(currentPage)){currentPage="Dashboard";buildShell();showHome();} else super.onBackPressed(); }
}