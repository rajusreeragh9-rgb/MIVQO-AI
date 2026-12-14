package com.zero.game;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public class GameRenderer implements GLSurfaceView.Renderer {
    private final Context appContext;
    private GlbHandRenderer handRenderer;
    private VoxelWorld voxelWorld;
    public GameRenderer(Context context) { this.appContext=context.getApplicationContext(); }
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
        voxelWorld=new VoxelWorld();
        voxelWorld.create();
        handRenderer=new GlbHandRenderer(appContext);
        handRenderer.load();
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
        // First-person camera: eye height, looking along the player's facing direction.
        float eyeY=1.66f;
        float lookX=px+(float)Math.sin(a)*10.0f;
        float lookY=eyeY-(float)Math.sin(Math.toRadians(pitch))*10.0f;
        float lookZ=pz-(float)Math.cos(a)*10.0f;
        Matrix.setLookAtM(view,0,px,eyeY,pz,lookX,lookY,lookZ,0,1,0);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT|GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(posHandle); GLES20.glEnableVertexAttribArray(normalHandle);
        cube.position(0); GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,24,cube);
        cube.position(3); GLES20.glVertexAttribPointer(normalHandle,3,GLES20.GL_FLOAT,false,24,cube);
        GLES20.glUniform3f(lightHandle,-0.45f,0.85f,0.35f);

        // Chunked voxel engine: render exposed block faces from generated world chunks.
        if(voxelWorld!=null) voxelWorld.draw(projection,view,px,pz);

        // First-person view: hide the full player model and render only the visible forearms and hands.
        if(handRenderer!=null && handRenderer.isLoaded()) handRenderer.draw(projection,view,px,pz,yaw,(float)Math.abs(Math.sin(walkTime))*0.018f*speed);
        else { GLES20.glUseProgram(program); drawFirstPersonArms(a, speed, walkTime); }

    }



    private void drawVoxelWorld(){
        // ZERO Chapter 01: Minecraft-inspired block forest.
        // Generate the visible terrain around the player so the world continues as they explore.
        final float B=2.0f;
        int centerX=(int)Math.floor(px/B);
        int centerZ=(int)Math.floor(pz/B);

        for(int gz=-12;gz<=12;gz++){
            for(int gx=-12;gx<=12;gx++){
                int wxBlock=centerX+gx;
                int wzBlock=centerZ+gz;
                float wx=wxBlock*B;
                float wz=wzBlock*B;
                float distance=(float)Math.sqrt(gx*gx+(gz-2)*(gz-2));
                float wave=(float)(Math.sin(wxBlock*0.31f+wzBlock*0.17f)*0.55f
                    +Math.cos(wzBlock*0.27f-wxBlock*0.13f)*0.45f);
                int height=distance<3.5f?0:Math.max(0,Math.min(4,(int)Math.floor((wave+0.65f)*1.65f)));
                for(int layer=0;layer<=height;layer++){
                    float cy=-1.0f+layer*B;
                    if(layer==height){
                        // Grass top blocks.
                        box(wx,cy,wz,B,B,B,0.24f+0.025f*(wxBlock&1),0.49f+0.025f*(wzBlock&1),0.18f);
                    }else if(layer>=height-2){
                        // Dirt directly below grass.
                        box(wx,cy,wz,B,B,B,0.39f,0.25f,0.14f);
                    }else{
                        // Stone deep under the soil.
                        box(wx,cy,wz,B,B,B,0.40f,0.42f,0.44f);
                    }
                }
                // Exposed stone on mountain slopes.
                if(height>=3 && Math.floorMod(wxBlock*13+wzBlock*7,5)==0){
                    box(wx,0.10f+height*0.15f,wz,B*0.96f,0.22f,B*0.96f,0.43f,0.45f,0.47f);
                }
            }
        }

        // Procedural block trees. Their positions are deterministic in world coordinates.
        for(int gz=-11;gz<=11;gz++){
            for(int gx=-11;gx<=11;gx++){
                int tx=centerX+gx, tz=centerZ+gz;
                if(Math.floorMod(tx*17+tz*31,19)!=0) continue;
                if(Math.abs(gx)<3 && Math.abs(gz-2)<4) continue; // keep the spawn clearing open
                float x=tx*B, z=tz*B;
                float trunkHeight=2.0f;
                box(x,1.0f+trunkHeight*0.5f,z,0.62f,trunkHeight,0.62f,0.31f,0.19f,0.10f);
                box(x,3.0f,z,2.2f,1.8f,2.2f,0.12f,0.36f,0.15f);
                box(x-0.72f,2.65f,z+0.38f,1.45f,1.35f,1.45f,0.15f,0.40f,0.17f);
                box(x+0.70f,3.18f,z-0.32f,1.45f,1.35f,1.45f,0.10f,0.31f,0.13f);
                box(x,4.05f,z,1.15f,1.05f,1.15f,0.13f,0.37f,0.15f);
            }
        }

        // Scattered block boulders.
        for(int gz=-10;gz<=10;gz+=5){
            for(int gx=-10;gx<=10;gx+=5){
                int bx=centerX+gx, bz=centerZ+gz;
                if(Math.floorMod(bx*5+bz*3,3)==0){
                    float x=bx*B+0.35f,z=bz*B-0.25f;
                    box(x,0.42f,z,1.05f,0.85f,1.10f,0.42f,0.44f,0.46f);
                    box(x+0.18f,0.88f,z-0.12f,0.58f,0.28f,0.62f,0.49f,0.50f,0.52f);
                }
            }
        }

        // A block-built stream in the forest, shifting with the explored area.
        int streamZ=centerZ-10;
        for(int n=-7;n<=7;n++){
            int sx=centerX+n;
            float x=sx*B;
            float z=(streamZ+(int)Math.round(Math.sin(sx*0.35f)*1.5f))*B;
            box(x,-0.18f,z,2.0f,0.18f,2.0f,0.12f,0.36f,0.56f);
        }

        // Small flowers beside the starting trail.
        for(int n=0;n<18;n++){
            float x=px+(n%6-3)*2.1f+0.7f;
            float z=pz-5.0f-(n/6)*2.4f;
            box(x,0.12f,z,0.10f,0.24f,0.10f,0.20f,0.53f,0.16f);
            if((n&1)==0) box(x+0.10f,0.27f,z,0.16f,0.12f,0.16f,0.90f,0.72f,0.20f);
        }
    }

    private float fpX(float side,float forward,float a){
        return px + side*(float)Math.cos(a) + forward*(float)Math.sin(a);
    }

    private float fpZ(float side,float forward,float a){
        return pz + side*(float)Math.sin(a) - forward*(float)Math.cos(a);
    }

    private void drawFirstPersonArms(float a,float speed,float time){
        float sway=(float)Math.sin(time)*0.025f*speed;
        float bob=(float)Math.abs(Math.sin(time))*0.018f*speed;
        for(int sideSign=-1;sideSign<=1;sideSign+=2){
            float side=sideSign;
            float shoulderX=fpX(side*0.43f,0.02f,a);
            float shoulderZ=fpZ(side*0.43f,0.02f,a);
            float elbowX=fpX(side*0.31f,0.39f,a);
            float elbowZ=fpZ(side*0.31f,0.39f,a);
            float wristX=fpX(side*0.18f+sway*side,0.78f,a);
            float wristZ=fpZ(side*0.18f+sway*side,0.78f,a);
            float handX=fpX(side*0.17f+sway*side,0.91f,a);
            float handZ=fpZ(side*0.17f+sway*side,0.91f,a);
            float y1=1.31f-bob, y2=1.16f-bob, y3=1.055f-bob;
            // Tailored dark sleeves with a visible cuff transition.
            limb(shoulderX,y1,shoulderZ,elbowX,y2,elbowZ,0.145f,0.13f,0.145f,0.13f,0.045f,0.060f,0.075f);
            sphere(elbowX,y2,elbowZ,0.105f,0.105f,0.105f,0.052f,0.067f,0.082f);
            limb(elbowX,y2,elbowZ,wristX,y3,wristZ,0.092f,0.085f,0.092f,0.085f,0.045f,0.060f,0.075f);
            limb(fpX(side*0.185f+sway*side,0.72f,a),y3+0.015f,fpZ(side*0.185f+sway*side,0.72f,a),
                 fpX(side*0.185f+sway*side,0.82f,a),y3,fpZ(side*0.185f+sway*side,0.82f,a),
                 0.096f,0.087f,0.096f,0.087f,0.12f,0.14f,0.16f);
            // Anatomical palm, knuckle pads and three tapered-looking finger joints.
            sphere(handX,y3-0.015f,handZ,0.096f,0.058f,0.118f,0.59f,0.41f,0.31f);
            sphere(fpX(side*0.17f+sway*side,0.965f,a),y3+0.004f,
                   fpZ(side*0.17f+sway*side,0.965f,a),0.078f,0.026f,0.038f,
                   0.62f,0.44f,0.34f);
            for(int finger=0;finger<4;finger++){
                float offset=(finger-1.5f)*0.041f;
                float total=(finger==1||finger==2)?0.145f:(finger==0?0.105f:0.118f);
                float base=1.015f;
                float bend=(finger==0||finger==3)?0.012f:0.020f;
                float x0=side*0.17f+offset+sway*side;
                float x1=x0+offset*0.10f;
                float x2=x1+offset*0.06f;
                float fY=y3-0.020f+(finger==0||finger==3?0.006f:0f);
                float xA=fpX(x0,base,a), zA=fpZ(x0,base,a);
                float xB=fpX(x1,base+total*0.57f,a), zB=fpZ(x1,base+total*0.57f,a);
                float xC=fpX(x2,base+total,a), zC=fpZ(x2,base+total,a);
                float radius=finger==1?0.019f:0.017f;
                limb(xA,fY,zA,xB,fY-0.008f,zB,radius,radius,radius*0.92f,radius*0.92f,0.59f,0.41f,0.31f);
                sphere(xB,fY-0.008f,zB,radius*0.94f,radius*0.94f,radius*0.94f,0.61f,0.43f,0.33f);
                limb(xB,fY-0.008f,zB,xC,fY-0.020f,zC,radius*0.88f,radius*0.88f,radius*0.78f,radius*0.78f,0.59f,0.41f,0.31f);
                sphere(xC,fY-0.020f,zC,radius*0.78f,radius*0.78f,radius*0.78f,0.59f,0.41f,0.31f);
                // Small flattened nail plate on the visible back of each fingertip.
                sphere(xC,fY+0.010f,zC-0.008f,radius*0.48f,0.0065f,radius*0.72f,
                       0.72f,0.55f,0.47f);
                // Subtle darker crease at the finger joint.
                sphere(xB,fY+0.006f,zB-0.004f,radius*0.72f,0.0045f,radius*0.24f,
                       0.48f,0.31f,0.25f);
            }
            // Thumb with a broad base and a separate distal joint.
            float thumbSide=side*0.17f-side*0.105f;
            float tx0=fpX(thumbSide,0.925f,a), tz0=fpZ(thumbSide,0.925f,a);
            float tx1=fpX(thumbSide+side*0.055f,1.005f,a), tz1=fpZ(thumbSide+side*0.055f,1.005f,a);
            float tx2=fpX(thumbSide+side*0.092f,1.075f,a), tz2=fpZ(thumbSide+side*0.092f,1.075f,a);
            limb(tx0,y3-0.005f,tz0,tx1,y3-0.025f,tz1,0.030f,0.027f,0.026f,0.024f,0.59f,0.41f,0.31f);
            sphere(tx1,y3-0.025f,tz1,0.025f,0.024f,0.025f,0.61f,0.43f,0.33f);
            limb(tx1,y3-0.025f,tz1,tx2,y3-0.040f,tz2,0.023f,0.021f,0.020f,0.019f,0.59f,0.41f,0.31f);
            sphere(tx2,y3-0.040f,tz2,0.019f,0.019f,0.020f,0.59f,0.41f,0.31f);
            sphere(tx2,y3-0.026f,tz2-0.006f,0.009f,0.005f,0.014f,0.72f,0.55f,0.47f);
        }
    }

    private void limb(float ax,float ay,float az,float bx,float by,float bz,
                       float radiusX,float radiusZ,float endX,float endZ,float r,float g,float bl){
        float dx=bx-ax,dy=by-ay,dz=bz-az;
        float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<0.001f)return;
        float dot=Math.max(-1f,Math.min(1f,dy/len));
        float angle=(float)Math.toDegrees(Math.acos(dot));
        float axisX=dz,axisZ=-dx;
        Matrix.setIdentityM(model,0);
        Matrix.translateM(model,0,(ax+bx)*0.5f,(ay+by)*0.5f,(az+bz)*0.5f);
        if(Math.abs(angle)>0.01f){
            if(Math.abs(axisX)+Math.abs(axisZ)<0.0001f) Matrix.rotateM(model,0,angle,1,0,0);
            else Matrix.rotateM(model,0,angle,axisX,0,axisZ);
        }
        Matrix.scaleM(model,0,radiusX+endX,len*0.58f,radiusZ+endZ);
        Matrix.multiplyMM(temp,0,view,0,model,0);
        Matrix.multiplyMM(mvp,0,projection,0,temp,0);
        GLES20.glUniformMatrix4fv(mvpHandle,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(modelHandle,1,false,model,0);
        GLES20.glUniform4f(colorHandle,r,g,bl,1f);
        sphereVertices.position(0);
        GLES20.glVertexAttribPointer(posHandle,3,GLES20.GL_FLOAT,false,24,sphereVertices);
        sphereVertices.position(3);
        GLES20.glVertexAttribPointer(normalHandle,3,GLES20.GL_FLOAT,false,24,sphereVertices);
        sphereIndices.position(0);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES,sphereIndexCount,GLES20.GL_UNSIGNED_SHORT,sphereIndices);
    }

    private void house(float x,float z,int side,int variant){
        float h=7.2f+Math.abs(variant%3)*1.15f;
        float r=0.55f+0.035f*(variant+3);
        float g=0.48f+0.025f*((variant+5)%4);
        float b=0.39f+0.025f*((variant+7)%3);
        float front=x-side*3.58f;
        // Main two-storey plaster house and foundation
        box(x,h*0.5f,z,7.1f,h,8.8f,r,g,b);
        box(x,0.28f,z,7.35f,0.42f,9.0f,0.30f,0.29f,0.26f);
        // Flat roof, parapet and layered roof edge
        box(x,h+0.16f,z,7.55f,0.30f,9.2f,0.24f,0.25f,0.25f);
        box(x,h+0.38f,z,7.15f,0.12f,8.8f,0.38f,0.37f,0.33f);
        // Front facade columns and horizontal floor band
        box(front,2.0f,z,0.12f,0.12f,8.55f,0.82f,0.77f,0.66f);
        box(front,h*0.52f,z,0.13f,0.16f,8.55f,0.82f,0.77f,0.66f);
        for(int k=-1;k<=1;k+=2){
            box(front, h*0.5f, z+k*4.15f,0.16f,h*0.92f,0.16f,0.83f,0.78f,0.68f);
        }
        // Recessed dark window frames and blue glass on both floors
        for(int floor=0;floor<2;floor++){
            float wy=floor==0?2.05f:5.05f;
            for(int w=-1;w<=1;w++){
                float wz=z+w*2.45f;
                box(front,wy,wz,0.09f,1.22f,1.35f,0.075f,0.085f,0.09f);
                box(front-side*0.055f,wy,wz,0.035f,1.02f,1.13f,0.22f,0.39f,0.48f);
                box(front-side*0.08f,wy,wz,0.035f,0.045f,1.18f,0.72f,0.72f,0.66f);
                box(front-side*0.08f,wy,wz,0.035f,1.05f,0.045f,0.72f,0.72f,0.66f);
                box(front-side*0.08f,wy,wz,0.035f,1.05f,0.045f,0.72f,0.72f,0.66f);
                box(front-side*0.10f,wy-0.64f,wz,0.20f,0.10f,1.52f,0.36f,0.35f,0.31f);
            }
        }
        // Main entrance, steps, door panels and porch canopy
        box(front-side*0.10f,1.25f,z,0.12f,2.45f,1.25f,0.16f,0.10f,0.065f);
        box(front-side*0.18f,1.25f,z-0.28f,0.035f,2.12f,0.48f,0.32f,0.19f,0.11f);
        sphere(front-side*0.22f,1.25f,z+0.42f,0.045f,0.045f,0.045f,0.85f,0.68f,0.30f);
        box(front-side*0.62f,2.58f,z,1.25f,0.16f,2.0f,0.28f,0.22f,0.18f);
        box(front-side*0.45f,0.18f,z,0.75f,0.22f,1.75f,0.52f,0.50f,0.45f);
        // Balcony with low wall and metal railing
        box(front-side*0.28f,4.15f,z,0.55f,0.12f,3.75f,0.45f,0.43f,0.38f);
        box(front-side*0.56f,4.48f,z,0.08f,0.52f,3.75f,0.63f,0.62f,0.56f);
        for(int rail=-2;rail<=2;rail++){
            box(front-side*0.61f,4.48f,z+rail*0.72f,0.07f,0.58f,0.045f,0.22f,0.23f,0.23f);
        }
        // Small side windows, roof water tank and boundary garden
        box(x+side*3.62f,5.1f,z+1.8f,0.05f,1.0f,1.25f,0.20f,0.36f,0.43f);
        box(x+side*3.7f,h+0.85f,z-2.8f,1.15f,1.05f,1.15f,0.43f,0.48f,0.48f);
        box(x,0.42f,z+5.1f,7.5f,0.75f,0.18f,0.55f,0.52f,0.44f);
        for(int gate=-1;gate<=1;gate++){
            box(x+gate*0.7f,0.55f,z+5.22f,0.06f,0.95f,0.05f,0.24f,0.25f,0.24f);
        }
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
        int stacks=20, slices=24;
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
