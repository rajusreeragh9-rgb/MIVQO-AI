package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private static final int PICK_IMAGE = 41;
    private static final int SAVE_IMAGE = 42;
    private Bitmap original;
    private Bitmap working;
    private EditorView editor;
    private TextView status;
    private int brushSize = 34;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(15, 19, 25));
        getWindow().setNavigationBarColor(Color.rgb(15, 19, 25));
        buildUi();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15,19,25));
        root.setPadding(dp(16),dp(12),dp(16),dp(12));

        TextView title = new TextView(this);
        title.setText("PRODUCT IMAGE EDITOR");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(null,1);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Crop  •  Remove watermark  •  Enhance  •  Save HD");
        subtitle.setTextColor(Color.rgb(165,177,192));
        subtitle.setTextSize(12);
        subtitle.setPadding(0,dp(4),0,dp(12));
        root.addView(subtitle);

        FrameLayout preview = new FrameLayout(this);
        preview.setBackgroundColor(Color.rgb(28,34,43));
        editor = new EditorView();
        preview.addView(editor,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1,0,1f);
        previewParams.bottomMargin=dp(12);
        root.addView(preview,previewParams);

        status = new TextView(this);
        status.setText("Choose a product screenshot to begin.");
        status.setTextColor(Color.rgb(196,205,216));
        status.setTextSize(12);
        status.setPadding(0,0,0,dp(8));
        root.addView(status);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        addButton(row1,"Open image",v->pickImage(),true);
        addButton(row1,"Auto crop",v->autoCrop(),false);
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        addButton(row2,"Brush watermark",v->toggleBrush(),false);
        addButton(row2,"Remove marked",v->removeMarked(),false);
        root.addView(row2);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        addButton(row3,"Enhance quality",v->enhance(),false);
        addButton(row3,"Save HD",v->saveImage(),true);
        root.addView(row3);

        TextView tip = new TextView(this);
        tip.setText("Watermark tool: paint over the watermark, then tap Remove marked. Use only on images you own or are authorized to edit.");
        tip.setTextColor(Color.rgb(145,158,174));
        tip.setTextSize(11);
        tip.setPadding(0,dp(10),0,0);
        root.addView(tip);
        setContentView(root);
    }

    private interface Click { void run(View v); }
    private void addButton(LinearLayout row,String label,Click click,boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? Color.rgb(35,126,91) : Color.rgb(48,59,73)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(48),1f);
        p.setMargins(dp(3),dp(3),dp(3),dp(3));
        row.addView(b,p);
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                click.run(view);
            }
        });
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/*");
        startActivityForResult(i,PICK_IMAGE);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(resultCode!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        if(requestCode==PICK_IMAGE) {
            try {
                getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch(Exception ignored) {}
            try {
                Bitmap decoded=decodeScaled(uri,2048);
                if(decoded==null) throw new Exception("Could not read image");
                original=decoded.copy(Bitmap.Config.ARGB_8888,true);
                working=decoded.copy(Bitmap.Config.ARGB_8888,true);
                editor.clearMask();
                editor.invalidate();
                status.setText("Image loaded: "+working.getWidth()+" × "+working.getHeight());
            } catch(Exception e) { toast("Could not open this image."); }
        } else if(requestCode==SAVE_IMAGE) {
            try {
                OutputStream out=getContentResolver().openOutputStream(uri);
                if(out==null) throw new Exception("No output stream");
                working.compress(Bitmap.CompressFormat.PNG,100,out);
                out.close();
                toast("Image saved.");
            } catch(Exception e) { toast("Could not save image."); }
        }
    }

    private Bitmap decodeScaled(Uri uri,int maxSide) throws Exception {
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        InputStream a=getContentResolver().openInputStream(uri);
        BitmapFactory.decodeStream(a,null,bounds);
        if(a!=null)a.close();
        int sample=1;
        while(Math.max(bounds.outWidth/sample,bounds.outHeight/sample)>maxSide) sample*=2;
        BitmapFactory.Options opts=new BitmapFactory.Options();
        opts.inSampleSize=sample;
        opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        InputStream b=getContentResolver().openInputStream(uri);
        Bitmap result=BitmapFactory.decodeStream(b,null,opts);
        if(b!=null)b.close();
        return result;
    }

    private void autoCrop() {
        if(!ready())return;
        int w=working.getWidth(),h=working.getHeight();
        int c1=working.getPixel(0,0),c2=working.getPixel(w-1,0),c3=working.getPixel(0,h-1),c4=working.getPixel(w-1,h-1);
        int bg=Color.rgb((Color.red(c1)+Color.red(c2)+Color.red(c3)+Color.red(c4))/4,
                (Color.green(c1)+Color.green(c2)+Color.green(c3)+Color.green(c4))/4,
                (Color.blue(c1)+Color.blue(c2)+Color.blue(c3)+Color.blue(c4))/4);
        int left=w,top=h,right=-1,bottom=-1;
        int step=Math.max(1,Math.min(w,h)/500);
        for(int y=0;y<h;y+=step) for(int x=0;x<w;x+=step) {
            int p=working.getPixel(x,y);
            int d=Math.abs(Color.red(p)-Color.red(bg))+Math.abs(Color.green(p)-Color.green(bg))+Math.abs(Color.blue(p)-Color.blue(bg));
            if(d>72) { left=Math.min(left,x);top=Math.min(top,y);right=Math.max(right,x);bottom=Math.max(bottom,y); }
        }
        if(right<=left || bottom<=top) { toast("Could not detect product edges. Crop manually in another editor."); return; }
        int pad=(int)(Math.max(right-left,bottom-top)*0.045f);
        left=Math.max(0,left-pad);top=Math.max(0,top-pad);right=Math.min(w-1,right+pad);bottom=Math.min(h-1,bottom+pad);
        Bitmap cropped=Bitmap.createBitmap(working,left,top,right-left+1,bottom-top+1);
        working=cropped.copy(Bitmap.Config.ARGB_8888,true);
        editor.clearMask();editor.invalidate();
        status.setText("Auto crop complete: "+working.getWidth()+" × "+working.getHeight());
    }

    private boolean brushMode=false;
    private void toggleBrush() {
        if(!ready())return;
        brushMode=!brushMode;
        editor.setBrushMode(brushMode);
        status.setText(brushMode ? "Brush ON: paint over the watermark." : "Brush OFF.");
        if(brushMode) new AlertDialog.Builder(this).setTitle("Mark watermark")
                .setMessage("Paint directly over the watermark in the preview. Then turn off the brush and tap Remove marked. This is manual retouching, not automatic AI removal.")
                .setPositiveButton("OK",null).show();
    }

    private void removeMarked() {
        if(!ready())return;
        if(!editor.hasMask()) { toast("Paint over the watermark first."); return; }
        Bitmap src=working;
        int w=src.getWidth(),h=src.getHeight();
        int[] pixels=new int[w*h];src.getPixels(pixels,0,w,0,0,w,h);
        boolean[] mask=editor.getMask();
        int[] result=pixels.clone();
        // Local neighborhood inpainting: fill marked pixels from nearby unmarked image pixels.
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int idx=y*w+x;if(!mask[idx])continue;
            long rr=0,gg=0,bb=0,count=0;
            for(int radius=2;radius<=18 && count<4;radius+=4) {
                for(int oy=-radius;oy<=radius;oy+=Math.max(1,radius/2))
                    for(int ox=-radius;ox<=radius;ox+=Math.max(1,radius/2)) {
                        int nx=x+ox,ny=y+oy;
                        if(nx<0||ny<0||nx>=w||ny>=h)continue;
                        int ni=ny*w+nx;
                        if(mask[ni])continue;
                        int col=pixels[ni];rr+=Color.red(col);gg+=Color.green(col);bb+=Color.blue(col);count++;
                    }
            }
            if(count>0) result[idx]=Color.rgb((int)(rr/count),(int)(gg/count),(int)(bb/count));
        }
        Bitmap edited=Bitmap.createBitmap(result,w,h,Bitmap.Config.ARGB_8888);
        working=edited;
        editor.clearMask();editor.invalidate();
        status.setText("Marked area retouched. Inspect edges; complex marks may need manual touch-up.");
    }

    private void enhance() {
        if(!ready())return;
        int w=working.getWidth(),h=working.getHeight();
        int[] src=new int[w*h],dst=new int[w*h];working.getPixels(src,0,w,0,0,w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*w+x,p=src[i];
            int r=Color.red(p),g=Color.green(p),b=Color.blue(p);
            int left=src[y*w+Math.max(0,x-1)],right=src[y*w+Math.min(w-1,x+1)];
            int up=src[Math.max(0,y-1)*w+x],down=src[Math.min(h-1,y+1)*w+x];
            int ar=(Color.red(left)+Color.red(right)+Color.red(up)+Color.red(down))/4;
            int ag=(Color.green(left)+Color.green(right)+Color.green(up)+Color.green(down))/4;
            int ab=(Color.blue(left)+Color.blue(right)+Color.blue(up)+Color.blue(down))/4;
            r=clamp((int)(r*1.06f+(r-ar)*0.28f));g=clamp((int)(g*1.06f+(g-ag)*0.28f));b=clamp((int)(b*1.06f+(b-ab)*0.28f));
            dst[i]=Color.argb(Color.alpha(p),r,g,b);
        }
        working=Bitmap.createBitmap(dst,w,h,Bitmap.Config.ARGB_8888);
        editor.clearMask();editor.invalidate();
        status.setText("Light contrast and sharpening applied. This cannot restore detail absent from the source.");
    }
    private int clamp(int v){return Math.max(0,Math.min(255,v));}

    private void saveImage() {
        if(!ready())return;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("image/png");
        i.putExtra(Intent.EXTRA_TITLE,"product-image-edited.png");
        startActivityForResult(i,SAVE_IMAGE);
    }
    private boolean ready(){if(working==null){toast("Open an image first.");return false;}return true;}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}

    private class EditorView extends View {
        private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final Paint markPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint outlinePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean[] mask;
        private boolean brush;
        private float scale,offsetX,offsetY,lastX,lastY;
        private final Path stroke=new Path();
        EditorView(){
            super(MainActivity.this);
            markPaint.setColor(0x99FF3B55);markPaint.setStyle(Paint.Style.STROKE);markPaint.setStrokeCap(Paint.Cap.ROUND);markPaint.setStrokeJoin(Paint.Join.ROUND);markPaint.setStrokeWidth(dp(24));
            outlinePaint.setColor(0xCCFFFFFF);outlinePaint.setStyle(Paint.Style.STROKE);outlinePaint.setStrokeWidth(dp(1));
            setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        }
        void setBrushMode(boolean enabled){brush=enabled;invalidate();}
        boolean hasMask(){if(mask==null)return false;for(boolean b:mask)if(b)return true;return false;}
        boolean[] getMask(){return mask;}
        void clearMask(){mask=null;stroke.reset();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            c.drawColor(Color.rgb(28,34,43));
            if(working==null){Paint p=new Paint(3);p.setColor(Color.LTGRAY);p.setTextSize(dp(14));c.drawText("Upload a product screenshot",dp(24),getHeight()/2f,p);return;}
            float sx=(float)getWidth()/working.getWidth(),sy=(float)getHeight()/working.getHeight();
            scale=Math.min(sx,sy);
            float dw=working.getWidth()*scale,dh=working.getHeight()*scale;
            offsetX=(getWidth()-dw)/2f;offsetY=(getHeight()-dh)/2f;
            c.drawBitmap(working,null,new RectF(offsetX,offsetY,offsetX+dw,offsetY+dh),imagePaint);
            if(mask!=null){
                Paint mp=new Paint();mp.setColor(0x88FF243F);
                int step=Math.max(1,Math.min(working.getWidth(),working.getHeight())/500);
                for(int y=0;y<working.getHeight();y+=step)for(int x=0;x<working.getWidth();x+=step)if(mask[y*working.getWidth()+x])
                    c.drawRect(offsetX+x*scale,offsetY+y*scale,offsetX+(x+step)*scale,offsetY+(y+step)*scale,mp);
            }
            c.drawRect(offsetX,offsetY,offsetX+dw,offsetY+dh,outlinePaint);
            if(brush){Paint label=new Paint(3);label.setColor(Color.WHITE);label.setTextSize(dp(12));c.drawText("WATERMARK BRUSH ON",dp(10),dp(22),label);}
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!brush||working==null)return false;
            float x=(e.getX()-offsetX)/scale,y=(e.getY()-offsetY)/scale;
            int w=working.getWidth(),h=working.getHeight();
            if(e.getAction()==MotionEvent.ACTION_DOWN){if(mask==null || mask.length!=w*h) mask=new boolean[w*h];lastX=x;lastY=y;markLine(x,y,x,y);invalidate();return true;}
            if(e.getAction()==MotionEvent.ACTION_MOVE){markLine(lastX,lastY,x,y);lastX=x;lastY=y;invalidate();return true;}
            if(e.getAction()==MotionEvent.ACTION_UP){markLine(lastX,lastY,x,y);invalidate();return true;}
            return true;
        }
        private void markLine(float x1,float y1,float x2,float y2){
            int w=working.getWidth(),h=working.getHeight();
            float radius=Math.max(5f,dp(13)/Math.max(0.1f,scale));
            int steps=Math.max(1,(int)(Math.hypot(x2-x1,y2-y1)/Math.max(1,radius/2)));
            for(int s=0;s<=steps;s++){
                float x=x1+(x2-x1)*s/steps,y=y1+(y2-y1)*s/steps;
                int l=Math.max(0,(int)(x-radius)),r=Math.min(w-1,(int)(x+radius));
                int t=Math.max(0,(int)(y-radius)),b=Math.min(h-1,(int)(y+radius));
                for(int py=t;py<=b;py++)for(int px=l;px<=r;px++)if((px-x)*(px-x)+(py-y)*(py-y)<=radius*radius)mask[py*w+px]=true;
            }
        }
    }
}
