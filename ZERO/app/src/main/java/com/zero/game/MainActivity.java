package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;

public class MainActivity extends Activity {
    private static final int FLOOR_W = 360, FLOOR_H = 520, GRID = 10;
    private final ArrayList<Room> rooms = new ArrayList<>();
    private PlanView plan;
    private TextView status;
    private boolean mode3D = false;
    private int selected = -1;
    private int nextId = 1;
    private SharedPreferences prefs;

    private static class Room {
        String name;
        float x, y, w, h;
        int color;
        Room(String n, float px, float py, float pw, float ph, int c) {
            name=n; x=px; y=py; w=pw; h=ph; color=c;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF142721);
        getWindow().setNavigationBarColor(0xFF142721);
        prefs=getSharedPreferences("zero_architect",MODE_PRIVATE);
        if (!loadPlan()) {
            rooms.add(new Room("LIVING ROOM",10,10,170,160,0xFFE9D5B0));
            rooms.add(new Room("BEDROOM",180,10,170,160,0xFFD8C6EA));
            rooms.add(new Room("KITCHEN",10,170,160,130,0xFFBFDCCB));
        }
        buildUi();
    }

    private int dp(float v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private void buildUi() {
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xFFF2F5F2); setContentView(root);
        LinearLayout header=new LinearLayout(this); header.setOrientation(LinearLayout.VERTICAL); header.setPadding(dp(18),dp(13),dp(18),dp(12)); header.setBackgroundColor(0xFF142721);
        TextView title=new TextView(this); title.setText("ZERO ARCHITECT"); title.setTextColor(Color.WHITE); title.setTextSize(20); title.setTypeface(null,1); header.addView(title);
        TextView sub=new TextView(this); sub.setText("HOUSE PLAN DESIGNER"); sub.setTextColor(0xFFB7C9C0); sub.setTextSize(10); header.addView(sub); root.addView(header);

        LinearLayout row1=toolbar(root), row2=toolbar(root);
        addButton(row1,"2D / 3D",()->{mode3D=!mode3D; refresh();});
        addButton(row1,"+ Add room",this::showAddDialog);
        addButton(row1,"Save",()->{savePlan(); toast("Plan saved on this device");});
        addButton(row2,"Rename",this::renameSelected);
        addButton(row2,"Delete",this::deleteSelected);
        addButton(row2,"Reset",this::confirmReset);

        status=new TextView(this); status.setTextColor(0xFF34443D); status.setTextSize(12); status.setPadding(dp(12),dp(8),dp(12),dp(8)); status.setBackgroundColor(0xFFE4ECE6); root.addView(status);
        plan=new PlanView(); root.addView(plan,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=new TextView(this); hint.setText("2D: tap a room to select • drag to move • drag corner to resize • grid snap 10 units"); hint.setTextColor(0xFF52645A); hint.setTextSize(10); hint.setGravity(Gravity.CENTER); hint.setPadding(dp(8),dp(8),dp(8),dp(8)); root.addView(hint);
        refresh();
    }
    private LinearLayout toolbar(LinearLayout root) {
        LinearLayout r=new LinearLayout(this); r.setPadding(dp(6),dp(5),dp(6),dp(5)); r.setGravity(Gravity.CENTER); r.setBackgroundColor(Color.WHITE); root.addView(r); return r;
    }
    private void addButton(LinearLayout row,String label,Runnable action) {
        Button b=new Button(this); b.setText(label); b.setTextSize(11); b.setAllCaps(false); b.setTextColor(Color.WHITE); b.setPadding(dp(5),0,dp(5),0);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF245B49));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1); lp.setMargins(dp(3),0,dp(3),0); row.addView(b,lp); b.setOnClickListener(v->action.run());
    }
    private void refresh() {
        if(status!=null) status.setText((mode3D?"3D preview":"2D editor")+"  •  "+rooms.size()+" rooms"+(selected>=0&&selected<rooms.size()?"  •  Selected: "+rooms.get(selected).name:""));
        if(plan!=null) plan.invalidate();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}

    private void showAddDialog() {
        String[] names={"Living Room","Bedroom","Kitchen","Dining Room","Bathroom","Study Room","Garage","Balcony","Store Room"};
        int[] colors={0xFFE9D5B0,0xFFD8C6EA,0xFFBFDCCB,0xFFF0D5A8,0xFFB9DDE5,0xFFD1DCEB,0xFFD7D7D7,0xFFD7E8D0,0xFFE8D9C8};
        new AlertDialog.Builder(this).setTitle("Add a room").setItems(names,(d,which)->{
            float[] spot=findFreeSpot(150,130);
            if(spot==null){toast("No empty space left on this floor. Resize or delete a room first.");return;}
            rooms.add(new Room(names[which].toUpperCase(),spot[0],spot[1],150,130,colors[which])); selected=rooms.size()-1; mode3D=false; refresh();
        }).show();
    }
    private float[] findFreeSpot(float w,float h) {
        for(float y=0;y<=FLOOR_H-h;y+=GRID) {
            for(float x=0;x<=FLOOR_W-w;x+=GRID) {
                boolean free=true;
                for(Room r:rooms) {
                    if(x<r.x+r.w && x+w>r.x && y<r.y+r.h && y+h>r.y) { free=false; break; }
                }
                if(free) return new float[]{x,y};
            }
        }
        return null;
    }
    private void renameSelected() {
        if(!validSelection()) return;
        EditText input=new EditText(this); input.setSingleLine(true); input.setText(rooms.get(selected).name);
        new AlertDialog.Builder(this).setTitle("Room name").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Apply",(d,w)->{
            String value=input.getText().toString().trim(); if(!value.isEmpty()){rooms.get(selected).name=value.toUpperCase(); refresh();}
        }).show();
    }
    private boolean validSelection(){if(selected<0||selected>=rooms.size()){toast("Select a room first");return false;}return true;}
    private void deleteSelected(){if(!validSelection())return; rooms.remove(selected); selected=-1; refresh();}
    private void confirmReset(){new AlertDialog.Builder(this).setTitle("Reset floor plan?").setMessage("This will replace the current plan with the starter layout.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{
        rooms.clear(); rooms.add(new Room("LIVING ROOM",10,10,170,160,0xFFE9D5B0)); rooms.add(new Room("BEDROOM",180,10,170,160,0xFFD8C6EA)); rooms.add(new Room("KITCHEN",10,170,160,130,0xFFBFDCCB)); selected=-1; refresh();
    }).show();}

    private void savePlan(){
        StringBuilder data=new StringBuilder(); for(Room r:rooms){data.append(escape(r.name)).append('|').append(r.x).append('|').append(r.y).append('|').append(r.w).append('|').append(r.h).append('|').append(r.color).append(';');}
        prefs.edit().putString("plan",data.toString()).putInt("nextId",nextId).apply();
    }
    private String escape(String s){return s.replace("%","%25").replace("|","%7C").replace(";","%3B");}
    private boolean loadPlan(){
        String data=prefs.getString("plan",null); if(data==null||data.isEmpty())return false;
        try { for(String item:data.split(";")){if(item.isEmpty())continue;String[] p=item.split("\\|");rooms.add(new Room(p[0].replace("%3B",";").replace("%7C","|").replace("%25","%"),Float.parseFloat(p[1]),Float.parseFloat(p[2]),Float.parseFloat(p[3]),Float.parseFloat(p[4]),Integer.parseInt(p[5])));} return !rooms.isEmpty(); }
        catch(Exception e){rooms.clear();return false;}
    }

    private class PlanView extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float scale=1, ox=0, oy=0, downX, downY, startX, startY, startW, startH;
        private int drag=-1; private boolean resizing=false, moved=false;
        PlanView(){super(MainActivity.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        private void calculateTransform(){
            float virtualW=mode3D?600:FLOOR_W, virtualH=mode3D?400:FLOOR_H;
            float availW=getWidth()-dp(28), availH=getHeight()-dp(28);
            scale=Math.min(availW/virtualW,availH/virtualH); scale=Math.max(0.1f,scale);
            ox=(getWidth()-virtualW*scale)/2f; oy=(getHeight()-virtualH*scale)/2f;
        }
        private float snap(float v){return Math.round(v/GRID)*GRID;}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c); c.drawColor(0xFFF2F5F2); calculateTransform(); c.save(); c.translate(ox,oy); c.scale(scale,scale);
            if(mode3D) draw3D(c); else draw2D(c); c.restore();
        }
        private void draw2D(Canvas c){
            p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);c.drawRoundRect(0,0,FLOOR_W,FLOOR_H,8,8,p);
            p.setColor(0xFFE3EAE5);p.setStrokeWidth(0.7f);p.setStyle(Paint.Style.STROKE);
            for(int x=0;x<=FLOOR_W;x+=GRID)c.drawLine(x,0,x,FLOOR_H,p);
            for(int y=0;y<=FLOOR_H;y+=GRID)c.drawLine(0,y,FLOOR_W,y,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(0xFF263B31);c.drawRect(0,0,FLOOR_W,FLOOR_H,p);
            for(int i=0;i<rooms.size();i++){
                Room r=rooms.get(i); RectF box=new RectF(r.x,r.y,r.x+r.w,r.y+r.h);
                p.setStyle(Paint.Style.FILL);p.setColor(r.color);c.drawRect(box,p);
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(i==selected?4:2.5f);p.setColor(i==selected?0xFF167B55:0xFF35483E);c.drawRect(box,p);
                p.setStyle(Paint.Style.FILL);p.setColor(0xFF26372F);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(12);p.setFakeBoldText(true);
                c.drawText(r.name,box.centerX(),box.centerY(),p);
                if(i==selected){p.setColor(0xFF167B55);c.drawCircle(r.x+r.w,r.y+r.h,9,p);p.setColor(Color.WHITE);c.drawCircle(r.x+r.w,r.y+r.h,3,p);}
            }
            p.setStyle(Paint.Style.FILL);p.setColor(0xFF65746B);p.setTextAlign(Paint.Align.LEFT);p.setTextSize(9);p.setFakeBoldText(false);c.drawText("FLOOR PLAN  •  GRID 10",8,FLOOR_H-8,p);
        }
        private void draw3D(Canvas c){
            // One consistent isometric camera: every room is projected from its real 2D position.
            final float wallHeight=58f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFE8EEE9);
            c.drawRoundRect(4,4,596,396,18,18,p);

            // Soft ground shadow and one complete floor slab.
            Path ground=new Path();
            ground.moveTo(projectX(0,0),projectY(0,0,0));
            ground.lineTo(projectX(FLOOR_W,0),projectY(FLOOR_W,0,0));
            ground.lineTo(projectX(FLOOR_W,FLOOR_H),projectY(FLOOR_W,FLOOR_H,0));
            ground.lineTo(projectX(0,FLOOR_H),projectY(0,FLOOR_H,0));
            ground.close();
            p.setColor(0xFFD4DED6); c.drawPath(ground,p);

            // Draw room floors in depth order so the front rooms sit naturally in the scene.
            ArrayList<Room> ordered=new ArrayList<>(rooms);
            ordered.sort((a,b)->Float.compare(a.x+a.y,b.x+b.y));
            for(Room r:ordered){
                float x1=r.x, y1=r.y, x2=r.x+r.w, y2=r.y+r.h;
                Path floor=new Path();
                floor.moveTo(projectX(x1,y1,0),projectY(x1,y1,0));
                floor.lineTo(projectX(x2,y1,0),projectY(x2,y1,0));
                floor.lineTo(projectX(x2,y2,0),projectY(x2,y2,0));
                floor.lineTo(projectX(x1,y2,0),projectY(x1,y2,0));
                floor.close();

                // Two visible exterior wall faces, extruded vertically from the same floor coordinates.
                Path eastWall=new Path();
                eastWall.moveTo(projectX(x2,y1,0),projectY(x2,y1,0));
                eastWall.lineTo(projectX(x2,y2,0),projectY(x2,y2,0));
                eastWall.lineTo(projectX(x2,y2,wallHeight),projectY(x2,y2,wallHeight));
                eastWall.lineTo(projectX(x2,y1,wallHeight),projectY(x2,y1,wallHeight));
                eastWall.close();

                Path frontWall=new Path();
                frontWall.moveTo(projectX(x1,y2,0),projectY(x1,y2,0));
                frontWall.lineTo(projectX(x2,y2,0),projectY(x2,y2,0));
                frontWall.lineTo(projectX(x2,y2,wallHeight),projectY(x2,y2,wallHeight));
                frontWall.lineTo(projectX(x1,y2,wallHeight),projectY(x1,y2,wallHeight));
                frontWall.close();

                p.setColor(darken(r.color,0.48f)); c.drawPath(eastWall,p);
                p.setColor(darken(r.color,0.62f)); c.drawPath(frontWall,p);
                p.setColor(r.color); c.drawPath(floor,p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f);
                p.setColor(0xFF53665B); c.drawPath(floor,p);
                p.setStyle(Paint.Style.FILL);

                float tx=projectX((x1+x2)/2f,(y1+y2)/2f,1);
                float ty=projectY((x1+x2)/2f,(y1+y2)/2f,1);
                p.setTextAlign(Paint.Align.CENTER); p.setTextSize(10); p.setFakeBoldText(true);
                p.setColor(0xFF26372F); c.drawText(r.name,tx,ty,p);
            }
            p.setFakeBoldText(false); p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(11); p.setColor(0xFF52645A);
            c.drawText("3D HOUSE PREVIEW",300,385,p);
        }
        private float projectX(float x,float y,float z){return 335f+(x-y)*0.64f;}
        private float projectY(float x,float y,float z){return 35f+(x+y)*0.30f-z;}
        private int darken(int color,float f){return Color.rgb((int)(Color.red(color)*f),(int)(Color.green(color)*f),(int)(Color.blue(color)*f));}
        private int hitRoom(float x,float y){
            for(int i=rooms.size()-1;i>=0;i--){Room r=rooms.get(i);if(x>=r.x&&x<=r.x+r.w&&y>=r.y&&y<=r.y+r.h)return i;}return -1;
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(mode3D)return true;
            float x=(e.getX()-ox)/scale, y=(e.getY()-oy)/scale;
            switch(e.getAction()){
                case MotionEvent.ACTION_DOWN:
                    downX=x;downY=y;drag=hitRoom(x,y);selected=drag;resizing=false;moved=false;
                    if(drag>=0){Room r=rooms.get(drag);startX=r.x;startY=r.y;startW=r.w;startH=r.h;resizing=Math.abs(x-(r.x+r.w))<22&&Math.abs(y-(r.y+r.h))<22;}
                    refresh();return true;
                case MotionEvent.ACTION_MOVE:
                    if(drag>=0){Room r=rooms.get(drag);float dx=x-downX,dy=y-downY;
                        if(Math.abs(dx)>2||Math.abs(dy)>2)moved=true;
                        if(resizing){r.w=Math.max(60,Math.min(FLOOR_W-startX,snap(startW+dx)));r.h=Math.max(60,Math.min(FLOOR_H-startY,snap(startH+dy)));}
                        else{r.x=Math.max(0,Math.min(FLOOR_W-r.w,snap(startX+dx)));r.y=Math.max(0,Math.min(FLOOR_H-r.h,snap(startY+dy)));}
                        invalidate();}return true;
                case MotionEvent.ACTION_UP:
                    if(drag>=0&&moved)savePlan();drag=-1;return true;
            }return true;
        }
    }
    @Override protected void onPause(){super.onPause();savePlan();}
}
