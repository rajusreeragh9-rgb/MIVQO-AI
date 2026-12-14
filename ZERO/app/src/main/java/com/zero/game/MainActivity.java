package com.zero.game;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.io.OutputStream;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private static final int SAVE_FRAME = 72;
    private static final int FRAME_W = 720;
    private static final int FRAME_H = 960;

    private final ArrayList<Bitmap> frames = new ArrayList<>();
    private final Handler handler = new Handler();
    private int currentFrame = 0;
    private int fps = 8;
    private int brushSize = 12;
    private int brushColor = Color.BLACK;
    private boolean playing = false;

    private AnimationView animationView;
    private TextView frameLabel;
    private TextView statusLabel;
    private TextView fpsLabel;

    private final Runnable playback = new Runnable() {
        @Override public void run() {
            if (!playing || frames.isEmpty()) return;
            currentFrame = (currentFrame + 1) % frames.size();
            showFrame();
            handler.postDelayed(this, 1000L / Math.max(1, fps));
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(13, 18, 27));
        getWindow().setNavigationBarColor(Color.rgb(13, 18, 27));
        frames.add(newFrame());
        buildUi();
        showFrame();
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private Bitmap newFrame() {
        Bitmap bitmap = Bitmap.createBitmap(FRAME_W, FRAME_H, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(Color.WHITE);
        return bitmap;
    }

    private Bitmap copyFrame(Bitmap source) {
        return source.copy(Bitmap.Config.ARGB_8888, true);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(10), dp(12), dp(8));
        root.setBackgroundColor(Color.rgb(13, 18, 27));

        TextView title = new TextView(this);
        title.setText("POCKET ANIMATION STUDIO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(null, 1);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Draw frame by frame. Bring your sketches to life.");
        subtitle.setTextColor(Color.rgb(159, 174, 194));
        subtitle.setTextSize(12);
        subtitle.setPadding(0, dp(3), 0, dp(8));
        root.addView(subtitle);

        FrameLayout preview = new FrameLayout(this);
        preview.setBackgroundColor(Color.rgb(37, 46, 60));
        animationView = new AnimationView();
        preview.addView(animationView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        previewParams.bottomMargin = dp(8);
        root.addView(preview, previewParams);

        frameLabel = makeLabel("Frame 1 / 1", 13, Color.WHITE);
        frameLabel.setGravity(Gravity.CENTER);
        root.addView(frameLabel);

        LinearLayout frameRow = new LinearLayout(this);
        frameRow.setOrientation(LinearLayout.HORIZONTAL);
        addButton(frameRow, "Previous", v -> changeFrame(-1), false);
        addButton(frameRow, "Next", v -> changeFrame(1), false);
        addButton(frameRow, "+ Add", v -> addFrame(), true);
        addButton(frameRow, "Delete", v -> deleteFrame(), false);
        root.addView(frameRow);

        LinearLayout playRow = new LinearLayout(this);
        playRow.setOrientation(LinearLayout.HORIZONTAL);
        addButton(playRow, "Play", v -> startPlayback(), true);
        addButton(playRow, "Pause", v -> stopPlayback(), false);
        addButton(playRow, "Clear frame", v -> clearFrame(), false);
        addButton(playRow, "Save PNG", v -> saveFrame(), true);
        root.addView(playRow);

        LinearLayout fpsRow = new LinearLayout(this);
        fpsRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView fpsTitle = makeLabel("FPS", 12, Color.LTGRAY);
        fpsRow.addView(fpsTitle, new LinearLayout.LayoutParams(dp(38), -2));
        SeekBar fpsSeek = new SeekBar(this);
        fpsSeek.setMax(23);
        fpsSeek.setProgress(fps - 1);
        fpsRow.addView(fpsSeek, new LinearLayout.LayoutParams(0, dp(36), 1f));
        fpsLabel = makeLabel("8", 12, Color.WHITE);
        fpsLabel.setGravity(Gravity.CENTER);
        fpsRow.addView(fpsLabel, new LinearLayout.LayoutParams(dp(34), -2));
        fpsSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                fps = progress + 1;
                fpsLabel.setText(String.valueOf(fps));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                if (playing) {
                    handler.removeCallbacks(playback);
                    handler.post(playback);
                }
            }
        });
        root.addView(fpsRow);

        LinearLayout brushRow = new LinearLayout(this);
        brushRow.setGravity(Gravity.CENTER_VERTICAL);
        brushRow.addView(makeLabel("Brush", 12, Color.LTGRAY), new LinearLayout.LayoutParams(dp(48), -2));
        SeekBar brushSeek = new SeekBar(this);
        brushSeek.setMax(56);
        brushSeek.setProgress(brushSize - 4);
        brushRow.addView(brushSeek, new LinearLayout.LayoutParams(0, dp(36), 1f));
        TextView sizeLabel = makeLabel(String.valueOf(brushSize), 12, Color.WHITE);
        sizeLabel.setGravity(Gravity.CENTER);
        brushRow.addView(sizeLabel, new LinearLayout.LayoutParams(dp(34), -2));
        brushSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                brushSize = progress + 4;
                sizeLabel.setText(String.valueOf(brushSize));
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        root.addView(brushRow);

        HorizontalScrollView paletteScroll = new HorizontalScrollView(this);
        paletteScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout palette = new LinearLayout(this);
        palette.setGravity(Gravity.CENTER_VERTICAL);
        int[] colors = new int[] {
            Color.BLACK, Color.RED, Color.rgb(255, 130, 0), Color.YELLOW,
            Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA,
            Color.rgb(120, 70, 35), Color.WHITE
        };
        for (int color : colors) {
            View swatch = new View(this);
            swatch.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
            swatch.setBackgroundResource(android.R.drawable.btn_default);
            swatch.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(32), dp(30));
            p.setMargins(dp(3), dp(3), dp(3), dp(3));
            palette.addView(swatch, p);
            swatch.setOnClickListener(v -> {
                brushColor = color;
                statusLabel.setText(color == Color.WHITE ? "Eraser selected." : "Brush colour selected.");
            });
        }
        Button eraser = new Button(this);
        eraser.setText("Eraser");
        eraser.setTextSize(10);
        eraser.setAllCaps(false);
        eraser.setOnClickListener(v -> {
            brushColor = Color.WHITE;
            statusLabel.setText("Eraser selected.");
        });
        palette.addView(eraser, new LinearLayout.LayoutParams(dp(82), dp(38)));
        paletteScroll.addView(palette);
        root.addView(paletteScroll);

        statusLabel = makeLabel("Draw on the white canvas to create your first frame.", 11, Color.rgb(159, 174, 194));
        statusLabel.setPadding(0, dp(4), 0, dp(2));
        root.addView(statusLabel);

        setContentView(root);
    }

    private TextView makeLabel(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private interface Click { void onClick(View view); }

    private void addButton(LinearLayout row, String text, Click click, boolean primary) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(10);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
            primary ? Color.rgb(30, 132, 96) : Color.rgb(48, 61, 78)));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1f);
        params.setMargins(dp(2), dp(2), dp(2), dp(2));
        row.addView(button, params);
        button.setOnClickListener(click::onClick);
    }

    private void showFrame() {
        if (frames.isEmpty()) return;
        currentFrame = Math.max(0, Math.min(currentFrame, frames.size() - 1));
        animationView.setBitmap(frames.get(currentFrame));
        frameLabel.setText("Frame " + (currentFrame + 1) + " / " + frames.size());
    }

    private void changeFrame(int amount) {
        stopPlayback();
        currentFrame = (currentFrame + amount + frames.size()) % frames.size();
        showFrame();
        statusLabel.setText("Frame " + (currentFrame + 1) + " selected.");
    }

    private void addFrame() {
        stopPlayback();
        frames.add(currentFrame + 1, copyFrame(frames.get(currentFrame)));
        currentFrame++;
        showFrame();
        statusLabel.setText("New frame added as a copy. Change the drawing to animate it.");
    }

    private void deleteFrame() {
        if (frames.size() <= 1) {
            clearFrame();
            statusLabel.setText("At least one frame is required.");
            return;
        }
        stopPlayback();
        frames.remove(currentFrame);
        currentFrame = Math.min(currentFrame, frames.size() - 1);
        showFrame();
        statusLabel.setText("Frame deleted.");
    }

    private void clearFrame() {
        stopPlayback();
        Bitmap blank = newFrame();
        frames.set(currentFrame, blank);
        showFrame();
        statusLabel.setText("Current frame cleared.");
    }

    private void startPlayback() {
        if (playing || frames.size() < 2) {
            if (frames.size() < 2) statusLabel.setText("Add at least two frames to play an animation.");
            return;
        }
        playing = true;
        statusLabel.setText("Playing animation at " + fps + " FPS.");
        handler.removeCallbacks(playback);
        handler.post(playback);
    }

    private void stopPlayback() {
        playing = false;
        handler.removeCallbacks(playback);
    }

    private void saveFrame() {
        stopPlayback();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/png");
        intent.putExtra(Intent.EXTRA_TITLE, "pocket-animation-frame-" + (currentFrame + 1) + ".png");
        startActivityForResult(intent, SAVE_FRAME);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SAVE_FRAME && resultCode == RESULT_OK && data != null && data.getData() != null) {
            try {
                OutputStream output = getContentResolver().openOutputStream(data.getData());
                if (output == null) throw new Exception("Output stream unavailable");
                frames.get(currentFrame).compress(Bitmap.CompressFormat.PNG, 100, output);
                output.close();
                statusLabel.setText("PNG frame saved successfully.");
                Toast.makeText(this, "Frame saved.", Toast.LENGTH_SHORT).show();
            } catch (Exception error) {
                Toast.makeText(this, "Could not save frame.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override protected void onPause() {
        super.onPause();
        stopPlayback();
    }

    private class AnimationView extends View {
        private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Bitmap bitmap;
        private float scale = 1f;
        private float offsetX = 0f;
        private float offsetY = 0f;
        private float lastX;
        private float lastY;
        private boolean drawing = false;

        AnimationView() {
            super(MainActivity.this);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        void setBitmap(Bitmap value) {
            bitmap = value;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.rgb(37, 46, 60));
            if (bitmap == null) return;
            float sx = (float)getWidth() / bitmap.getWidth();
            float sy = (float)getHeight() / bitmap.getHeight();
            scale = Math.min(sx, sy);
            float width = bitmap.getWidth() * scale;
            float height = bitmap.getHeight() * scale;
            offsetX = (getWidth() - width) / 2f;
            offsetY = (getHeight() - height) / 2f;
            RectF destination = new RectF(offsetX, offsetY, offsetX + width, offsetY + height);
            canvas.drawBitmap(bitmap, null, destination, bitmapPaint);
            Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
            border.setColor(0x668FFFFFF);
            border.setStyle(Paint.Style.STROKE);
            border.setStrokeWidth(dp(1));
            canvas.drawRect(destination, border);
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (bitmap == null || playing) return false;
            float x = (event.getX() - offsetX) / scale;
            float y = (event.getY() - offsetY) / scale;
            if (x < 0 || y < 0 || x >= bitmap.getWidth() || y >= bitmap.getHeight()) return false;
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = x;
                lastY = y;
                drawing = true;
                drawSegment(x, y, x, y);
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE && drawing) {
                drawSegment(lastX, lastY, x, y);
                lastX = x;
                lastY = y;
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_UP && drawing) {
                drawSegment(lastX, lastY, x, y);
                drawing = false;
                statusLabel.setText("Drawing updated on frame " + (currentFrame + 1) + ".");
                return true;
            }
            return true;
        }

        private void drawSegment(float x1, float y1, float x2, float y2) {
            Canvas target = new Canvas(bitmap);
            strokePaint.setColor(brushColor);
            strokePaint.setStrokeWidth(brushSize);
            target.drawLine(x1, y1, x2, y2, strokePaint);
            invalidate();
        }
    }
}
