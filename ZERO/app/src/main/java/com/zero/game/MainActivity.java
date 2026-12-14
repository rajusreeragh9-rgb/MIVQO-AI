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
        TextView hint = new TextView(this);
        hint.setText("LEFT: MOVE     RIGHT: LOOK AROUND");
        hint.setTextColor(0xCCFFFFFF);
        hint.setTextSize(11);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin=18;
        root.addView(hint,bp);
        setContentView(root);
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
            renderer=new GameRenderer();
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
