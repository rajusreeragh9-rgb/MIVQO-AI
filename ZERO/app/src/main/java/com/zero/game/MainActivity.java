package com.zero.game;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;

public class MainActivity extends Activity {
    private int room = 1;
    private boolean drawerOpen = false;
    private boolean hasKey = false;
    private boolean chestOpen = false;
    private boolean hasKeycard = false;
    private boolean escaped = false;
    private boolean paintingSeen = false;
    private boolean booksSeen = false;
    private boolean symbolsSeen = false;

    private LinearLayout root;
    private LinearLayout content;
    private TextView status;
    private final ArrayList<String> inventory = new ArrayList<>();

    private final int BG = Color.rgb(12, 17, 27);
    private final int PANEL = Color.rgb(25, 35, 50);
    private final int PANEL2 = Color.rgb(34, 47, 65);
    private final int GREEN = Color.rgb(28, 145, 104);
    private final int WHITE = Color.rgb(242, 246, 250);
    private final int MUTED = Color.rgb(166, 181, 200);

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        render();
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setPadding(0, dp(3), 0, dp(3));
        return t;
    }

    private void addSpace(LinearLayout box, int height) {
        View v = new View(this);
        box.addView(v, new LinearLayout.LayoutParams(1, dp(height)));
    }

    private LinearLayout panel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(14), dp(12), dp(14), dp(12));
        p.setBackgroundColor(PANEL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        content.addView(p, lp);
        return p;
    }

    private void addButton(LinearLayout box, String label, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setTextColor(WHITE);
        b.setMinHeight(dp(46));
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(primary ? GREEN : PANEL2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5);
        box.addView(b, lp);
        b.setOnClickListener(v -> action.run());
    }

    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(14), dp(16), dp(20));
        root.setBackgroundColor(BG);
        scroll.addView(root);
        content = root;

        TextView brand = text("DIGITAL ESCAPE ROOM", 21, WHITE, true);
        root.addView(brand);
        TextView tagline = text("THINK CLEAR. FIND CLUES. ESCAPE.", 11, MUTED, true);
        root.addView(tagline);
        addSpace(root, 12);

        LinearLayout hero = panel();
        hero.setBackgroundColor(Color.rgb(35, 48, 68));
        hero.addView(text(escaped ? "MISSION COMPLETE" : "THE LOCKED FACILITY", 17, WHITE, true));
        hero.addView(text(escaped
                ? "You solved every room and made it out. Well played."
                : "You wake up in an unfamiliar facility. Three locked rooms stand between you and freedom.",
                13, MUTED, false));
        addSpace(hero, 4);
        hero.addView(text("ROOM " + room + " / 3", 12, Color.rgb(113, 220, 177), true));

        if (escaped) {
            LinearLayout win = panel();
            win.addView(text("YOU ESCAPED!", 25, Color.rgb(113, 220, 177), true));
            win.addView(text("The final lock clicks open. Fresh air rushes in as the exit door swings wide.", 14, WHITE, false));
            addButton(win, "Play again", true, this::restart);
            setContentView(scroll);
            return;
        }

        addRoomPanel();
        addInventoryPanel();
        LinearLayout help = panel();
        help.addView(text("NEED A NUDGE?", 14, WHITE, true));
        help.addView(text("Hints reveal a direction without giving away every answer.", 12, MUTED, false));
        addButton(help, "Show hint", false, this::showHint);
        addButton(help, "Restart story", false, this::confirmRestart);
        setContentView(scroll);
    }

    private void addRoomPanel() {
        LinearLayout roomPanel = panel();
        if (room == 1) {
            roomPanel.addView(text("01  •  THE STUDY", 17, WHITE, true));
            roomPanel.addView(text("A dusty desk sits beneath a crooked painting. A locked drawer is built into the desk. The exit door has a keyhole.", 13, MUTED, false));
            addButton(roomPanel, "Inspect the painting", false, () -> {
                paintingSeen = true;
                info("Behind the painting", "A faded note reads: “The first three digits are hidden in plain sight: 3 - 1 - 4.”");
            });
            addButton(roomPanel, "Inspect the desk drawer", false, () -> {
                if (drawerOpen) info("Desk drawer", "The drawer is open. You already collected the small brass key.");
                else askCode("Desk keypad", "Enter the 3-digit code.", "314", () -> {
                    drawerOpen = true;
                    hasKey = true;
                    if (!inventory.contains("Brass key")) inventory.add("Brass key");
                    render();
                    info("Unlocked", "The drawer slides open. You found a brass key.");
                });
            });
            addButton(roomPanel, "Inspect the exit door", true, () -> {
                if (hasKey) {
                    room = 2;
                    render();
                    info("Room 1 cleared", "The brass key turns. The door opens into a dim archive.");
                } else info("Locked door", "The door needs a small brass key. Search the study.");
            });
        } else if (room == 2) {
            roomPanel.addView(text("02  •  THE ARCHIVE", 17, WHITE, true));
            roomPanel.addView(text("Tall shelves cover the walls. A metal chest blocks the next door. A keycard reader blinks beside it.", 13, MUTED, false));
            addButton(roomPanel, "Inspect the bookshelves", false, () -> {
                booksSeen = true;
                info("Loose book", "A book falls open. Three marked pages show the numbers 5, 2 and 7.");
            });
            addButton(roomPanel, "Inspect the metal chest", false, () -> {
                if (chestOpen) info("Metal chest", "The chest is open and empty.");
                else askCode("Metal chest", "Enter the 3-digit combination.", "527", () -> {
                    chestOpen = true;
                    hasKeycard = true;
                    if (!inventory.contains("Access card")) inventory.add("Access card");
                    render();
                    info("Chest opened", "Inside the chest is an access card.");
                });
            });
            addButton(roomPanel, "Use the access card on the door", true, () -> {
                if (hasKeycard) {
                    room = 3;
                    render();
                    info("Room 2 cleared", "The reader flashes green. You enter the final control room.");
                } else info("Access denied", "The door needs an access card. Find the locked chest.");
            });
        } else {
            roomPanel.addView(text("03  •  THE CONTROL ROOM", 17, WHITE, true));
            roomPanel.addView(text("A control panel glows beside the emergency exit. Strange symbols are carved around the screen.", 13, MUTED, false));
            addButton(roomPanel, "Inspect the wall symbols", false, () -> {
                symbolsSeen = true;
                info("Wall symbols", "The symbols form a pattern: 2, 0, 4, 8. The control panel must use that sequence.");
            });
            addButton(roomPanel, "Use the control panel", true, () -> {
                askCode("Emergency control panel", "Enter the 4-digit override code.", "2048", () -> {
                    escaped = true;
                    inventory.add("Freedom");
                    render();
                });
            });
            addButton(roomPanel, "Inspect the emergency exit", false, () -> info("Emergency exit", "The heavy door is controlled by the panel. The override code is the only way out."));
        }
    }

    private void addInventoryPanel() {
        LinearLayout p = panel();
        p.addView(text("INVENTORY", 14, WHITE, true));
        String items = inventory.isEmpty() ? "Empty — search the room for useful items." : join(inventory);
        p.addView(text(items, 13, MUTED, false));
    }

    private String join(ArrayList<String> values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append("   •   ");
            out.append(value);
        }
        return out.toString();
    }

    private void info(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Got it", (d, w) -> {})
                .show();
    }

    private void askCode(String title, String message, String answer, Runnable success) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextSize(20);
        input.setGravity(Gravity.CENTER);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setView(input)
                .setNegativeButton("Cancel", (d, w) -> {})
                .setPositiveButton("Unlock", (d, w) -> {
                    String entered = input.getText().toString().trim();
                    if (answer.equals(entered)) success.run();
                    else {
                        Toast.makeText(this, "Incorrect code. Look for another clue.", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showHint() {
        String hint;
        if (room == 1) {
            hint = !paintingSeen ? "Start by examining the painting. It may be hiding something." :
                    !drawerOpen ? "The note gives you the drawer code. Try entering those digits." :
                    "You have the key. Use it on the exit door.";
        } else if (room == 2) {
            hint = !booksSeen ? "Check the bookshelves. One book looks out of place." :
                    !chestOpen ? "The marked pages give the chest combination." :
                    "The access card opens the next door.";
        } else {
            hint = !symbolsSeen ? "Look closely at the symbols carved into the wall." :
                    "Enter the four digits from the symbols into the control panel.";
        }
        info("Hint", hint);
    }

    private void confirmRestart() {
        new AlertDialog.Builder(this)
                .setTitle("Restart the story?")
                .setMessage("Your current progress and inventory will be cleared.")
                .setNegativeButton("Cancel", (d, w) -> {})
                .setPositiveButton("Restart", (d, w) -> restart())
                .show();
    }

    private void restart() {
        room = 1;
        drawerOpen = false;
        hasKey = false;
        chestOpen = false;
        hasKeycard = false;
        escaped = false;
        paintingSeen = false;
        booksSeen = false;
        symbolsSeen = false;
        inventory.clear();
        render();
    }
}
