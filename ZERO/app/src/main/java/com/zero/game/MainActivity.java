package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private EscapeView game;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(10, 14, 22));
        getWindow().setNavigationBarColor(Color.rgb(10, 14, 22));
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game = new EscapeView();
        setContentView(game);
    }

    private void codeDialog(String title, String message, String answer, Runnable success) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextSize(22);
        input.setTextColor(Color.WHITE);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setPadding(24, 12, 24, 12);
        input.setBackgroundColor(Color.rgb(43, 53, 69));
        AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(title).setMessage(message).setView(input)
                .setNegativeButton("CANCEL", (d, w) -> {})
                .setPositiveButton("UNLOCK", (d, w) -> {
                    if (answer.equals(input.getText().toString().trim())) success.run();
                    else Toast.makeText(this, "Wrong code. Search for another clue.", Toast.LENGTH_SHORT).show();
                }).create();
        dialog.show();
    }

    private void message(String title, String body) {
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle(title).setMessage(body).setPositiveButton("OK", (d, w) -> {}).show();
    }

    private class EscapeView extends View {
        private final Paint p = new Paint(3);
        private final ArrayList<String> items = new ArrayList<>();
        private int room = 1;
        private boolean clue1, key, chest, clue2, card, clue3, escaped;
        private final ArrayList<Hotspot> spots = new ArrayList<>();
        private float sx, sy, ox, oy, scale = 1f;
        private final int ink = Color.rgb(231, 237, 245);
        private final int muted = Color.rgb(158, 174, 195);
        private final int teal = Color.rgb(65, 205, 165);
        private final int gold = Color.rgb(231, 180, 91);

        EscapeView() { super(MainActivity.this); setLayerType(View.LAYER_TYPE_SOFTWARE, null); }

        private class Hotspot {
            RectF r; String label, action;
            Hotspot(float l,float t,float rr,float b,String text,String a) {
                r=new RectF(l,t,rr,b); label=text; action=a;
            }
        }

        private void color(int c) { p.setColor(c); p.setStyle(Paint.Style.FILL); p.setShader(null); }
        private void rect(Canvas c,float l,float t,float r,float b,int col,float rad) {
            color(col); c.drawRoundRect(l,t,r,b,rad,rad,p);
        }
        private void line(Canvas c,float x1,float y1,float x2,float y2,int col,float sw) {
            color(col); p.setStrokeWidth(sw); p.setStyle(Paint.Style.STROKE); c.drawLine(x1,y1,x2,y2,p); p.setStyle(Paint.Style.FILL);
        }
        private void circle(Canvas c,float x,float y,float r,int col) { color(col); c.drawCircle(x,y,r,p); }
        private void txt(Canvas c,String s,float x,float y,float size,int col,boolean bold) {
            color(col); p.setTextSize(size); p.setTypeface(bold?Typeface.create("sans-serif",Typeface.BOLD):Typeface.create("sans-serif",Typeface.NORMAL));
            c.drawText(s,x,y,p);
        }
        private void center(Canvas c,String s,float x,float y,float size,int col,boolean bold) {
            color(col); p.setTextSize(size); p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
            c.drawText(s,x-p.measureText(s)/2,y,p);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w=getWidth(), h=getHeight();
            canvas.drawColor(Color.rgb(10,14,22));
            scale=Math.min(w/400f,h/760f);
            sx=400f*scale; sy=760f*scale; ox=(w-sx)/2f; oy=(h-sy)/2f;
            canvas.save(); canvas.translate(ox,oy); canvas.scale(scale,scale);
            drawInterface(canvas);
            canvas.restore();
        }

        private void drawInterface(Canvas c) {
            rect(c,12,12,388,84,Color.rgb(20,29,43),18);
            txt(c,"D I G I T A L   E S C A P E",26,39,14,ink,true);
            txt(c,"A THREE-ROOM MYSTERY",26,61,9,muted,true);
            rect(c,302,25,374,68,Color.rgb(35,52,68),12);
            center(c,"ROOM "+room+" / 3",338,51,11,teal,true);

            if (escaped) { drawWin(c); return; }
            drawRoom(c);
            drawActionPanel(c);
            drawInventory(c);
            rect(c,12,690,388,746,Color.rgb(20,29,43),13);
            txt(c,"HINT",27,714,11,gold,true);
            txt(c,"Tap an object in the room to inspect it.",27,731,10,muted,false);
            rect(c,300,700,374,736,Color.rgb(47,67,81),10);
            center(c,"GET HINT",337,722,10,ink,true);
        }

        private void drawRoom(Canvas c) {
            // illustrated 2D room scene
            rect(c,12,98,388,488,Color.rgb(29,39,54),16);
            rect(c,20,106,380,420,room==1?Color.rgb(54,58,68):room==2?Color.rgb(39,54,64):Color.rgb(35,49,68),12);
            // wall panels and floor
            for(int x=35;x<380;x+=58) line(c,x,112,x,412,Color.argb(35,220,230,240),1);
            color(room==1?Color.rgb(72,59,52):room==2?Color.rgb(54,68,68):Color.rgb(43,57,76));
            c.drawRect(20,420,380,480,p);
            for(int x=20;x<380;x+=45) line(c,x,420,x+18,480,Color.argb(45,230,230,230),1);
            line(c,20,420,380,420,Color.rgb(110,115,120),2);

            if(room==1) {
                // framed painting
                rect(c,48,145,145,250,Color.rgb(126,91,57),5);
                rect(c,55,152,138,243,Color.rgb(36,56,63),2);
                circle(c,96,184,18,Color.rgb(207,164,95));
                rect(c,66,206,128,233,Color.rgb(51,83,76),2);
                line(c,55,199,138,199,Color.rgb(180,148,104),2);
                // desk and keypad drawer
                rect(c,175,294,344,355,Color.rgb(111,72,47),7);
                rect(c,188,355,202,414,Color.rgb(77,53,40),3);
                rect(c,316,355,330,414,Color.rgb(77,53,40),3);
                rect(c,220,307,303,341,Color.rgb(69,48,38),4);
                rect(c,246,316,279,333,Color.rgb(25,31,39),3);
                for(int i=0;i<3;i++) circle(c,254+i*8,324,2,teal);
                // exit door
                rect(c,295,145,365,285,Color.rgb(91,67,55),5);
                rect(c,302,152,358,278,Color.rgb(49,54,61),3);
                circle(c,347,220,4,gold);
                txt(c,"EXIT",313,174,9,muted,true);
                spots.clear();
                spots.add(new Hotspot(42,137,151,258,"PAINTING","clue1"));
                spots.add(new Hotspot(168,285,350,420,"DESK DRAWER","drawer"));
                spots.add(new Hotspot(289,139,371,290,"EXIT DOOR","door1"));
            } else if(room==2) {
                // bookshelves
                rect(c,34,145,157,379,Color.rgb(92,66,49),5);
                for(int y=178;y<360;y+=55) {
                    rect(c,40,y,151,y+5,Color.rgb(173,127,76),1);
                    for(int x=44;x<145;x+=17) rect(c,x,y-29,x+12,y, new int[]{Color.rgb(76,111,112),Color.rgb(125,78,66),Color.rgb(183,139,80),Color.rgb(68,85,115)}[(x/17)%4],2);
                }
                // chest
                rect(c,186,300,300,375,Color.rgb(110,112,111),8);
                rect(c,186,300,300,330,Color.rgb(151,147,129),7);
                rect(c,234,326,253,350,Color.rgb(37,43,50),3);
                circle(c,243,338,3,gold);
                // card reader and door
                rect(c,320,145,371,285,Color.rgb(70,82,85),5);
                rect(c,326,151,365,278,Color.rgb(35,49,57),3);
                rect(c,304,230,319,257,Color.rgb(26,32,41),3);
                circle(c,312,218,5,card?teal:Color.rgb(190,70,66));
                spots.clear();
                spots.add(new Hotspot(28,137,164,388,"BOOKSHELF","clue2"));
                spots.add(new Hotspot(177,290,308,384,"METAL CHEST","chest"));
                spots.add(new Hotspot(300,139,379,289,"KEYCARD DOOR","door2"));
            } else {
                // control panel
                rect(c,55,165,220,350,Color.rgb(67,79,92),8);
                rect(c,67,178,208,262,Color.rgb(13,28,38),4);
                rect(c,77,188,198,250,Color.rgb(22,61,69),3);
                center(c,"OVERRIDE",137,211,12,teal,true);
                center(c,"_ _ _ _",137,235,18,ink,true);
                for(int y=280;y<330;y+=22) for(int x=84;x<190;x+=28) rect(c,x,y,x+17,y+12,Color.rgb(91,115,126),3);
                // wall symbols
                for(int i=0;i<4;i++) {
                    circle(c,265+i*27,190,10,Color.rgb(75,88,104));
                    center(c,new String[]{"2","0","4","8"}[i],265+i*27,194,10,gold,true);
                }
                // emergency door
                rect(c,285,265,367,414,Color.rgb(47,71,69),6);
                rect(c,293,273,359,406,Color.rgb(23,42,44),4);
                rect(c,303,288,349,298,Color.rgb(55,112,91),3);
                circle(c,346,340,4,gold);
                spots.clear();
                spots.add(new Hotspot(49,155,228,360,"CONTROL PANEL","panel"));
                spots.add(new Hotspot(246,163,374,220,"WALL SYMBOLS","clue3"));
                spots.add(new Hotspot(278,256,374,420,"EMERGENCY EXIT","exit"));
            }
            // object labels
            for(Hotspot s:spots) {
                rect(c,s.r.left,s.r.bottom-22,s.r.right,s.r.bottom,Color.argb(205,12,18,27),5);
                center(c,s.label,s.r.centerX(),s.r.bottom-7,8,ink,true);
            }
            rect(c,25,432,375,474,Color.argb(220,12,19,29),10);
            center(c,room==1?"THE STUDY":room==2?"THE ARCHIVE":"CONTROL ROOM",200,458,14,ink,true);
        }

        private void drawActionPanel(Canvas c) {
            rect(c,12,500,388,610,Color.rgb(20,29,43),14);
            txt(c,"OBJECTIVE",26,522,10,teal,true);
            String objective = room==1?(key?"Use the brass key on the exit.":"Find the brass key hidden in the desk.")
                    :room==2?(card?"Use the access card on the next door.":"Find the access card inside the chest.")
                    :"Enter the override code and escape.";
            txt(c,objective,26,543,11,ink,false);
            txt(c,"Tap highlighted objects in the illustration.",26,565,9,muted,false);
            rect(c,26,579,374,596,Color.rgb(42,58,72),7);
            float progress=room==1?(key?1f:0.5f):room==2?(card?0.8f:0.65f):0.9f;
            rect(c,26,579,26+348*progress,596,teal,7);
        }

        private void drawInventory(Canvas c) {
            rect(c,12,620,388,680,Color.rgb(20,29,43),13);
            txt(c,"YOUR INVENTORY",26,642,10,muted,true);
            String v=items.isEmpty()?"EMPTY":joinItems();
            txt(c,v,26,663,11,items.isEmpty()?muted:gold,true);
        }
        private String joinItems() {
            StringBuilder b=new StringBuilder();
            for(String s:items){if(b.length()>0)b.append("   •   ");b.append(s);}
            return b.toString();
        }

        private void drawWin(Canvas c) {
            rect(c,12,110,388,735,Color.rgb(20,34,43),18);
            circle(c,200,245,62,Color.rgb(32,91,76));
            center(c,"✓",200,267,58,teal,true);
            center(c,"YOU ESCAPED",200,370,27,ink,true);
            center(c,"The facility doors unlock.",200,404,13,muted,false);
            center(c,"You followed every clue and made it out.",200,428,11,muted,false);
            rect(c,55,485,345,542,teal,13);
            center(c,"PLAY AGAIN",200,519,14,Color.rgb(8,25,24),true);
            center(c,"DIGITAL ESCAPE ROOM",200,590,11,muted,true);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if(e.getAction()!=MotionEvent.ACTION_UP)return true;
            float x=(e.getX()-ox)/scale, y=(e.getY()-oy)/scale;
            if(escaped) {
                if(y>470&&y<555) restart();
                return true;
            }
            if(y>690&&y<746&&x>290) { showHint(); return true; }
            if(y>=98&&y<=488) {
                for(Hotspot s:spots) if(s.r.contains(x,y)){act(s.action);return true;}
            }
            invalidate();
            return true;
        }

        private void act(String a) {
            if(a.equals("clue1")) {
                clue1=true; message("A note behind the painting","The faded note reads: 3 - 1 - 4. Remember the sequence.");
            } else if(a.equals("drawer")) {
                if(key) message("Desk drawer","The drawer is open. You already took the brass key.");
                else codeDialog("Locked desk drawer","Enter the three-digit code from the painting.","314",()->{
                    key=true; if(!items.contains("BRASS KEY"))items.add("BRASS KEY"); invalidate();
                    message("Found an item","You collected a BRASS KEY.");
                });
            } else if(a.equals("door1")) {
                if(key){room=2;invalidate();message("Study cleared","The brass key opens the door to the archive.");}
                else message("Locked exit","A small brass key is needed. Search the study.");
            } else if(a.equals("clue2")) {
                clue2=true; message("Marked pages","A loose book reveals three marked numbers: 5 - 2 - 7.");
            } else if(a.equals("chest")) {
                if(chest)message("Metal chest","The chest is open. It is empty now.");
                else codeDialog("Metal chest","Enter the three-digit combination.","527",()->{
                    chest=true;card=true;items.add("ACCESS CARD");invalidate();
                    message("Found an item","You collected an ACCESS CARD.");
                });
            } else if(a.equals("door2")) {
                if(card){room=3;invalidate();message("Archive cleared","The access card unlocks the control room.");}
                else message("Access denied","The reader needs an access card. Search the archive.");
            } else if(a.equals("clue3")) {
                clue3=true;message("Wall symbols","The four symbols read from left to right: 2 - 0 - 4 - 8.");
            } else if(a.equals("panel")) {
                codeDialog("Emergency override","Enter the four-digit sequence.","2048",()->{
                    escaped=true;items.add("FREEDOM");invalidate();
                });
            } else if(a.equals("exit")) {
                message("Emergency exit","The heavy door is controlled by the panel. Find the four-digit override sequence.");
            }
        }

        private void showHint() {
            String h;
            if(room==1) h=!clue1?"Inspect the framed painting. A note is hidden behind it.":!key?"Use the numbers from the note on the desk drawer.":"The brass key opens the exit door.";
            else if(room==2) h=!clue2?"Inspect the bookshelf. A loose book contains a clue.":!card?"Use the marked page numbers on the metal chest.":"Tap the keycard door to enter the final room.";
            else h=!clue3?"Inspect the four wall symbols. Read them from left to right.":"Enter the four digits into the control panel.";
            message("A small hint",h);
        }
        private void restart() {
            room=1;clue1=false;key=false;chest=false;clue2=false;card=false;clue3=false;escaped=false;items.clear();invalidate();
        }
    }
}
