package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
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
        private boolean paintingMoved = false;
        private boolean inspectOpen = false;
        private String inspectAction = "";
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


        private void gradient(Canvas c,float l,float t,float r,float b,int top,int bottom,float radius) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(l,t,l,b,top,bottom,Shader.TileMode.CLAMP));
            c.drawRoundRect(l,t,r,b,radius,radius,p);
            p.setShader(null);
        }
        private void glow(Canvas c,float x,float y,float radius,int core,int edge) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(x,y,radius,new int[]{core,edge,Color.TRANSPARENT},new float[]{0f,.45f,1f},Shader.TileMode.CLAMP));
            c.drawCircle(x,y,radius,p); p.setShader(null);
        }
        private void grain(Canvas c,float l,float t,float r,float b,int seed,int alpha) {
            for(int i=0;i<42;i++) {
                float x=l+((i*37+seed*19)%1000)/1000f*(r-l);
                float y=t+((i*61+seed*31)%1000)/1000f*(b-t);
                float len=3+((i*13)%18);
                line(c,x,y,Math.min(r,x+len),y+((i%3)-1)*.7f,Color.argb(alpha,225,210,180),.55f);
            }
        }
        private void wood(Canvas c,float l,float t,float r,float b,int base) {
            gradient(c,l,t,r,b,base,Color.rgb(Math.max(0,Color.red(base)-30),Math.max(0,Color.green(base)-24),Math.max(0,Color.blue(base)-20)),4);
            for(int i=0;i<7;i++) {
                float y=t+5+i*(b-t-10)/7f;
                line(c,l+3,y,r-3,y+((i%2)*1.2f),Color.argb(48,20,12,8),.8f);
            }
            line(c,l+4,t+3,l+4,b-3,Color.argb(80,255,220,160),1);
        }
        private void metal(Canvas c,float l,float t,float r,float b) {
            gradient(c,l,t,r,b,Color.rgb(139,146,148),Color.rgb(48,58,65),5);
            line(c,l+4,t+5,r-4,t+5,Color.argb(130,235,241,239),1.2f);
            for(float x=l+8;x<r-4;x+=18) circle(c,x,t+7,1.5f,Color.rgb(38,47,52));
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
            if (inspectOpen) drawInspectOverlay(c);
        }

        private void drawRoom(Canvas c) {
            // Realistic illustrated interior: aged plaster, timber, metal and warm practical lighting.
            rect(c,12,98,388,488,Color.rgb(13,17,22),16);
            int wallTop = room==1?Color.rgb(112,99,83):room==2?Color.rgb(73,82,79):Color.rgb(62,72,86);
            int wallBottom = room==1?Color.rgb(55,51,47):room==2?Color.rgb(35,46,47):Color.rgb(28,39,53);
            gradient(c,20,106,380,423,wallTop,wallBottom,9);
            // plaster variation, worn patches and fine cracks
            for(int i=0;i<18;i++) {
                float x=28+((i*73)%330), y=118+((i*47)%285);
                int a=18+(i%4)*5;
                color(Color.argb(a,12,10,8));
                c.drawOval(x,y,x+18+(i%5)*7,y+7+(i%3)*5,p);
            }
            for(int i=0;i<9;i++) {
                float x=42+((i*41)%300), y=130+((i*67)%260);
                line(c,x,y,x-3+(i%4)*2,y+7+(i%5)*3,Color.argb(70,25,20,16),.7f);
            }
            // wall trim and skirting
            rect(c,20,402,380,425,Color.rgb(42,38,34),1);
            line(c,20,404,380,404,Color.argb(100,220,195,155),1);
            rect(c,20,420,380,480,Color.rgb(42,34,29),2);
            // perspective floor boards
            gradient(c,20,423,380,480,Color.rgb(102,76,54),Color.rgb(35,28,24),0);
            for(int y=432;y<480;y+=13) line(c,20,y,380,y+((y/13)%2)*2,Color.argb(75,15,10,7),1);
            for(int x=28;x<380;x+=48) line(c,x,423,x-12,480,Color.argb(65,20,13,9),1);
            glow(c,205,155,165,Color.argb(25,255,202,128),Color.TRANSPARENT);

            if(room==1) {
                // warm study: framed landscape, old timber desk and solid exit door
                glow(c,97,193,100,Color.argb(35,255,195,115),Color.TRANSPARENT);
                // The painting can be lifted to reveal a physical paper note on the wall.
                if (!paintingMoved) {
                    rect(c,45,137,151,258,Color.rgb(25,20,17),4);
                    gradient(c,48,140,148,255,Color.rgb(180,139,86),Color.rgb(70,46,29),2);
                    rect(c,54,146,142,249,Color.rgb(39,42,38),1);
                    gradient(c,59,151,137,244,Color.rgb(112,133,128),Color.rgb(37,54,51),0);
                    circle(c,111,179,15,Color.rgb(222,177,111));
                    color(Color.rgb(69,83,67)); c.drawPath(path(new float[]{59,222,78,193,94,211,113,187,137,220,137,242,59,242}),p);
                    line(c,61,228,136,228,Color.argb(120,222,190,132),1);
                    line(c,62,155,94,155,Color.argb(45,255,255,255),2);
                } else {
                    // Dark recess and nail marks where the frame was hanging.
                    rect(c,43,135,153,261,Color.rgb(31,27,23),4);
                    rect(c,49,141,147,255,Color.rgb(48,42,34),2);
                    line(c,54,147,142,147,Color.argb(75,220,195,150),1);
                    // Folded aged note visibly pinned behind the removed painting.
                    rect(c,69,166,131,239,Color.rgb(19,15,12),3);
                    rect(c,66,162,128,235,Color.rgb(213,194,151),2);
                    line(c,72,177,121,177,Color.rgb(135,111,77),1);
                    line(c,72,188,116,188,Color.rgb(135,111,77),1);
                    line(c,72,199,119,199,Color.rgb(135,111,77),1);
                    line(c,72,210,108,210,Color.rgb(135,111,77),1);
                    center(c,"NOTE",97,226,8,Color.rgb(92,67,42),true);
                    circle(c,97,158,2,Color.rgb(169,55,42));
                }
                // door with recessed panels, hinges and brass handle
                rect(c,292,137,370,291,Color.rgb(20,16,14),4);
                wood(c,296,140,366,288,Color.rgb(105,68,43));
                rect(c,304,151,358,214,Color.rgb(58,39,29),3);
                rect(c,309,156,353,209,Color.rgb(81,53,37),2);
                rect(c,304,224,358,278,Color.rgb(49,34,27),3);
                rect(c,309,229,353,273,Color.rgb(77,50,34),2);
                for(int y=157;y<280;y+=102) rect(c,298,y,301,y+12,Color.rgb(164,137,83),1);
                circle(c,350,220,4,Color.rgb(208,165,82));
                glow(c,350,220,17,Color.argb(70,255,190,90),Color.TRANSPARENT);
                txt(c,"EXIT",315,169,8,Color.rgb(205,180,139),true);
                // desk: thick top, front apron, legs, drawer and hardware
                rect(c,166,302,351,365,Color.rgb(24,17,13),5);
                wood(c,170,292,348,350,Color.rgb(113,72,43));
                rect(c,179,350,340,368,Color.rgb(55,35,23),2);
                wood(c,185,367,201,418,Color.rgb(85,54,34));
                wood(c,318,367,334,418,Color.rgb(85,54,34));
                rect(c,213,312,306,344,Color.rgb(45,30,21),3);
                wood(c,216,313,303,341,Color.rgb(91,57,34));
                rect(c,244,319,278,337,Color.rgb(22,25,26),2);
                for(int i=0;i<3;i++) circle(c,251+i*9,328,1.8f,Color.rgb(105,185,157));
                // desk lamp and pool of warm light
                rect(c,187,265,190,295,Color.rgb(38,39,35),1);
                line(c,188,269,204,254,Color.rgb(68,65,54),3);
                rect(c,198,247,217,258,Color.rgb(130,103,67),5);
                glow(c,207,275,60,Color.argb(25,255,196,104),Color.TRANSPARENT);
                // hotspots remain invisible; touch areas match the drawn objects
                spots.clear();
                spots.add(new Hotspot(42,137,151,258,paintingMoved?"HIDDEN NOTE":"PAINTING",paintingMoved?"hiddenNote":"revealPainting"));
                spots.add(new Hotspot(160,285,354,420,"DESK DRAWER","drawer"));
                spots.add(new Hotspot(289,135,375,294,"EXIT DOOR","door1"));
            } else if(room==2) {
                // archive: cold stone plaster, dusty shelves, old books and a steel chest
                gradient(c,20,106,380,423,Color.rgb(91,94,82),Color.rgb(32,42,42),0);
                for(int y=145;y<398;y+=66) line(c,20,y,380,y+((y/66)%2)*3,Color.argb(45,12,18,17),1);
                // shelf body, deep shadows and wooden shelf edges
                rect(c,27,135,166,392,Color.rgb(20,22,19),3);
                wood(c,32,139,160,389,Color.rgb(83,57,38));
                for(int y=193;y<370;y+=57) {
                    rect(c,36,y,155,y+8,Color.rgb(30,25,20),1);
                    wood(c,36,y-3,155,y+4,Color.rgb(127,91,57));
                    for(int x=40;x<148;x+=18) {
                        int n=(x/18+y/57)%5;
                        int[] book={Color.rgb(70,85,75),Color.rgb(107,57,44),Color.rgb(150,112,66),Color.rgb(50,64,77),Color.rgb(91,75,56)};
                        rect(c,x,y-34-(n%2)*5,x+13,y-5,Color.rgb(18,17,15),1);
                        gradient(c,x,y-35-(n%2)*5,x+12,y-6,book[n],Color.rgb(35,31,26),1);
                        line(c,x+3,y-30,x+3,y-12,Color.argb(60,235,205,150),.7f);
                    }
                }
                // old metal chest in foreground
                rect(c,174,304,307,390,Color.rgb(18,22,23),7);
                metal(c,180,299,302,374);
                rect(c,184,320,298,370,Color.rgb(76,85,85),3);
                line(c,186,326,296,326,Color.argb(120,230,232,220),1);
                rect(c,232,330,257,360,Color.rgb(33,39,40),3);
                rect(c,237,336,252,353,Color.rgb(139,117,75),2);
                circle(c,244,345,3,Color.rgb(26,28,28));
                // access door with electronic reader
                rect(c,313,137,374,294,Color.rgb(17,23,24),4);
                gradient(c,318,141,370,290,Color.rgb(74,83,79),Color.rgb(26,34,35),3);
                rect(c,325,153,363,278,Color.rgb(30,39,39),2);
                rect(c,331,160,357,267,Color.rgb(49,58,56),1);
                rect(c,302,220,319,260,Color.rgb(16,21,22),3);
                rect(c,305,225,316,247,Color.rgb(43,52,50),2);
                circle(c,310,216,4,card?teal:Color.rgb(177,66,52));
                if(card) glow(c,310,216,22,Color.argb(90,65,220,160),Color.TRANSPARENT);
                spots.clear();
                spots.add(new Hotspot(27,132,168,395,"BOOKSHELF","clue2"));
                spots.add(new Hotspot(171,292,310,397,"METAL CHEST","chest"));
                spots.add(new Hotspot(298,132,380,300,"KEYCARD DOOR","door2"));
            } else {
                // secure control room: blue-grey concrete, industrial control console and heavy hatch
                gradient(c,20,106,380,423,Color.rgb(71,83,99),Color.rgb(22,33,48),0);
                for(int x=35;x<380;x+=70) {
                    line(c,x,110,x,405,Color.argb(55,185,201,213),1);
                    rect(c,x-2,119,x+2,126,Color.rgb(105,118,129),1);
                }
                // control console housing and illuminated display
                rect(c,43,155,229,372,Color.rgb(10,16,23),9);
                gradient(c,49,160,223,365,Color.rgb(90,105,116),Color.rgb(29,42,54),7);
                rect(c,61,174,211,272,Color.rgb(8,17,23),4);
                gradient(c,66,179,206,266,Color.rgb(18,65,72),Color.rgb(6,23,31),3);
                center(c,"SECURITY SYSTEM",136,199,9,Color.rgb(126,198,184),true);
                center(c,"OVERRIDE",136,220,14,teal,true);
                center(c,"_  _  _  _",136,249,19,Color.rgb(221,232,225),true);
                // console buttons
                for(int y=291;y<345;y+=23) for(int x=70;x<207;x+=31) {
                    rect(c,x,y,x+21,y+14,Color.rgb(18,26,32),3);
                    rect(c,x+2,y+2,x+19,y+11,Color.rgb(93,111,118),2);
                }
                glow(c,136,223,76,Color.argb(34,63,205,186),Color.TRANSPARENT);
                // wall-mounted code symbols
                rect(c,250,153,373,226,Color.rgb(22,30,40),5);
                for(int i=0;i<4;i++) {
                    rect(c,259+i*28,165,283+i*28,210,Color.rgb(53,68,80),4);
                    center(c,new String[]{"2","0","4","8"}[i],271+i*28,195,17,Color.rgb(223,178,103),true);
                }
                // heavy emergency bulkhead
                rect(c,275,250,374,420,Color.rgb(9,15,19),5);
                gradient(c,281,255,368,414,Color.rgb(83,101,105),Color.rgb(24,39,44),4);
                rect(c,290,265,359,402,Color.rgb(30,47,51),3);
                line(c,296,271,296,396,Color.argb(100,180,199,193),1);
                rect(c,300,280,349,290,Color.rgb(56,112,88),2);
                circle(c,347,345,5,Color.rgb(178,146,82));
                // warning lamp
                circle(c,359,239,5,Color.rgb(193,73,57));
                glow(c,359,239,24,Color.argb(65,220,65,40),Color.TRANSPARENT);
                spots.clear();
                spots.add(new Hotspot(42,151,233,376,"CONTROL PANEL","panel"));
                spots.add(new Hotspot(245,149,377,231,"WALL SYMBOLS","clue3"));
                spots.add(new Hotspot(271,245,380,425,"EMERGENCY EXIT","exit"));
            }
            // Additional cinematic depth pass: contact shadows, practical light falloff,
            // subtle surface wear and atmospheric dust. Kept inside the room canvas.
            drawAtmosphere(c);

            // understated scene caption; no cartoon-style labels over objects
            rect(c,25,432,375,474,Color.argb(218,13,17,22),7);
            center(c,room==1?"THE STUDY  •  11:42 PM":room==2?"THE ARCHIVE  •  SUBLEVEL B":"CONTROL ROOM  •  RESTRICTED",200,458,11,Color.rgb(218,205,180),true);
            // soft edge vignette to add depth
            rect(c,20,106,380,112,Color.argb(35,0,0,0),1);
        }

        private void drawAtmosphere(Canvas c) {
            // Ceiling edge and structural corner falloff.
            gradient(c,20,106,380,132,
                    room==1?Color.rgb(66,55,45):room==2?Color.rgb(42,50,46):Color.rgb(35,48,63),
                    Color.argb(0,8,10,14),0);
            rect(c,20,106,27,423,Color.argb(34,0,0,0),2);
            rect(c,373,106,380,423,Color.argb(42,0,0,0),2);

            // Soft practical-light pools; warmer in the study, colder in the facility.
            int light = room==1?Color.argb(34,255,190,112):
                        room==2?Color.argb(23,194,177,126):Color.argb(31,100,190,224);
            glow(c,room==1?207:room==2?245:138,room==1?285:room==2?300:230,
                    room==1?92:room==2?78:105,light,Color.TRANSPARENT);

            // Contact shadows under furniture and along the floor line.
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(245,411,110,
                    new int[]{Color.argb(105,0,0,0),Color.argb(0,0,0,0)},
                    null,Shader.TileMode.CLAMP));
            c.drawOval(135,386,370,452,p);
            p.setShader(null);
            p.setShader(new RadialGradient(100,414,72,
                    new int[]{Color.argb(78,0,0,0),Color.argb(0,0,0,0)},
                    null,Shader.TileMode.CLAMP));
            c.drawOval(26,393,176,449,p);
            p.setShader(null);

            // Fine floor wear and small reflected highlights.
            for(int i=0;i<26;i++) {
                float x=27+((i*67+room*23)%344);
                float y=430+((i*29+room*11)%43);
                float len=5+(i%7)*3;
                line(c,x,y,Math.min(376,x+len),y+0.6f,
                        Color.argb(17+(i%4)*5,238,205,157),.65f);
            }
            for(int i=0;i<11;i++) {
                float x=35+((i*83+room*17)%325);
                float y=145+((i*53+room*31)%245);
                circle(c,x,y,0.8f+(i%2)*.45f,
                        Color.argb(22+(i%3)*9,235,220,190));
            }

            // Subtle cinematic edge vignette without covering interactive objects.
            rect(c,20,106,380,112,Color.argb(42,0,0,0),1);
            rect(c,20,417,380,423,Color.argb(35,0,0,0),1);
        }

        private android.graphics.Path path(float[] pts) {
            android.graphics.Path path=new android.graphics.Path();
            path.moveTo(pts[0],pts[1]);
            for(int i=2;i<pts.length;i+=2) path.lineTo(pts[i],pts[i+1]);
            path.close(); return path;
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
            if (inspectOpen) {
                if (x>300 && y>160 && y<205) {
                    inspectOpen=false; inspectAction=""; invalidate(); return true;
                }
                if (y>535 && y<590) {
                    String action=inspectAction;
                    inspectOpen=false; inspectAction=""; invalidate();
                    act(action); return true;
                }
                return true;
            }
            if(y>690&&y<746&&x>290) { showHint(); return true; }
            if(y>=98&&y<=488) {
                for(Hotspot s:spots) if(s.r.contains(x,y)){
                    inspectAction=s.action; inspectOpen=true; invalidate(); return true;
                }
            }
            invalidate();
            return true;
        }


        private void drawInspectOverlay(Canvas c) {
            rect(c,18,96,382,665,Color.argb(235,3,7,12),18);
            rect(c,28,108,372,650,Color.rgb(24,34,47),16);
            txt(c,"OBJECT INSPECTION",48,143,11,teal,true);
            rect(c,310,119,355,158,Color.rgb(55,66,78),9);
            center(c,"X",332,145,17,ink,true);
            String title, detail;
            switch(inspectAction) {
                case "revealPainting": title="FRAMED PAINTING"; detail="The frame is loose. Lift it to check behind."; break;
                case "hiddenNote": title="HIDDEN NOTE"; detail="An aged paper note is pinned behind the painting."; break;
                case "clue1": title="NOTE CLUE"; detail="The note contains a three-digit sequence."; break;
                case "drawer": title="LOCKED DESK DRAWER"; detail="A small number lock is fitted to the drawer."; break;
                case "door1": title="STUDY EXIT DOOR"; detail="A brass lock secures this old timber door."; break;
                case "clue2": title="ARCHIVE BOOKSHELF"; detail="One book is pulled forward. Check its pages."; break;
                case "chest": title="METAL STORAGE CHEST"; detail="A three-digit combination lock protects it."; break;
                case "door2": title="KEYCARD ACCESS DOOR"; detail="The electronic reader controls this door."; break;
                case "panel": title="SECURITY CONTROL PANEL"; detail="The override console is waiting for a code."; break;
                case "clue3": title="WALL CODE DISPLAY"; detail="Four symbols are arranged left to right."; break;
                default: title="EMERGENCY BULKHEAD"; detail="The heavy door is connected to the control panel."; break;
            }
            center(c,title,200,190,13,ink,true);
            rect(c,48,207,352,465,Color.rgb(10,16,23),12);
            drawInspectArt(c,inspectAction);
            center(c,detail,200,497,9,muted,false);
            rect(c,48,535,352,590,teal,12);
            center(c,"INSPECT / CONTINUE",200,569,14,Color.rgb(6,24,22),true);
            center(c,"Close with X",200,621,9,muted,false);
        }

        private void drawInspectArt(Canvas c,String action) {
            if(action.equals("clue1")) {
                rect(c,104,222,296,450,Color.rgb(85,57,35),7);
                rect(c,114,232,286,440,Color.rgb(177,137,82),4);
                gradient(c,124,242,276,430,Color.rgb(113,145,143),Color.rgb(37,54,48),2);
                glow(c,220,287,45,Color.argb(65,255,208,130),Color.TRANSPARENT);
                circle(c,225,285,25,Color.rgb(225,178,107));
                color(Color.rgb(61,82,65));
                c.drawPath(path(new float[]{126,402,165,343,193,374,226,330,274,392,274,427,126,427}),p);
                line(c,143,251,205,251,Color.argb(80,255,255,255),2);
            } else if(action.equals("drawer")) {
                rect(c,72,245,328,420,Color.rgb(52,34,23),8);
                wood(c,82,253,318,410,Color.rgb(117,76,44));
                rect(c,112,292,288,383,Color.rgb(39,27,20),5);
                wood(c,119,299,281,376,Color.rgb(88,57,35));
                rect(c,172,323,228,357,Color.rgb(24,29,31),5);
                center(c,"3 1 4",200,347,18,gold,true);
            } else if(action.equals("door1") || action.equals("door2") || action.equals("exit")) {
                rect(c,112,220,288,452,Color.rgb(8,12,15),8);
                if(action.equals("door1")) wood(c,122,230,278,442,Color.rgb(112,73,44));
                else gradient(c,122,230,278,442,Color.rgb(102,119,119),Color.rgb(23,39,45),5);
                rect(c,143,251,257,321,Color.argb(100,0,0,0),5);
                rect(c,143,340,257,418,Color.argb(100,0,0,0),5);
                circle(c,255,337,7,gold);
                if(action.equals("door2")) {
                    rect(c,76,323,116,405,Color.rgb(25,34,37),5);
                    rect(c,84,333,108,378,Color.rgb(48,65,65),3);
                    circle(c,96,320,7,card?teal:Color.rgb(190,61,49));
                }
                if(action.equals("exit")) rect(c,153,270,247,286,Color.rgb(50,105,81),3);
            } else if(action.equals("clue2")) {
                rect(c,67,232,333,444,Color.rgb(63,43,29),7);
                wood(c,75,240,325,436,Color.rgb(103,69,43));
                for(int row=0;row<3;row++) {
                    rect(c,89,290+row*48,311,300+row*48,Color.rgb(35,27,20),2);
                    for(int col=0;col<7;col++) {
                        int x=94+col*30, y=282+row*48;
                        int[] colors={0xff536653,0xff8b4939,0xffb18a4c,0xff46596b,0xff78634b};
                        rect(c,x,y-28,x+23,y,colors[(col+row)%5],2);
                    }
                }
            } else if(action.equals("chest")) {
                rect(c,67,270,333,420,Color.rgb(18,24,28),12);
                metal(c,78,258,322,405);
                rect(c,91,306,309,395,Color.rgb(63,76,79),5);
                rect(c,167,325,233,381,Color.rgb(28,35,38),6);
                rect(c,178,335,222,370,Color.rgb(147,123,76),4);
                circle(c,200,352,6,Color.rgb(24,29,30));
            } else if(action.equals("hiddenNote") || action.equals("clue1")) {
                rect(c,105,220,295,453,Color.rgb(46,35,25),5);
                rect(c,113,228,287,445,Color.rgb(213,194,151),3);
                center(c,"PRIVATE NOTE",200,269,16,Color.rgb(86,62,39),true);
                line(c,137,294,263,294,Color.rgb(137,111,77),1.3f);
                center(c,"3  -  1  -  4",200,341,29,Color.rgb(71,51,34),true);
                line(c,137,367,263,367,Color.rgb(137,111,77),1.3f);
                center(c,"Remember this code",200,399,11,Color.rgb(91,69,46),false);
            } else if(action.equals("panel")) {
                rect(c,73,222,327,449,Color.rgb(37,50,62),12);
                rect(c,91,240,309,353,Color.rgb(5,15,21),7);
                gradient(c,99,248,301,345,Color.rgb(16,81,86),Color.rgb(4,25,34),4);
                center(c,"SECURITY OVERRIDE",200,279,13,teal,true);
                center(c,"_  _  _  _",200,324,27,ink,true);
                for(int y=371;y<425;y+=25) for(int x=111;x<291;x+=42) {
                    rect(c,x,y,x+28,y+17,Color.rgb(16,26,32),4);
                    rect(c,x+3,y+3,x+25,y+13,Color.rgb(99,119,126),3);
                }
            } else {
                rect(c,65,265,335,405,Color.rgb(24,35,46),8);
                for(int i=0;i<4;i++) {
                    rect(c,82+i*59,288,132+i*59,377,Color.rgb(55,71,82),7);
                    center(c,new String[]{"2","0","4","8"}[i],107+i*59,346,34,gold,true);
                }
                glow(c,200,330,120,Color.argb(25,73,192,210),Color.TRANSPARENT);
            }
        }

        private void act(String a) {
            if(a.equals("revealPainting")) {
                paintingMoved=true;
                invalidate();
                Toast.makeText(MainActivity.this,"You moved the painting. Something is hidden behind it.",Toast.LENGTH_SHORT).show();
            } else if(a.equals("hiddenNote")) {
                clue1=true;
                invalidate();
                message("Note behind the painting","The faded note reads: 3 - 1 - 4. Remember the sequence.");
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
            room=1;clue1=false;paintingMoved=false;key=false;chest=false;clue2=false;card=false;clue3=false;escaped=false;inspectOpen=false;inspectAction="";items.clear();invalidate();
        }
    }
}
