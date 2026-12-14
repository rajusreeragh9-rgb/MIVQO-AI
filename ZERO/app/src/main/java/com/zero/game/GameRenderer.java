package com.zero.game;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameRenderer implements GLSurfaceView.Renderer {
    private static final String VERT="attribute vec3 aPosition; uniform mat4 uMVP; void main(){gl_Position=uMVP*vec4(aPosition,1.0);}";
    private static final String FRAG="precision mediump float; uniform vec4 uColor; void main(){gl_FragColor=uColor;}";
    private int program,posHandle,mvpHandle,colorHandle;
    private final float[] projection=new float[16],view=new float[16],model=new float[16],mvp=new float[16],temp=new float[16];
    private FloatBuffer cube;
    private volatile float moveX,moveY,yaw=0,pitch=-10;
    private float px=0,pz=3;
    private long last;
    private final float[] vertices={
      -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
      -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f};
    private final short[] indices={0,1,2,0,2,3,4,6,5,4,7,6,0,4,5,0,5,1,3,2,6,3,6,7,1,5,6,1,6,2,0,3,7,0,7,4};
    private java.nio.ShortBuffer indexBuffer;
    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config){
        GLES20.glClearColor(0.035f,0.055f,0.075f,1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        int vs=shader(GLES20.GL_VERTEX_SHADER,VERT),fs=shader(GLES20.GL_FRAGMENT_SHADER,FRAG);
        program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);
        posHandle=GLES20.glGetAttribLocation(program,"aPosition");mvpHandle=GLES20.glGetUniformLocation(program,"uMVP");colorHandle=GLES20.glGetUniformLocation(program,"uColor");
        cube=ByteBuffer.allocateDirect(vertices.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();cube.put(vertices).position(0);
        indexBuffer=ByteBuffer.allocateDirect(indices.length*2).order(ByteOrder.nativeOrder()).asShortBuffer();indexBuffer.put(indices).position(0);
        last=System.nanoTime();
    }
    private int shader(int type,String source){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);return s;}
    @Override public void onSurfaceChanged(GL10 gl,int w,int h){GLES20.glViewport(0,0,w,h);Matrix.perspectiveM(projection,0,65f,(float)w/Math.max(1,h),0.1f,100f);}
    public void move(float x,float y){moveX=x;moveY=y;}
    public void turn(float dx,float dy){yaw+=dx;pitch=Math.max(-35,Math.min(25,pitch+dy));}
    @Override public void onDrawFrame(GL10 gl){
        long now=System.nanoTime();float dt=Math.min(0.05f,(now-last)/1e9f);last=now;
        float a=(float)Math.toRadians(yaw);
        px+=(-moveX*(float)Math.cos(a)+moveY*(float)Math.sin(a))*dt*3.2f;
        pz+=(-moveX*(float)Math.sin(a)-moveY*(float)Math.cos(a))*dt*3.2f;
        float cx=px+(float)Math.sin(a)*7, cz=pz+(float)Math.cos(a)*7;
        Matrix.setLookAtM(view,0,cx,3.7f+pitch*0.035f,cz,px,1.0f,pz,0,1,0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);GLES20.glEnableVertexAttribArray(posHandle);GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,0,cube);
        box(0,-0.18f,0,45,0.3f,45,0.12f,0.18f,0.20f,1);
        for(int i=-4;i<=4;i++){box(i*4,0,-12,2.2f,5+(i%3)*1.5f,2.2f,0.10f,0.15f,0.19f,1);box(i*4,0,15,2.5f,4,2.5f,0.11f,0.17f,0.20f,1);}
        box(px,0.95f,pz,0.62f,1.35f,0.38f,0.72f,0.78f,0.80f,1);
        box(px,1.78f,pz,0.48f,0.48f,0.44f,0.78f,0.65f,0.52f,1);
        box(px-0.2f,0.25f,pz,0.18f,0.55f,0.2f,0.18f,0.22f,0.25f,1);
        box(px+0.2f,0.25f,pz,0.18f,0.55f,0.2f,0.18f,0.22f,0.25f,1);
    }
    private void box(float x,float y,float z,float sx,float sy,float sz,float r,float g,float b,float alpha){
        Matrix.setIdentityM(model,0);Matrix.translateM(model,0,x,y,z);Matrix.scaleM(model,0,sx,sy,sz);
        Matrix.multiplyMM(temp,0,view,0,model,0);Matrix.multiplyMM(mvp,0,projection,0,temp,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);GLES20.glUniform4f(colorHandle,r,g,b,alpha);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,indices.length,GLES20.GL_UNSIGNED_SHORT,indexBuffer);
    }
}
