package com.zero.game;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

/** Minimal GLB 2.0 single-mesh textured hand renderer for OpenGL ES 2.0. */
final class GlbHandRenderer {
    private static final String VS =
        "attribute vec3 aPos; attribute vec3 aNormal; attribute vec2 aUv; " +
        "uniform mat4 uMvp; uniform mat4 uModel; varying vec2 vUv; varying vec3 vNormal; " +
        "void main(){ vUv=aUv; vNormal=mat3(uModel)*aNormal; gl_Position=uMvp*vec4(aPos,1.0); }";
    private static final String FS =
        "precision mediump float; uniform sampler2D uTex; uniform vec3 uLight; " +
        "varying vec2 vUv; varying vec3 vNormal; void main(){ vec4 tex=texture2D(uTex,vUv); " +
        "vec3 n=normalize(vNormal); float d=max(dot(n,normalize(uLight)),0.0); " +
        "float light=0.58+0.52*d; vec3 color=tex.rgb*light; " +
        "gl_FragColor=vec4(color,tex.a); }";

    private final Context context;
    private int program, posLoc, normalLoc, uvLoc, mvpLoc, modelLoc, texLoc, lightLoc, texture;
    private FloatBuffer positions, normals, uvs;
    private ShortBuffer indices;
    private int indexCount;
    private boolean loaded;

    GlbHandRenderer(Context context) { this.context=context.getApplicationContext(); }

