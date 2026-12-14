package com.zero.game;

import android.app.Activity;
import android.os.Bundle;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;

public class MainActivity extends Activity {
    private GameView game;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(5894 | 1024 | 512 | 4096);
        FrameLayout root = new FrameLayout(this);
        game = new GameView();
        root.addView(game);
        TextView title = new TextView(this);
        title.setText("ZERO  •  CHAPTER 01");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setShadowLayer(8, 2, 2, Color.BLACK);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
        hp.setMargins(28,22,0,0);
        root.addView(title,hp);
        Joystick joystick = new Joystick();
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(dp(164),dp(164),Gravity.BOTTOM|Gravity.LEFT);
        jp.setMargins(dp(22),0,0,dp(24));
        root.addView(joystick,jp);

        TextView hint = new TextView(this);
        hint.setText("RIGHT SIDE: LOOK AROUND");
        hint.setTextColor(0xCCFFFFFF);
        hint.setTextSize(11);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin=18;
        root.addView(hint,bp);
        setContentView(root);
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    class Joystick extends View {
        private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float centerX,centerY,radius,knobX,knobY;
        private int pointerId=-1;

        Joystick() {
            super(MainActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            base.setColor(0x553D5263);
            ring.setColor(0xBBD8E4EA);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(dp(2));
            knob.setColor(0xDDEAF2F6);
            shine.setColor(0x55FFFFFF);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            centerX=getWidth()*0.5f;
            centerY=getHeight()*0.5f;
            radius=Math.min(getWidth(),getHeight())*0.39f;
            if(pointerId==-1){knobX=centerX;knobY=centerY;}
            canvas.drawCircle(centerX,centerY,radius,base);
            canvas.drawCircle(centerX,centerY,radius,ring);
            canvas.drawCircle(centerX,centerY,radius*0.66f,shine);
            canvas.drawCircle(knobX,knobY,radius*0.43f,knob);
            canvas.drawCircle(knobX,knobY,radius*0.43f,ring);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked();
            int index=event.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN) {
                if(pointerId==-1) pointerId=event.getPointerId(index);
                updateStick(event.getX(index),event.getY(index));
                return true;
            }
            if(action==MotionEvent.ACTION_MOVE && pointerId!=-1) {
                for(int i=0;i<event.getPointerCount();i++) {
                    if(event.getPointerId(i)==pointerId) {
                        updateStick(event.getX(i),event.getY(i));
                        break;
                    }
                }
                return true;
            }
            if((action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP) &&
                    event.getPointerId(index)==pointerId || action==MotionEvent.ACTION_CANCEL) {
                pointerId=-1;
                knobX=centerX; knobY=centerY;
                game.renderer.move(0,0);
                invalidate();
                return true;
            }
            return true;
        }

        private void updateStick(float x,float y) {
            float dx=x-centerX,dy=y-centerY;
            float distance=(float)Math.sqrt(dx*dx+dy*dy);
            float limit=radius*0.62f;
            if(distance>limit){dx=dx/distance*limit;dy=dy/distance*limit;}
            knobX=centerX+dx; knobY=centerY+dy;
            float nx=dx/limit, ny=dy/limit;
            game.renderer.move(-nx,-ny);
            invalidate();
        }
    }

    @Override protected void onPause(){super.onPause();if(game!=null)game.onPause();}
    @Override protected void onResume(){super.onResume();if(game!=null)game.onResume();}

    class GameView extends GLSurfaceView {
        GameRenderer renderer;
        float moveX,moveY,lookX,lookY;
        int movePointer=-1,lookPointer=-1;
        float lastX,lastY;
        GameView(){
            super(MainActivity.this);
            setEGLContextClientVersion(2);
            renderer=new GameRenderer(MainActivity.this);
            setRenderer(renderer);
            setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked(), index=e.getActionIndex(), id=e.getPointerId(index);
            float x=e.getX(index), y=e.getY(index), mid=getWidth()*0.5f;
            if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN){
                if(x<mid && movePointer==-1){movePointer=id;lastX=x;lastY=y;}
                else if(x>=mid && lookPointer==-1){lookPointer=id;lastX=x;lastY=y;}
            } else if(action==MotionEvent.ACTION_MOVE){
                for(int i=0;i<e.getPointerCount();i++){
                    int pid=e.getPointerId(i);float px=e.getX(i),py=e.getY(i);
                    if(pid==movePointer){moveX=clamp((px-lastX)/100f);moveY=clamp((py-lastY)/100f);}
                    if(pid==lookPointer){renderer.turn((px-lastX)*0.25f,(py-lastY)*0.18f);lastX=px;lastY=py;}
                }
            } else if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP || action==MotionEvent.ACTION_CANCEL){
                if(id==movePointer){movePointer=-1;moveX=moveY=0;}
                if(id==lookPointer)lookPointer=-1;
            }
            renderer.move(moveX,moveY);
            return true;
        }
        float clamp(float v){return Math.max(-1,Math.min(1,v));}
    }
}
