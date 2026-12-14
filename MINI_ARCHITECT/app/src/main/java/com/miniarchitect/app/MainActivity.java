package com.miniarchitect.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.*;
import android.os.Bundle;
import android.content.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private final ArrayList<Room> rooms = new ArrayList<>();
    private PlanView planView;
    private TextView info;
    private boolean threeD = false;
    private int nextType = 0;
    private int selected = 0;
    private static final String PREFS = "mini_architect";
    private static final String KEY_PLAN = "saved_plan";

    private static class Room {
        String name;
        float x, y, w, h;
        int color;
        Room(String n, float x, float y, float w, float h, int c) {
            name=n; this.x=x; this.y=y; this.w=w; this.h=h; color=c;
        }
        JSONObject json() throws Exception {
            JSONObject o=new JSONObject();
            o.put("name",name); o.put("x",x); o.put("y",y);
            o.put("w",w); o.put("h",h); o.put("color",color);
            return o;
        }
    }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(18,35,31));
        getWindow().setNavigationBarColor(Color.rgb(18,35,31));
        getWindow().getDecorView().setSystemUiVisibility(0);
        loadPlan();
        if (rooms.isEmpty()) starterPlan();
        buildUi();
    }

    private void starterPlan() {
        rooms.clear();
        rooms.add(new Room("Living Room",100,110,310,230,0xFFE9D5B0));
        rooms.add(new Room("Bedroom",430,110,250,230,0xFFD8C6EA));
        rooms.add(new Room("Kitchen",100,390,250,180,0xFFBFDCCB));
        rooms.add(new Room("Bathroom",390,390,150,180,0xFFB9DDE5));
        selected=0;
    }

    private int dp(float v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }

    private void buildUi() {
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(245,247,244));
        setContentView(root);

        LinearLayout header=new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(18),dp(14),dp(18),dp(12));
        header.setBackgroundColor(Color.rgb(18,35,31));
        TextView title=new TextView(this);
        title.setText("MINI ARCHITECT");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setTypeface(null,1);
        header.addView(title);
        TextView sub=new TextView(this);
        sub.setText("Design your space  •  Plan it. Shape it. See it.");
        sub.setTextColor(0xFFB7C9C0);
        sub.setTextSize(12);
        header.addView(sub);
        root.addView(header);

        HorizontalScrollView tools=new HorizontalScrollView(this);
        tools.setHorizontalScrollBarEnabled(false);
        LinearLayout bar=new LinearLayout(this);
        bar.setPadding(dp(8),dp(8),dp(8),dp(8));
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(Color.WHITE);
        tools.addView(bar);
        addButton(bar,"＋ Room",()->addRoom());
        addButton(bar,"2D / 3D",()->{threeD=!threeD; refresh();});
        addButton(bar,"Rotate",()->resizeRotate());
        addButton(bar,"W +",()->resize(25,0));
        addButton(bar,"W −",()->resize(-25,0));
        addButton(bar,"H +",()->resize(0,25));
        addButton(bar,"H −",()->resize(0,-25));
        addButton(bar,"Rename",()->renameRoom());
        addButton(bar,"Delete",()->deleteRoom());
        root.addView(tools);

        info=new TextView(this);
        info.setTextColor(0xFF34443D);
        info.setTextSize(12);
        info.setPadding(dp(14),dp(8),dp(14),dp(8));
        info.setBackgroundColor(0xFFEAF0EC);
        root.addView(info);

        planView=new PlanView(this);
        root.addView(planView,new LinearLayout.LayoutParams(-1,0,1));

        HorizontalScrollView bottomScroll=new HorizontalScrollView(this);
        bottomScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout bottom=new LinearLayout(this);
        bottom.setPadding(dp(8),dp(8),dp(8),dp(8));
        bottom.setBackgroundColor(Color.WHITE);
        bottomScroll.addView(bottom);
        addButton(bottom,"Save",()->savePlan());
        addButton(bottom,"Export PNG",()->exportPlan());
        addButton(bottom,"New Plan",()->newPlan());
        root.addView(bottom);
        refresh();
    }

    private void addButton(LinearLayout parent,String label,Runnable action) {
        Button b=new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF245B49));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,dp(44));
        p.setMargins(dp(4),0,dp(4),0);
        parent.addView(b,p);
        b.setOnClickListener(v->action.run());
    }

    private void refresh() {
        if (info!=null) {
            String mode=threeD?"3D preview":"2D floor plan";
            String chosen=rooms.isEmpty()?"No room selected":rooms.get(Math.max(0,Math.min(selected,rooms.size()-1))).name;
            info.setText(mode+"   •   "+rooms.size()+" rooms   •   Selected: "+chosen+
                    (threeD?"":"   •   Drag rooms to move"));
        }
        if(planView!=null) planView.invalidate();
    }

    private void addRoom() {
        String[] types={"Bedroom","Living Room","Kitchen","Bathroom","Dining Room","Study Room"};
        String[] names={"Bedroom","Living Room","Kitchen","Bathroom","Dining Room","Study Room"};
        new AlertDialog.Builder(this).setTitle("Add a room")
                .setItems(types,(d,which)->{
                    float[][] sizes={{220,200},{280,220},{220,180},{140,150},{220,180},{180,160}};
                    int[] colors={0xFFD8C6EA,0xFFE9D5B0,0xFFBFDCCB,0xFFB9DDE5,0xFFF0D5A8,0xFFD1DCEB};
                    float x=100+(rooms.size()%3)*100;
                    float y=100+(rooms.size()%3)*80;
                    rooms.add(new Room(names[which],x,y,sizes[which][0],sizes[which][1],colors[which]));
                    selected=rooms.size()-1; refresh();
                }).show();
    }

    private Room current() {
        if(rooms.isEmpty()) return null;
        selected=Math.max(0,Math.min(selected,rooms.size()-1));
        return rooms.get(selected);
    }
    private void resize(float dw,float dh) {
        Room r=current(); if(r==null)return;
        r.w=Math.max(90,Math.min(500,r.w+dw));
        r.h=Math.max(90,Math.min(420,r.h+dh));
        refresh();
    }
    private void resizeRotate() {
        Room r=current(); if(r==null)return;
        float t=r.w;r.w=r.h;r.h=t;refresh();
    }
    private void renameRoom() {
        Room r=current(); if(r==null)return;
        EditText input=new EditText(this);input.setSingleLine(true);input.setText(r.name);
        new AlertDialog.Builder(this).setTitle("Room name").setView(input)
                .setPositiveButton("Save",(d,w)->{String s=input.getText().toString().trim();if(!s.isEmpty())r.name=s;refresh();})
                .setNegativeButton("Cancel",null).show();
    }
    private void deleteRoom() {
        if(rooms.isEmpty())return;
        new AlertDialog.Builder(this).setTitle("Delete "+current().name+"?")
                .setMessage("This room will be removed from the floor plan.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Delete",(d,w)->{rooms.remove(selected);selected=Math.max(0,selected-1);refresh();}).show();
    }
    private void newPlan() {
        new AlertDialog.Builder(this).setTitle("Start a new plan?")
                .setMessage("The current plan will be replaced. Save it first if you need it.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("New plan",(d,w)->{starterPlan();threeD=false;refresh();}).show();
    }

    private void savePlan() {
        try {
            JSONArray a=new JSONArray();
            for(Room r:rooms)a.put(r.json());
            getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(KEY_PLAN,a.toString()).apply();
            Toast.makeText(this,"Project saved on this device",Toast.LENGTH_SHORT).show();
        } catch(Exception e) { Toast.makeText(this,"Could not save project",Toast.LENGTH_SHORT).show(); }
    }
    private void loadPlan() {
        try {
            String s=getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY_PLAN,null);
            if(s==null)return;
            JSONArray a=new JSONArray(s);
            for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);
                rooms.add(new Room(o.optString("name","Room"),(float)o.optDouble("x",100),
                        (float)o.optDouble("y",100),(float)o.optDouble("w",200),
                        (float)o.optDouble("h",180),o.optInt("color",0xFFE9D5B0)));
            }
        } catch(Exception ignored) { rooms.clear(); }
    }

    private void exportPlan() {
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 72);
            return;
        }
        try {
            Bitmap bitmap=Bitmap.createBitmap(1800,1300,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(bitmap);
            c.drawColor(Color.rgb(248,249,246));
            float oldScale=planView.scale, oldOx=planView.ox, oldOy=planView.oy;
            planView.drawPlan(c,1800,1300);
            planView.scale=oldScale; planView.ox=oldOx; planView.oy=oldOy;
            String filename="MiniArchitect_"+System.currentTimeMillis()+".png";
            ContentValues values=new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,filename);
            values.put(MediaStore.Images.Media.MIME_TYPE,"image/png");
            if(Build.VERSION.SDK_INT>=29) values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/MiniArchitect");
            Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new Exception("MediaStore insert failed");
            OutputStream out=getContentResolver().openOutputStream(uri);
            if(out==null)throw new Exception("Output stream unavailable");
            bitmap.compress(Bitmap.CompressFormat.PNG,100,out);
            out.close();bitmap.recycle();
            Toast.makeText(this,"PNG exported to Pictures / MiniArchitect",Toast.LENGTH_LONG).show();
        } catch(Exception e) {
            Toast.makeText(this,"Export failed: "+e.getMessage(),Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 72) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) exportPlan();
            else Toast.makeText(this, "Storage permission is needed to export the PNG.", Toast.LENGTH_LONG).show();
        }
    }

    private class PlanView extends View {
        Paint p=new Paint(3);
        float scale=1,ox=0,oy=0,lastX,lastY;
        boolean dragging=false;
        int bg=0xFFF7F8F5;
        PlanView(Context c){super(c);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            drawPlan(canvas,getWidth(),getHeight());
        }
        void drawPlan(Canvas c,int width,int height) {
            c.save();
            c.drawColor(bg);
            if(threeD) draw3D(c,width,height); else draw2D(c,width,height);
            c.restore();
        }
        void setup(Canvas c,int width,int height) {
            scale=Math.min((width-dp(36))/1100f,(height-dp(36))/820f);
            scale=Math.max(0.25f,scale);
            ox=(width-1100*scale)/2f;oy=(height-820*scale)/2f;
            c.translate(ox,oy);c.scale(scale,scale);
        }
        void draw2D(Canvas c,int width,int height) {
            c.save();
            setup(c,width,height);
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawRoundRect(0,0,1100,820,24,24,p);
            p.setColor(0xFFE6ECE7);p.setStrokeWidth(1);p.setStyle(Paint.Style.STROKE);
            for(int x=0;x<=1100;x+=25)c.drawLine(x,0,x,820,p);
            for(int y=0;y<=820;y+=25)c.drawLine(0,y,1100,y,p);
            p.setStyle(Paint.Style.FILL);
            for(int i=0;i<rooms.size();i++) {
                Room r=rooms.get(i);
                p.setColor(r.color);c.drawRect(r.x,r.y,r.x+r.w,r.y+r.h,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(i==selected?9:6);
                p.setColor(i==selected?0xFF176B50:0xFF35463E);
                c.drawRect(r.x,r.y,r.x+r.w,r.y+r.h,p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF26372F);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(25);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
                c.drawText(r.name,r.x+r.w/2,r.y+r.h/2-4,p);
                p.setTextSize(17);p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));
                c.drawText(Math.round(r.w/10f*10)+" × "+Math.round(r.h/10f*10)+" cm",r.x+r.w/2,r.y+r.h/2+25,p);
                if(i==selected){p.setColor(0xFF176B50);c.drawCircle(r.x+r.w,r.y+r.h,11,p);}
            }
            p.setColor(0xFF63736A);p.setTextSize(18);p.setTextAlign(Paint.Align.LEFT);
            c.drawText("2D FLOOR PLAN  •  GRID 25",25,795,p);
            c.restore();
        }
        void poly(Canvas c,float[] pts,int color,Paint.Style style,float sw) {
            Path path=new Path();path.moveTo(pts[0],pts[1]);
            for(int i=2;i<pts.length;i+=2)path.lineTo(pts[i],pts[i+1]);
            path.close();p.setColor(color);p.setStyle(style);p.setStrokeWidth(sw);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
        }
        void draw3D(Canvas c,int width,int height) {
            c.save();
            float s=Math.min((width-70)/1050f,(height-80)/760f);
            s=Math.max(.25f,s);c.translate(width/2f,height*.48f);c.scale(s,s);
            p.setStyle(Paint.Style.FILL);
            // Soft ground shadow and isometric base
            poly(c,new float[]{-480,130,0,-110,480,130,0,370},0xFFE5EAE5,Paint.Style.FILL,1);
            for(int i=0;i<rooms.size();i++) {
                Room r=rooms.get(i);
                float x=(r.x-400)*.62f-(r.y-330)*.62f;
                float y=(r.x-400)*.31f+(r.y-330)*.31f;
                float w=r.w*.62f,h=r.h*.62f,wall=95;
                float[] top={x,y,x+w,y+w*.5f,x+w-h,y+w*.5f+h*.5f,x-h,y+h*.5f};
                float[] left={top[0],top[1],top[2],top[3],top[2],top[3]+wall,top[0],top[1]+wall};
                float[] right={top[2],top[3],top[4],top[5],top[4],top[5]+wall,top[2],top[3]+wall};
                poly(c,left,shade(r.color,.72f),Paint.Style.FILL,1);
                poly(c,right,shade(r.color,.58f),Paint.Style.FILL,1);
                poly(c,top,r.color,Paint.Style.FILL,1);
                poly(c,top,0xFF35463E,Paint.Style.STROKE,i==selected?7:3);
                p.setColor(0xFF24352D);p.setTextSize(23);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);
                c.drawText(r.name,x+(w-h)/2,y+(w+h)*.25f-4,p);
                p.setTextSize(15);p.setTypeface(Typeface.DEFAULT);
                c.drawText(Math.round(r.w)+" × "+Math.round(r.h),x+(w-h)/2,y+(w+h)*.25f+20,p);
            }
            p.setColor(0xFF52645A);p.setTextSize(20);p.setTextAlign(Paint.Align.CENTER);
            c.drawText("ISOMETRIC 3D PREVIEW",0,440,p);
            c.restore();
        }
        int shade(int color,float factor) {
            return Color.rgb((int)(Color.red(color)*factor),(int)(Color.green(color)*factor),(int)(Color.blue(color)*factor));
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if(threeD) {
                if(e.getAction()==MotionEvent.ACTION_UP){selectNearest3D(e.getX(),e.getY());return true;}
                return true;
            }
            float wx=(e.getX()-ox)/scale,wy=(e.getY()-oy)/scale;
            if(e.getAction()==MotionEvent.ACTION_DOWN) {
                lastX=wx;lastY=wy;dragging=false;
                for(int i=rooms.size()-1;i>=0;i--){
                    Room r=rooms.get(i);
                    if(wx>=r.x-12&&wx<=r.x+r.w+12&&wy>=r.y-12&&wy<=r.y+r.h+12){
                        selected=i;dragging=true;invalidate();refreshInfoOnly();return true;
                    }
                }
                return true;
            } else if(e.getAction()==MotionEvent.ACTION_MOVE) {
                Room r=current();
                if(dragging && r!=null && (wx>=0&&wx<=1100&&wy>=0&&wy<=820)){
                    r.x=Math.max(0,Math.min(1100-r.w,r.x+(wx-lastX)));
                    r.y=Math.max(0,Math.min(820-r.h,r.y+(wy-lastY)));
                    lastX=wx;lastY=wy;invalidate();
                }
                return true;
            } else if(e.getAction()==MotionEvent.ACTION_UP) {dragging=false;refresh();return true;}
            return true;
        }
        void selectNearest3D(float sx,float sy) {
            if(rooms.isEmpty())return;
            float s=Math.min((getWidth()-70)/1050f,(getHeight()-80)/760f);
            s=Math.max(.25f,s);
            float best=Float.MAX_VALUE;int idx=0;
            for(int i=0;i<rooms.size();i++){
                Room r=rooms.get(i);
                float x=getWidth()/2f+((r.x-400)*.62f-(r.y-330)*.62f)*s;
                float y=getHeight()*.48f+((r.x-400)*.31f+(r.y-330)*.31f)*s;
                float d=(sx-x)*(sx-x)+(sy-y)*(sy-y);
                if(d<best){best=d;idx=i;}
            }
            selected=idx;refresh();
        }
        void refreshInfoOnly() {
            if(info!=null)info.setText("2D floor plan   •   "+rooms.size()+" rooms   •   Selected: "+current().name+"   •   Drag to move");
        }
    }
}