    boolean load() {
        try {
            byte[] file=readAsset("human-hand-model.glb");
            ByteBuffer src=ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN);
            if(src.getInt()!=0x46546C67 || src.getInt()!=2) return false;
            int total=src.getInt();
            JSONObject gltf=null; byte[] bin=null;
            while(src.position()<total) {
                int len=src.getInt(), type=src.getInt();
                byte[] chunk=new byte[len]; src.get(chunk);
                if(type==0x4E4F534A) gltf=new JSONObject(new String(chunk,"UTF-8"));
                else if(type==0x004E4942) bin=chunk;
            }
            if(gltf==null || bin==null) return false;
            JSONObject primitive=gltf.getJSONArray("meshes").getJSONObject(0)
                .getJSONArray("primitives").getJSONObject(0);
            JSONObject attrs=primitive.getJSONObject("attributes");
            float[] p=readFloatAccessor(gltf,bin,attrs.getInt("POSITION"),3);
            float[] n=readFloatAccessor(gltf,bin,attrs.getInt("NORMAL"),3);
            float[] uv=readFloatAccessor(gltf,bin,attrs.getInt("TEXCOORD_0"),2);
            int[] ix=readIndexAccessor(gltf,bin,primitive.getInt("indices"));
            positions=floats(p); normals=floats(n); uvs=floats(uv);
            short[] shortIx=new short[ix.length];
            for(int i=0;i<ix.length;i++) shortIx[i]=(short)ix[i];
            indices=ByteBuffer.allocateDirect(shortIx.length*2).order(ByteOrder.nativeOrder()).asShortBuffer();
            indices.put(shortIx).position(0); indexCount=shortIx.length;
            texture=loadBaseColorTexture(gltf,bin);
            program=link(VS,FS);
            posLoc=GLES20.glGetAttribLocation(program,"aPos");
            normalLoc=GLES20.glGetAttribLocation(program,"aNormal");
            uvLoc=GLES20.glGetAttribLocation(program,"aUv");
            mvpLoc=GLES20.glGetUniformLocation(program,"uMvp");
            modelLoc=GLES20.glGetUniformLocation(program,"uModel");
            texLoc=GLES20.glGetUniformLocation(program,"uTex");
            lightLoc=GLES20.glGetUniformLocation(program,"uLight");
            loaded=texture!=0 && indexCount>0;
        } catch(Exception e) { loaded=false; android.util.Log.e("ZERO_GLB","Could not load hand GLB",e); }
        return loaded;
    }

    private byte[] readAsset(String name) throws Exception {
        InputStream in=context.getAssets().open(name); ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[8192]; int count;
        while((count=in.read(buffer))!=-1) out.write(buffer,0,count);
        in.close(); return out.toByteArray();
    }

    private float[] readFloatAccessor(JSONObject root,byte[] bin,int accessorIndex,int components) throws Exception {
        JSONObject accessor=root.getJSONArray("accessors").getJSONObject(accessorIndex);
        JSONObject view=root.getJSONArray("bufferViews").getJSONObject(accessor.getInt("bufferView"));
        int count=accessor.getInt("count");
        int offset=view.optInt("byteOffset",0)+accessor.optInt("byteOffset",0);
        int stride=view.optInt("byteStride",components*4);
        ByteBuffer b=ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN);
        float[] result=new float[count*components];
        for(int i=0;i<count;i++) for(int c=0;c<components;c++)
            result[i*components+c]=b.getFloat(offset+i*stride+c*4);
        return result;
    }

    private int[] readIndexAccessor(JSONObject root,byte[] bin,int accessorIndex) throws Exception {
        JSONObject a=root.getJSONArray("accessors").getJSONObject(accessorIndex);
        JSONObject v=root.getJSONArray("bufferViews").getJSONObject(a.getInt("bufferView"));
        int count=a.getInt("count"), offset=v.optInt("byteOffset",0)+a.optInt("byteOffset",0);
        int type=a.getInt("componentType"), bytes=type==5125?4:2;
        ByteBuffer b=ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN);
        int[] out=new int[count];
        for(int i=0;i<count;i++) out[i]=bytes==4?b.getInt(offset+i*bytes): (b.getShort(offset+i*bytes)&0xffff);
        return out;
    }

    private int loadBaseColorTexture(JSONObject root,byte[] bin) throws Exception {
        JSONObject material=root.getJSONArray("materials").getJSONObject(0);
        int texIndex=material.getJSONObject("pbrMetallicRoughness").getJSONObject("baseColorTexture").getInt("index");
        int imageIndex=root.getJSONArray("textures").getJSONObject(texIndex).getInt("source");
        JSONObject image=root.getJSONArray("images").getJSONObject(imageIndex);
        JSONObject view=root.getJSONArray("bufferViews").getJSONObject(image.getInt("bufferView"));
        int offset=view.optInt("byteOffset",0), length=view.getInt("byteLength");
        Bitmap bitmap=BitmapFactory.decodeByteArray(bin,offset,length);
        if(bitmap==null) return 0;
        int[] ids=new int[1]; GLES20.glGenTextures(1,ids,0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,ids[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_REPEAT);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_REPEAT);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,bitmap,0);
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D); bitmap.recycle();
        return ids[0];
    }

    void draw(float[] projection,float[] view,float px,float pz,float yaw,float bob) {
        if(!loaded) return;
        GLES20.glUseProgram(program);
        GLES20.glEnableVertexAttribArray(posLoc); GLES20.glEnableVertexAttribArray(normalLoc); GLES20.glEnableVertexAttribArray(uvLoc);
        positions.position(0); GLES20.glVertexAttribPointer(posLoc,3,GLES20.GL_FLOAT,false,0,positions);
        normals.position(0); GLES20.glVertexAttribPointer(normalLoc,3,GLES20.GL_FLOAT,false,0,normals);
        uvs.position(0); GLES20.glVertexAttribPointer(uvLoc,2,GLES20.GL_FLOAT,false,0,uvs);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
        GLES20.glUniform1i(texLoc,0); GLES20.glUniform3f(lightLoc,-0.35f,0.82f,0.45f);
        float a=(float)Math.toRadians(yaw);
        float rx=(float)Math.cos(a), rz=(float)Math.sin(a);
        float fx=(float)Math.sin(a), fz=-(float)Math.cos(a);
        float[] model=new float[16], mv=new float[16], mvp=new float[16];
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        for(int side=-1;side<=1;side+=2) {
            Matrix.setIdentityM(model,0);
            float x=px+rx*side*0.43f+fx*0.82f;
            float z=pz+rz*side*0.43f+fz*0.82f;
            Matrix.translateM(model,0,x,0.76f-bob,z);
            // Scale the full forearm/hand into a natural first-person screen size.
            Matrix.scaleM(model,0,side<0?-0.43f:0.43f,0.43f,0.43f);
            Matrix.multiplyMM(mv,0,view,0,model,0); Matrix.multiplyMM(mvp,0,projection,0,mv,0);
            GLES20.glUniformMatrix4fv(mvpLoc,1,false,mvp,0);
            GLES20.glUniformMatrix4fv(modelLoc,1,false,model,0);
            indices.position(0); GLES20.glDrawElements(GLES20.GL_TRIANGLES,indexCount,GLES20.GL_UNSIGNED_SHORT,indices);
        }
        GLES20.glEnable(GLES20.GL_CULL_FACE);
    }

    boolean isLoaded(){ return loaded; }
    private static FloatBuffer floats(float[] values) {
        FloatBuffer b=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(values).position(0); return b;
    }
    private static int link(String vertex,String fragment) {
        int vs=shader(GLES20.GL_VERTEX_SHADER,vertex), fs=shader(GLES20.GL_FRAGMENT_SHADER,fragment);
        int p=GLES20.glCreateProgram(); GLES20.glAttachShader(p,vs); GLES20.glAttachShader(p,fs); GLES20.glLinkProgram(p);
        int[] status=new int[1]; GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,status,0);
        if(status[0]==0) throw new RuntimeException("Hand shader link failed: "+GLES20.glGetProgramInfoLog(p));
        GLES20.glDeleteShader(vs); GLES20.glDeleteShader(fs); return p;
    }
    private static int shader(int type,String source) {
        int s=GLES20.glCreateShader(type); GLES20.glShaderSource(s,source); GLES20.glCompileShader(s);
        int[] status=new int[1]; GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,status,0);
        if(status[0]==0) throw new RuntimeException("Hand shader compile failed: "+GLES20.glGetShaderInfoLog(s));
        return s;
    }
}