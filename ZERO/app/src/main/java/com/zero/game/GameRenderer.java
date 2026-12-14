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
        "float light=0.48+0.72*diffuse; vec3 col=uColor.rgb*light; " +
        "vec3 viewDir=normalize(vec3(0.0,1.0,0.5)); float spec=pow(max(dot(reflect(-normalize(uLight),normalize(vNormal)),viewDir),0.0),18.0)*0.10; " +
        "col+=vec3(spec); float fog=smoothstep(34.0,86.0,vDepth); col=mix(col,vec3(0.105,0.145,0.19),fog); " +
        "gl_FragColor=vec4(col,uColor.a); }";

    private int program, posHandle, normalHandle, mvpHandle, modelHandle, colorHandle, lightHandle;
    private final float[] projection=new float[16], view=new float[16], model=new float[16], mvp=new float[16], temp=new float[16];
    private FloatBuffer cube, sphereVertices;
    private java.nio.ShortBuffer sphereIndices;
    private int sphereIndexCount;
    private volatile float moveX, moveY, yaw=0, pitch=-8;
    private float px=0, pz=4;
    private float walkTime=0;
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
        createSphereMesh();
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
        float speed=Math.min(1f,(float)Math.sqrt(moveX*moveX+moveY*moveY));
        walkTime+=dt*(4.5f+speed*8f);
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
        // Concrete curb edges and small grass verges
        box(-5.85f,0.10f,0,0.16f,0.20f,90,0.48f,0.49f,0.45f);
        box(5.85f,0.10f,0,0.16f,0.20f,90,0.48f,0.49f,0.45f);
        box(-7.15f,0.025f,0,1.9f,0.08f,90,0.12f,0.25f,0.13f);
        box(7.15f,0.025f,0,1.9f,0.08f,90,0.12f,0.25f,0.13f);
        for(int z=-42;z<45;z+=8) box(0,0.012f,z,0.12f,0.025f,3.2f,0.82f,0.75f,0.48f);
        // Crosswalk, lane separators and drainage details
        for(int k=-3;k<=3;k++) box(k*1.12f,0.018f,5.0f,0.72f,0.028f,2.15f,0.82f,0.83f,0.78f);
        box(-2.25f,0.014f,-1.5f,0.055f,0.02f,88,0.62f,0.64f,0.62f);
        box(2.25f,0.014f,-1.5f,0.055f,0.02f,88,0.62f,0.64f,0.62f);
        for(int z=-38;z<=38;z+=10){ box(-5.55f,0.085f,z,0.20f,0.018f,0.65f,0.18f,0.19f,0.18f); box(5.55f,0.085f,z,0.20f,0.018f,0.65f,0.18f,0.19f,0.18f); }

        // City blocks with varied building silhouettes and lit windows
        for(int i=-4;i<=4;i++){
            float x=i*8.0f;
            float h1=7.0f+((i*i+3)%5)*2.0f;
            box(x, h1*0.5f, -19, 5.5f,h1,6.0f,0.20f+0.012f*(i+4),0.25f,0.30f);
            box(x, h1+0.25f, -19, 5.65f,0.5f,6.1f,0.12f,0.16f,0.19f);
            float h2=5.5f+((i+8)%4)*1.8f;
            box(x,h2*0.5f,19,5.8f,h2,6.5f,0.25f,0.28f,0.30f);
            // Recessed-looking windows on the street-facing facade
            for(int floor=1;floor<=(int)(h1/2.1f);floor++){
                for(int win=-1;win<=1;win++){
                    float wy=h1-floor*1.65f;
                    box(x+win*1.45f,wy,-15.92f,0.78f,0.90f,0.045f,0.055f,0.09f,0.12f);
                    box(x+win*1.45f,wy,-15.86f,0.60f,0.70f,0.025f,0.48f,0.62f,0.68f);
                    box(x+win*1.45f,wy-0.43f,-15.82f,0.82f,0.055f,0.10f,0.12f,0.15f,0.17f);
                }
            }
            // Roof parapet, facade bands, balconies and entrance canopy
            box(x,h1+0.62f,-19,5.7f,0.18f,6.2f,0.16f,0.20f,0.23f);
            box(x,h1*0.12f,-15.88f,1.05f,1.65f,0.06f,0.07f,0.10f,0.12f);
            box(x,h1*0.12f+0.88f,-15.72f,1.45f,0.12f,0.45f,0.32f,0.36f,0.39f);
            for(int floor=1;floor<=(int)(h1/2.1f);floor++){
                float fy=h1-floor*1.65f;
                box(x,fy+0.58f,-15.84f,5.42f,0.07f,0.08f,0.34f,0.37f,0.39f);
                if((i+floor)%2==0){
                    box(x,fy-0.62f,-15.72f,4.8f,0.07f,0.35f,0.20f,0.23f,0.25f);
                    for(int rail=-2;rail<=2;rail++) box(x+rail*0.78f,fy-0.42f,-15.52f,0.035f,0.38f,0.035f,0.48f,0.51f,0.51f);
                }
            }
            // Storefront awning and side facade accent
            box(x,1.85f,-15.70f,2.65f,0.16f,0.48f,0.55f,0.24f,0.16f);
            box(x-2.70f,h1*0.52f,-15.91f,0.10f,h1*0.92f,0.12f,0.13f,0.18f,0.21f);
            // Rear block windows
            for(int floor=1;floor<=(int)(h2/2.0f);floor++){
                for(int win=-1;win<=1;win++){
                    box(x+win*1.5f,h2-floor*1.45f,15.70f,0.78f,0.72f,0.04f,0.40f,0.54f,0.60f);
                }
            }
        }

        // Parked cars
        for(int z=-30;z<=30;z+=20){
            car(-3.1f,z,0.92f,0.48f,0.38f,0.12f,0.15f,0.19f);
            car(3.0f,z+8,0.92f,0.48f,0.38f,0.42f,0.12f,0.10f);
        }

        // Street furniture, planters, benches, bins and bus-stop shelter
        for(int z=-28;z<=28;z+=14){
            bench(-5.0f,z); bench(5.0f,z+6);
            box(-8.0f,0.42f,z+3,0.55f,0.82f,0.55f,0.20f,0.25f,0.25f);
            box(8.0f,0.42f,z-3,0.55f,0.82f,0.55f,0.20f,0.25f,0.25f);
            for(int p=-1;p<=1;p++) box(-8.0f+p*0.15f,0.86f,z+3,0.035f,0.08f,0.035f,0.68f,0.72f,0.68f);
        }
        // Bus shelter with glass panels
        box(-5.0f,1.55f,-8.0f,3.0f,0.12f,1.1f,0.16f,0.19f,0.22f);
        box(-6.35f,1.0f,-8.0f,0.07f,1.8f,1.0f,0.25f,0.42f,0.48f);
        box(-3.65f,1.0f,-8.0f,0.07f,1.8f,1.0f,0.25f,0.42f,0.48f);
        box(-5.0f,1.0f,-8.48f,2.7f,1.8f,0.035f,0.28f,0.47f,0.52f);
        box(-5.0f,2.55f,-8.0f,3.25f,0.14f,1.25f,0.12f,0.15f,0.18f);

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

        // Additional roadside vegetation and layered tree crowns
        for(int z=-34;z<=34;z+=8){
            shrub(-8.25f,z); shrub(8.25f,z+4);
        }

        // Player shadow and character: head, torso, animated arms and legs
        sphere(px,0.045f,pz,0.48f,0.025f,0.34f,0.035f,0.045f,0.045f);
        float stride=(float)Math.sin(walkTime)*0.24f*speed;
        float armSwing=(float)Math.sin(walkTime+Math.PI)*0.22f*speed;
        float bob=(float)Math.abs(Math.sin(walkTime))*0.045f*speed;
        box(px,1.45f+bob,pz,0.58f,0.95f,0.34f,0.10f,0.16f,0.23f);
        sphere(px,2.12f+bob,pz,0.24f,0.27f,0.23f,0.63f,0.46f,0.34f);
        // Hair and simple facial details facing the camera
        sphere(px,2.31f+bob,pz-0.015f,0.245f,0.12f,0.235f,0.055f,0.045f,0.04f);
        box(px-0.085f,2.14f+bob,pz+0.205f,0.035f,0.035f,0.018f,0.035f,0.025f,0.02f);
        box(px+0.085f,2.14f+bob,pz+0.205f,0.035f,0.035f,0.018f,0.035f,0.025f,0.02f);
        box(px-0.39f,1.48f+bob+armSwing,pz,0.18f,0.72f,0.19f,0.10f,0.14f,0.20f);
        box(px+0.39f,1.48f+bob-armSwing,pz,0.18f,0.72f,0.19f,0.10f,0.14f,0.20f);
        box(px-0.17f,0.55f+stride,pz,0.21f,0.65f,0.23f,0.055f,0.07f,0.10f);
        box(px+0.17f,0.55f-stride,pz,0.21f,0.65f,0.23f,0.055f,0.07f,0.10f);
    }

    private void bench(float x,float z){
        box(x,0.52f,z,1.35f,0.12f,0.42f,0.38f,0.24f,0.12f);
        box(x,0.88f,z+0.18f,1.35f,0.62f,0.10f,0.38f,0.24f,0.12f);
        for(int side=-1;side<=1;side+=2){
            box(x+side*0.52f,0.27f,z,0.08f,0.52f,0.10f,0.16f,0.18f,0.19f);
        }
    }

    private void shrub(float x,float z){
        sphere(x,0.48f,z,0.42f,0.48f,0.42f,0.10f,0.25f,0.13f);
        sphere(x+0.22f,0.40f,z+0.12f,0.30f,0.34f,0.32f,0.13f,0.31f,0.16f);
    }

    private void tree(float x,float z){
        box(x,1.0f,z,0.22f,2.0f,0.22f,0.25f,0.16f,0.10f);
        sphere(x,2.45f,z,0.92f,1.00f,0.92f,0.10f,0.27f,0.18f);
        sphere(x,3.15f,z,0.66f,0.72f,0.66f,0.13f,0.34f,0.21f);
    }

    private void car(float x,float z,float r,float g,float b,float cr,float cg,float cb){
        box(x,0.58f,z,1.75f,0.62f,3.1f,r,g,b);
        box(x,1.02f,z-0.12f,1.48f,0.55f,1.65f,0.20f,0.27f,0.31f);
        box(x-0.53f,0.62f,z-1.57f,0.25f,0.18f,0.08f,0.95f,0.83f,0.55f);
        box(x+0.53f,0.62f,z-1.57f,0.25f,0.18f,0.08f,0.95f,0.83f,0.55f);
        box(x,0.94f,z-0.12f,1.18f,0.36f,1.22f,0.13f,0.18f,0.20f);
        box(x,0.94f,z+0.42f,1.12f,0.36f,0.04f,0.12f,0.16f,0.18f);
        sphere(x,0.12f,z,0.98f,0.035f,1.55f,0.035f,0.045f,0.045f);
        sphere(x-0.82f,0.30f,z-0.92f,0.27f,0.27f,0.22f,0.045f,0.05f,0.06f);
        sphere(x+0.82f,0.30f,z-0.92f,0.27f,0.27f,0.22f,0.045f,0.05f,0.06f);
        sphere(x-0.82f,0.30f,z+0.92f,0.27f,0.27f,0.22f,0.045f,0.05f,0.06f);
        sphere(x+0.82f,0.30f,z+0.92f,0.27f,0.27f,0.22f,0.045f,0.05f,0.06f);
    }

    private void createSphereMesh(){
        int stacks=12, slices=16;
        float[] data=new float[(stacks+1)*(slices+1)*6];
        short[] idx=new short[stacks*slices*6];
        int p=0;
        for(int i=0;i<=stacks;i++){
            double v=Math.PI*i/stacks;
            for(int j=0;j<=slices;j++){
                double u=2.0*Math.PI*j/slices;
                float nx=(float)(Math.sin(v)*Math.cos(u));
                float ny=(float)Math.cos(v);
                float nz=(float)(Math.sin(v)*Math.sin(u));
                data[p++]=nx*0.5f; data[p++]=ny*0.5f; data[p++]=nz*0.5f;
                data[p++]=nx; data[p++]=ny; data[p++]=nz;
            }
        }
        p=0;
        for(int i=0;i<stacks;i++) for(int j=0;j<slices;j++){
            short a=(short)(i*(slices+1)+j), b=(short)(a+slices+1);
            idx[p++]=a; idx[p++]=b; idx[p++]=(short)(a+1);
            idx[p++]=(short)(a+1); idx[p++]=b; idx[p++]=(short)(b+1);
        }
        sphereVertices=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        sphereVertices.put(data).position(0);
        sphereIndices=ByteBuffer.allocateDirect(idx.length*2).order(ByteOrder.nativeOrder()).asShortBuffer();
        sphereIndices.put(idx).position(0);
        sphereIndexCount=idx.length;
    }

    private void sphere(float x,float y,float z,float sx,float sy,float sz,float r,float g,float b){
        Matrix.setIdentityM(model,0); Matrix.translateM(model,0,x,y,z); Matrix.scaleM(model,0,sx*2f,sy*2f,sz*2f);
        Matrix.multiplyMM(temp,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,temp,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(modelHandle,1,false,model,0);
        GLES20.glUniform4f(colorHandle,r,g,b,1f);
        sphereVertices.position(0);
        GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,24,sphereVertices);
        sphereVertices.position(3);
        GLES20.glVertexAttribPointer(normalHandle,3,GLES20.GL_FLOAT,false,24,sphereVertices);
        sphereIndices.position(0);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,sphereIndexCount,GLES20.GL_UNSIGNED_SHORT,sphereIndices);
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
