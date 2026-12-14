package com.zero.game;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Typeface;

import java.util.ArrayList;

public class MainActivity extends Activity {
    private final ArrayList<Room> rooms = new ArrayList<>();
    private PlanView planView;
    private TextView status;
    private boolean show3D = true;

    private static class Room {
        String name;
        int color;
        Room(String name, int color) {
            this.name = name;
            this.color = color;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.rgb(20, 39, 33));
        getWindow().setNavigationBarColor(Color.rgb(20, 39, 33));

        rooms.add(new Room("LIVING ROOM", 0xFFE9D5B0));
        rooms.add(new Room("BEDROOM", 0xFFD8C6EA));
        rooms.add(new Room("KITCHEN", 0xFFBFDCCB));

        buildScreen();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF3F5F2);
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), dp(18), dp(20), dp(16));
        header.setBackgroundColor(0xFF142721);

        TextView title = new TextView(this);
        title.setText("ZERO ARCHITECT");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("HOUSE DESIGN • SAMPLE VERSION");
        subtitle.setTextColor(0xFFB7C9C0);
        subtitle.setTextSize(11);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-2, -2);
        subParams.topMargin = dp(4);
        header.addView(subtitle, subParams);
        root.addView(header);

        LinearLayout controls = new LinearLayout(this);
        controls.setPadding(dp(10), dp(9), dp(10), dp(9));
        controls.setBackgroundColor(Color.WHITE);

        Button modeButton = makeButton("2D / 3D");
        modeButton.setOnClickListener(v -> {
            show3D = !show3D;
            refreshView();
        });
        controls.addView(modeButton);

        Button addButton = makeButton("+ Add Room");
        addButton.setOnClickListener(v -> {
            String[] names = {"DINING ROOM", "BATHROOM", "STUDY ROOM", "GARAGE"};
            int[] colors = {0xFFF0D5A8, 0xFFB9DDE5, 0xFFD1DCEB, 0xFFD7D7D7};
            int index = rooms.size() - 3;
            if (index >= names.length) {
                status.setText("Sample limit reached. More tools will be added later.");
            } else {
                rooms.add(new Room(names[index], colors[index]));
                refreshView();
            }
        });
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-2, dp(44));
        addParams.leftMargin = dp(8);
        controls.addView(addButton, addParams);
        root.addView(controls);

        status = new TextView(this);
        status.setTextColor(0xFF34443D);
        status.setTextSize(12);
        status.setPadding(dp(14), dp(10), dp(14), dp(10));
        status.setBackgroundColor(0xFFE7EEE9);
        root.addView(status);

        planView = new PlanView();
        root.addView(planView, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView footer = new TextView(this);
        footer.setText("SAMPLE BUILD  •  Basic room layout and 3D preview");
        footer.setTextColor(0xFF68766F);
        footer.setTextSize(10);
        footer.setGravity(android.view.Gravity.CENTER);
        footer.setPadding(dp(8), dp(12), dp(8), dp(12));
        root.addView(footer);

        refreshView();
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF245B49));
        return button;
    }

    private void refreshView() {
        if (status != null) {
            status.setText((show3D ? "3D preview" : "2D floor plan")
                    + "   •   " + rooms.size() + " sample rooms");
        }
        if (planView != null) planView.invalidate();
    }

    private class PlanView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        PlanView() {
            super(MainActivity.this);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(0xFFF3F5F2);
            if (show3D) drawIsometric(canvas);
            else drawFloorPlan(canvas);
        }

        private void drawFloorPlan(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            float scale = Math.min((width - dp(36)) / 340f, (height - dp(50)) / 420f);
            scale = Math.max(0.1f, scale);
            canvas.save();
            canvas.translate((width - 340 * scale) / 2f, (height - 420 * scale) / 2f);
            canvas.scale(scale, scale);

            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(0, 0, 340, 420, 12, 12, paint);

            paint.setColor(0xFFE2E9E4);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1);
            for (int x = 0; x <= 340; x += 20) canvas.drawLine(x, 0, x, 420, paint);
            for (int y = 0; y <= 420; y += 20) canvas.drawLine(0, y, 340, y, paint);

            float[][] positions = {
                    {20, 20, 190, 180},
                    {200, 20, 320, 180},
                    {20, 190, 160, 300},
                    {170, 190, 320, 300},
                    {20, 310, 160, 400},
                    {170, 310, 320, 400},
                    {20, 20, 160, 130}
            };

            for (int i = 0; i < rooms.size(); i++) {
                float[] r = positions[i];
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(rooms.get(i).color);
                canvas.drawRect(r[0], r[1], r[2], r[3], paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(4);
                paint.setColor(0xFF34483D);
                canvas.drawRect(r[0], r[1], r[2], r[3], paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF26372F);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(12);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText(rooms.get(i).name, (r[0] + r[2]) / 2f, (r[1] + r[3]) / 2f, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.LEFT);
            paint.setTextSize(10);
            paint.setColor(0xFF52645A);
            canvas.drawText("SAMPLE 2D FLOOR PLAN", 12, 414, paint);
            canvas.restore();
        }

        private void drawIsometric(Canvas canvas) {
            float width = getWidth();
            float height = getHeight();
            float scale = Math.min((width - dp(50)) / 380f, (height - dp(70)) / 390f);
            scale = Math.max(0.1f, scale);
            canvas.save();
            canvas.translate(width / 2f, height / 2f - dp(15));
            canvas.scale(scale, scale);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFE0E7E1);
            Path ground = new Path();
            ground.moveTo(0, -145);
            ground.lineTo(180, -55);
            ground.lineTo(0, 35);
            ground.lineTo(-180, -55);
            ground.close();
            canvas.drawPath(ground, paint);

            float[][] centers = {
                    {-85, -45}, {55, -115}, {-75, 70}, {75, 0}, {-10, 125}, {120, 75}, {0, -185}
            };

            for (int i = 0; i < rooms.size(); i++) {
                float x = centers[i][0];
                float y = centers[i][1];
                float w = 115;
                float d = 75;
                float wall = 62;

                Path top = new Path();
                top.moveTo(x, y - d / 2);
                top.lineTo(x + w / 2, y);
                top.lineTo(x, y + d / 2);
                top.lineTo(x - w / 2, y);
                top.close();

                Path left = new Path();
                left.moveTo(x - w / 2, y);
                left.lineTo(x, y + d / 2);
                left.lineTo(x, y + d / 2 + wall);
                left.lineTo(x - w / 2, y + wall);
                left.close();

                Path right = new Path();
                right.moveTo(x, y + d / 2);
                right.lineTo(x + w / 2, y);
                right.lineTo(x + w / 2, y + wall);
                right.lineTo(x, y + d / 2 + wall);
                right.close();

                paint.setColor(darken(rooms.get(i).color, 0.68f));
                canvas.drawPath(left, paint);
                paint.setColor(darken(rooms.get(i).color, 0.52f));
                canvas.drawPath(right, paint);
                paint.setColor(rooms.get(i).color);
                canvas.drawPath(top, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2.5f);
                paint.setColor(0xFF35463E);
                canvas.drawPath(top, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFF26372F);
                paint.setTextAlign(Paint.Align.CENTER);
                paint.setTextSize(10);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                canvas.drawText(rooms.get(i).name, x, y + 4, paint);
            }

            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(12);
            paint.setColor(0xFF52645A);
            canvas.drawText("ISOMETRIC HOUSE PREVIEW", 0, 225, paint);
            canvas.restore();
        }

        private int darken(int color, float factor) {
            return Color.rgb(
                    Math.max(0, Math.min(255, (int) (Color.red(color) * factor))),
                    Math.max(0, Math.min(255, (int) (Color.green(color) * factor))),
                    Math.max(0, Math.min(255, (int) (Color.blue(color) * factor)))
            );
        }
    }
}
