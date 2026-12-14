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
    private static final String VERT =
        "attribute vec3 aPosition; attribute vec3 aNormal; uniform mat4 uMVP; uniform mat4 uModel; " +
        "varying vec3 vNormal; varying float vDepth; void main(){ vec4 world=uModel*vec4(aPosition,1.0); " +
        "gl_Position=uMVP*vec4(aPosition,1.0); vNormal=mat3(uModel)*aNormal; vDepth=length(world.xyz); }";
    private static final String FRAG =
        "precision mediump float; uniform vec4 uColor; uniform vec3 uLight; " +
        "varying vec3 vNormal; varying float vDepth; void main(){ " +
        "float diffuse=max(dot(normalize(vNormal),normalize(uLight)),0.0); " +
        "float light=0.42+0.68*diffuse; vec3 col=uColor.rgb*light; " +
        "float fog=smoothstep(24.0,62.0,vDepth); col=mix(col,vec3(0.075,0.105,0.13),fog); " +
        "gl_FragColor=vec4(col,uColor.a); }";

    private int program, posHandle, normalHandle, mvpHandle, modelHandle, colorHandle, lightHandle;
    private final float[] projection=new float[16], view=new float[16], model=new float[16], mvp=new float[16], temp=new float[16];
    private FloatBuffer cube;
    private volatile float moveX, moveY, yaw=0, pitch=-8;
    private float px=0, pz=4;
    private long last;
    private final float[] vertices = makeCube();

    private static float[] makeCube() {
        float[] out = new float[36*6];
        float[][] faces = {
            {-0.5f,-0.5f, 0.5f, 0,0,1,  0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f},
            {0.5f,-0.5f,-0.5f, 0,0,-1, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f},
            {-0.5f,-0.5f,-0.5f, -1,0,0, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f},
            {0.5f,-0.5f,0.5f, 1,0,0, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f},
            {-0.5f,0.5f,0.5f, 0,1,0, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f},
            {-0.5f,-0.5f,-0.5f, 0,-1,0, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f}
        };
        int p=0;
        for(float[] f:faces){
            float[] a={f[0],f[1],f[2]}, b={f[6],f[7],f[8]}, c={f[9],f[10],f[11]}, d={f[12],f[13],f[14]};
            float[][] tri={a,b,c,a,c,d};
            for(float[] v:tri){out[p++]=v[0];out[p++]=v[1];out[p++]=v[2];out[p++]=f[3];out[p++]=f[4];out[p++]=f[5];}
        }
        return out;
    }

    @Override public void onSurfaceCreated(GL10 gl,EGLConfig config) {
        GLES20.glClearColor(0.075f,0.105f,0.13f,1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_CULL_FACE);
        int vs=shader(GLES20.GL_VERTEX_SHADER,VERT), fs=shader(GLES20.GL_FRAGMENT_SHADER,FRAG);
        program=GLES20.glCreateProgram();
        GLES20.glAttachShader(program,vs); GLES20.glAttachShader(program,fs); GLES20.glLinkProgram(program);
        posHandle=GLES20.glGetAttribLocation(program,"aPosition");
        normalHandle=GLES20.glGetAttribLocation(program,"aNormal");
        mvpHandle=GLES20.glGetUniformLocation(program,"uMVP");
        modelHandle=GLES20.glGetUniformLocation(program,"uModel");
        colorHandle=GLES20.glGetUniformLocation(program,"uColor");
        lightHandle=GLES20.glGetUniformLocation(program,"uLight");
        cube=ByteBuffer.allocateDirect(vertices.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        cube.put(vertices).position(0);
        last=System.nanoTime();
    }

    private int shader(int type,String source) {
        int s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,source); GLES20.glCompileShader(s); return s;
    }

    @Override public void onSurfaceChanged(GL10 gl,int w,int h) {
        GLES20.glViewport(0,0,w,h);
        Matrix.perspectiveM(projection,0,62f,(float)w/Math.max(1,h),0.1f,120f);
    }

    public void move(float x,float y){moveX=x;moveY=y;}
    public void turn(float dx,float dy){yaw+=dx;pitch=Math.max(-28,Math.min(18,pitch+dy));}

    @Override public void onDrawFrame(GL10 gl) {
        long now=System.nanoTime(); float dt=Math.min(0.05f,(now-last)/1e9f); last=now;
        float a=(float)Math.toRadians(yaw);
        px+=(-moveX*(float)Math.cos(a)+moveY*(float)Math.sin(a))*dt*3.0f;
        pz+=(-moveX*(float)Math.sin(a)-moveY*(float)Math.cos(a))*dt*3.0f;
        float cx=px+(float)Math.sin(a)*8.5f, cz=pz+(float)Math.cos(a)*8.5f;
        Matrix.setLookAtM(view,0,cx,4.0f+pitch*0.035f,cz,px,1.0f,pz,0,1,0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(posHandle); GLES20.glEnableVertexAttribArray(normalHandle);
        cube.position(0); GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,24,cube);
        cube.position(3); GLES20.glVertexAttribPointer(normalHandle,3,GLES20.GL_FLOAT,false,24,cube);
        GLES20.glUniform3f(lightHandle,-0.45f,0.85f,0.35f);

        // Ground, asphalt road and sidewalks
        box(0,-0.22f,0,90,0.35f,90,0.16f,0.22f,0.20f);
        box(0,-0.015f,0,9,0.04f,90,0.075f,0.085f,0.095f);
        box(-5.2f,0.02f,0,1.1f,0.12f,90,0.34f,0.35f,0.33f);
        box(5.2f,0.02f,0,1.1f,0.12f,90,0.34f,0.35f,0.33f);
        for(int z=-42;z<45;z+=8) box(0,0.012f,z,0.12f,0.025f,3.2f,0.82f,0.75f,0.48f);

        // City blocks with varied building silhouettes and lit windows
        for(int i=-4;i<=4;i++){
            float x=i*8.0f;
            float h1=7.0f+((i*i+3)%5)*2.0f;
            box(x, h1*0.5f, -19, 5.5f,h1,6.0f,0.20f+0.012f*(i+4),0.25f,0.30f);
            box(x, h1+0.25f, -19, 5.65f,0.5f,6.1f,0.12f,0.16f,0.19f);
            float h2=5.5f+((i+8)%4)*1.8f;
            box(x,h2*0.5f,19,5.8f,h2,6.5f,0.25f,0.28f,0.30f);
            for(int floor=1;floor<=(int)(h1/2.1f);floor++){
                for(int win=-1;win<=1;win++){
                    box(x+win*1.45f,h1-floor*1.65f,-15.92f,0.72f,0.82f,0.035f,0.78f,0.67f,0.40f);
                }
            }
        }

        // Street lights
        for(int z=-32;z<=32;z+=16){
            box(-6.3f,2.3f,z,0.12f,4.6f,0.12f,0.12f,0.14f,0.15f);
            box(-6.0f,4.55f,z,0.75f,0.10f,0.16f,0.88f,0.78f,0.55f);
            box(6.3f,2.3f,z,0.12f,4.6f,0.12f,0.12f,0.14f,0.15f);
            box(6.0f,4.55f,z,0.75f,0.10f,0.16f,0.88f,0.78f,0.55f);
        }

        // Low-poly trees along the sidewalks
        for(int z=-36;z<=36;z+=12){
            tree(-7.7f,z); tree(7.7f,z+5);
        }

        // Player character: head, torso, arms and legs
        box(px,1.45f,pz,0.58f,0.95f,0.34f,0.16f,0.22f,0.29f);
        box(px,2.12f,pz,0.43f,0.43f,0.40f,0.63f,0.46f,0.34f);
        box(px-0.39f,1.48f,pz,0.18f,0.82f,0.19f,0.13f,0.17f,0.22f);
        box(px+0.39f,1.48f,pz,0.18f,0.82f,0.19f,0.13f,0.17f,0.22f);
        box(px-0.17f,0.55f,pz,0.21f,0.65f,0.23f,0.08f,0.10f,0.13f);
        box(px+0.17f,0.55f,pz,0.21f,0.65f,0.23f,0.08f,0.10f,0.13f);
    }

    private void tree(float x,float z){
        box(x,1.0f,z,0.22f,2.0f,0.22f,0.25f,0.16f,0.10f);
        box(x,2.45f,z,1.65f,1.8f,1.65f,0.10f,0.27f,0.18f);
        box(x,3.15f,z,1.15f,1.15f,1.15f,0.13f,0.34f,0.21f);
    }

    private void box(float x,float y,float z,float sx,float sy,float sz,float r,float g,float b){
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.scaleM(model,0,sx,sy,sz);
        Matrix.multiplyMM(temp,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,temp,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(modelHandle,1,false,model,0);
        GLES20.glUniform4f(colorHandle,r,g,b,1f);
        cube.position(0);
        GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,24,cube);
        cube.position(3);
        GLES20.glVertexAttribPointer(normalHandle,3,GLES20.GL_FLOAT,false,24,cube);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,36);
    }
}
