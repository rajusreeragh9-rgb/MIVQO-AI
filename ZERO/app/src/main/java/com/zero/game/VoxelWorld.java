package com.zero.game;

import android.opengl.GLES20;
import android.opengl.Matrix;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * ZERO voxel terrain core.
 * Chunked block storage + exposed-face mesh generation (no internal cube faces).
 * OpenGL ES 2.0, no external engine or large asset download required.
 */
final class VoxelWorld {
    private static final int CHUNK=16;
    private static final int RADIUS=2;
    private static final int MAX_HEIGHT=18;
    private static final float FOG_R=0.105f, FOG_G=0.145f, FOG_B=0.19f;

    private static final byte AIR=0, GRASS=1, DIRT=2, STONE=3, WOOD=4, LEAVES=5, WATER=6;
    private static final String VS =
        "attribute vec3 aPosition; attribute vec3 aColor; attribute vec3 aNormal; " +
        "uniform mat4 uMvp; uniform mat4 uModel; varying vec3 vColor; varying vec3 vNormal; varying float vDepth; " +
        "void main(){ vec4 w=uModel*vec4(aPosition,1.0); gl_Position=uMvp*vec4(aPosition,1.0); " +
        "vColor=aColor; vNormal=mat3(uModel)*aNormal; vDepth=length(w.xyz); }";
    private static final String FS =
        "precision mediump float; varying vec3 vColor; varying vec3 vNormal; varying float vDepth; uniform vec3 uLight; " +
        "void main(){ float d=max(dot(normalize(vNormal),normalize(uLight)),0.0); " +
        "float l=0.58+0.48*d; float fog=smoothstep(42.0,86.0,vDepth); " +
        "vec3 c=mix(vColor*l,vec3("+FOG_R+","+FOG_G+","+FOG_B+"),fog); gl_FragColor=vec4(c,1.0); }";

    private static final int[][] FACE_CORNERS = {
        {0,1,2,0,2,3}, {4,7,6,4,6,5}, {0,4,5,0,5,1},
        {3,2,6,3,6,7}, {1,5,6,1,6,2}, {0,3,7,0,7,4}
    };
    private static final float[][] CORNERS = {
        {-0.5f,-0.5f,-0.5f},{0.5f,-0.5f,-0.5f},{0.5f,0.5f,-0.5f},{-0.5f,0.5f,-0.5f},
        {-0.5f,-0.5f,0.5f},{0.5f,-0.5f,0.5f},{0.5f,0.5f,0.5f},{-0.5f,0.5f,0.5f}
    };
    private static final float[][] NORMALS = {
        {0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}
    };

    private static final class Chunk {
        final int cx,cz;
        FloatBuffer mesh;
        int vertexCount;
        Chunk(int x,int z){cx=x;cz=z;}
    }

    private final Map<Long,Chunk> chunks=new HashMap<>();
    private int program, posLoc,colorLoc,normalLoc,mvpLoc,modelLoc,lightLoc;
    private final float[] identity=new float[16],mvp=new float[16];
    private boolean ready;

    void create(){
        int vs=compile(GLES20.GL_VERTEX_SHADER,VS), fs=compile(GLES20.GL_FRAGMENT_SHADER,FS);
        program=GLES20.glCreateProgram();
        GLES20.glAttachShader(program,vs); GLES20.glAttachShader(program,fs); GLES20.glLinkProgram(program);
        int[] status=new int[1]; GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,status,0);
        if(status[0]==0) throw new RuntimeException("Voxel shader link failed: "+GLES20.glGetProgramInfoLog(program));
        posLoc=GLES20.glGetAttribLocation(program,"aPosition");
        colorLoc=GLES20.glGetAttribLocation(program,"aColor");
        normalLoc=GLES20.glGetAttribLocation(program,"aNormal");
        mvpLoc=GLES20.glGetUniformLocation(program,"uMvp");
        modelLoc=GLES20.glGetUniformLocation(program,"uModel");
        lightLoc=GLES20.glGetUniformLocation(program,"uLight");
        Matrix.setIdentityM(identity,0);
        ready=true;
    }

    void draw(float[] projection,float[] view,float playerX,float playerZ){
        if(!ready)return;
        int pcx=floorDiv((int)Math.floor(playerX),CHUNK);
        int pcz=floorDiv((int)Math.floor(playerZ),CHUNK);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        for(int z=pcz-RADIUS;z<=pcz+RADIUS;z++){
            for(int x=pcx-RADIUS;x<=pcx+RADIUS;x++){
                long key=key(x,z);
                Chunk c=chunks.get(key);
                if(c==null){c=buildChunk(x,z);chunks.put(key,c);}
                drawChunk(c,projection,view);
            }
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE);
        // Keep memory bounded as the player explores.
        if(chunks.size()>100){
            chunks.entrySet().removeIf(e->Math.abs(e.getValue().cx-pcx)>RADIUS+2 || Math.abs(e.getValue().cz-pcz)>RADIUS+2);
        }
    }

    private Chunk buildChunk(int cx,int cz){
        Chunk chunk=new Chunk(cx,cz);
        FloatBuilder out=new FloatBuilder(18000);
        int ox=cx*CHUNK, oz=cz*CHUNK;
        for(int z=0;z<CHUNK;z++) for(int x=0;x<CHUNK;x++){
            int wx=ox+x,wz=oz+z;
            int top=terrainHeight(wx,wz);
            for(int y=0;y<=top;y++){
                byte type=(y==top)?GRASS:(y>=top-3?DIRT:STONE);
                addBlockFaces(out,wx,y,wz,type,wx, y, wz, cx,cz);
            }
            // Deterministic trees are built from actual voxel blocks.
            if(isTree(wx,wz) && top<MAX_HEIGHT-6){
                for(int y=top+1;y<=top+4;y++) addBlockFaces(out,wx,y,wz,WOOD,wx,y,wz,cx,cz);
                for(int ly=top+3;ly<=top+6;ly++){
                    for(int lx=-2;lx<=2;lx++) for(int lz=-2;lz<=2;lz++){
                        if(Math.abs(lx)+Math.abs(lz)>3)continue;
                        addBlockFaces(out,wx+lx,ly,wz+lz,LEAVES,wx+lx,ly,wz+lz,cx,cz);
                    }
                }
            }
        }
        float[] data=out.toArray();
        chunk.vertexCount=data.length/9;
        chunk.mesh=ByteBuffer.allocateDirect(data.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        chunk.mesh.put(data).position(0);
        return chunk;
    }

    private void addBlockFaces(FloatBuilder out,int wx,int y,int wz,byte type,int bx,int by,int bz,int cx,int cz){
        for(int face=0;face<6;face++){
            int nx=wx+(face==2?-1:face==3?1:0);
            int ny=y+(face==5?-1:face==4?1:0);
            int nz=wz+(face==0?-1:face==1?1:0);
            if(blockAt(nx,ny,nz)!=AIR)continue;
            float[] color=blockColor(type,face,wx,y,wz);
            for(int idx:FACE_CORNERS[face]){
                float[] p=CORNERS[idx];
                out.add(wx+p[0],y+p[1],wz+p[2],color[0],color[1],color[2],
                    NORMALS[face][0],NORMALS[face][1],NORMALS[face][2]);
            }
        }
    }

    private byte blockAt(int x,int y,int z){
        if(y<0)return STONE;
        int h=terrainHeight(x,z);
        if(y<=h)return y==h?GRASS:(y>=h-3?DIRT:STONE);
        if(isTree(x,z) && y<=h+4)return WOOD;
        if(isLeaf(x,y,z))return LEAVES;
        return AIR;
    }

    private boolean isLeaf(int x,int y,int z){
        for(int tx=x-2;tx<=x+2;tx++) for(int tz=z-2;tz<=z+2;tz++){
            if(!isTree(tx,tz))continue;
            int th=terrainHeight(tx,tz);
            int dx=Math.abs(x-tx),dz=Math.abs(z-tz);
            if(y>=th+3 && y<=th+6 && dx+dz<=3)return true;
        }
        return false;
    }

    private boolean isTree(int x,int z){
        if(Math.abs(x)<4 && z>=-2 && z<=5)return false;
        return Math.floorMod(x*17+z*31,37)==0;
    }

    private int terrainHeight(int x,int z){
        // Flat starting clearing so the first-person camera begins above the ground.
        int dx=x, dz=z-4;
        if(dx*dx+dz*dz<36)return 0;
        double wave=Math.sin(x*0.19+z*0.11)*0.58+Math.cos(z*0.16-x*0.09)*0.42;
        double hills=Math.max(0.0,(wave+0.42)*4.0);
        return Math.min(7,(int)Math.floor(hills));
    }

    private float[] blockColor(byte type,int face,int x,int y,int z){
        float shade=(face==4)?1.0f:(face==5?0.52f:0.78f);
        int noise=Math.floorMod(x*31+y*17+z*13,7);
        float variation=0.94f+noise*0.012f;
        float r,g,b;
        switch(type){
            case GRASS: r=0.36f;g=0.68f;b=0.25f;break;
            case DIRT: r=0.48f;g=0.31f;b=0.18f;break;
            case STONE: r=0.48f;g=0.50f;b=0.52f;break;
            case WOOD: r=0.43f;g=0.28f;b=0.14f;break;
            case LEAVES: r=0.20f;g=0.52f;b=0.19f;break;
            case WATER: r=0.15f;g=0.42f;b=0.72f;break;
            default:r=1;g=1;b=1;
        }
        return new float[]{r*shade*variation,g*shade*variation,b*shade*variation};
    }

    private void drawChunk(Chunk c,float[] projection,float[] view){
        if(c.vertexCount==0)return;
        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(posLoc);GLES20.glEnableVertexAttribArray(colorLoc);GLES20.glEnableVertexAttribArray(normalLoc);
        Matrix.multiplyMM(mvp,0,projection,0,view,0);
        GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0);
        GLES20.glUniformMatrix4fv(modelLoc,1,false,identity,0);
        GLES20.glUniform3f(lightLoc,-0.45f,0.85f,0.35f);
        c.mesh.position(0);
        GLES20.glVertexAttribPointer(posLoc,3,GLES20.GL_FLOAT,false,36,c.mesh);
        c.mesh.position(3);
        GLES20.glVertexAttribPointer(colorLoc,3,GLES20.GL_FLOAT,false,36,c.mesh);
        c.mesh.position(6);
        GLES20.glVertexAttribPointer(normalLoc,3,GLES20.GL_FLOAT,false,36,c.mesh);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,c.vertexCount);
    }

    private static int floorDiv(int a,int b){return (int)Math.floor((double)a/b);}
    private static long key(int x,int z){return (((long)x)<<32)^(z&0xffffffffL);}
    private static int compile(int type,String source){
        int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);
        int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);
        if(ok[0]==0)throw new RuntimeException("Voxel shader compile failed: "+GLES20.glGetShaderInfoLog(s));
        return s;
    }

    private static final class FloatBuilder{
        private float[] data;private int size;
        FloatBuilder(int initial){data=new float[initial];}
        void add(float a,float b,float c,float d,float e,float f,float g,float h,float i){
            ensure(9);data[size++]=a;data[size++]=b;data[size++]=c;data[size++]=d;data[size++]=e;data[size++]=f;data[size++]=g;data[size++]=h;data[size++]=i;
        }
        void ensure(int n){if(size+n>data.length){float[] next=new float[Math.max(data.length*2,size+n)];System.arraycopy(data,0,next,0,size);data=next;}}
        float[] toArray(){float[] out=new float[size];System.arraycopy(data,0,out,0,size);return out;}
    }
}
