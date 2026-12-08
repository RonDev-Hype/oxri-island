package com.dynamicisron.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

/** Intro + installer wizard, then the settings screen. Not a launcher any more: it is a normal app. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF05060C, CARD = 0xFF10121C, ACCENT = 0xFF8B5CFF, MUTED = 0xFF8A94A8;

    private AnimConfig cfg;
    private ScrollView sv;
    private LinearLayout box;
    private float d;
    private int step;
    private String query = "", catName = null;
    private String[] catKw = null;
    private int filterStart;
    private View cardsView, backView;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        cfg = new AnimConfig(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(44), dp(20), dp(40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        cfg = new AnimConfig(this);
        render();
    }

    private int dp(int v) { return (int) (v * d + 0.5f); }

    private void applyAll() { cfg.save(); HyperService.refresh(); }

    // ---------------------------------------------------------------- permissions

    private boolean accOn() { return HyperService.inst != null; }
    private boolean notifOn() {
        String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(getPackageName());
    }
    private boolean calOn() { return checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED; }

    // ---------------------------------------------------------------------- render

    private void render() {
        if (box == null) return;
        box.removeAllViews();
        if (!cfg.setupDone) wizard(); else settings();
    }

    private void wizard() {
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        if (step == 0) {
            ImageView logo = new ImageView(this);
            logo.setImageResource(R.mipmap.ic_launcher);
            box.addView(logo, lp(dp(180), dp(180), 30, 10));
            logo.setAlpha(0f); logo.setScaleX(0.6f); logo.setScaleY(0.6f);
            logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700).start();
            box.addView(text("Oxri Island", 30, Color.WHITE, true, Gravity.CENTER));
            box.addView(text("V6  OXRI", 12, 0xFFB44BFF, true, Gravity.CENTER), lp(-1, -2, 6, 0));
            box.addView(text("More than just an island.\nLiquid glass in 3 tiers, fully custom idle and pills, 6 playable games, charging, camera + mic indicators and live activities.", 15, MUTED, false, Gravity.CENTER), lp(-1, -2, 12, 0));
        } else if (step == 1) {
            box.addView(text("Install & permissions", 26, Color.WHITE, true, Gravity.CENTER));
            box.addView(text("Turn these on so the island can show over every app. Come back here after each one.", 14, MUTED, false, Gravity.CENTER), lp(-1, -2, 8, 14));
            permRow("Island overlay", "Accessibility service (required)", accOn(), "Open", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            permRow("Music, lyrics & live activities", "Notification access", notifOn(), "Open", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
            permRow("Calendar events", "Optional: shows your next event on the clock", calOn(), "Allow", v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1));
            deniedHelp();
        } else if (step == 2) {
            box.addView(text("Pick your pages", 26, Color.WHITE, true, Gravity.CENTER));
            pageSwitches();
            toggleI(Icons.GLASS, "Liquid Glass look", "Translucent glass island with highlights", cfg.glass, v -> { cfg.glass = v; });
            chipsCard("Glass quality", new String[]{"Lite", "Elite", "Better"}, cfg.glassMode, i -> cfg.glassMode = i);
            toggleI(Icons.SOUND, "Sound effects", "Crystal, Soft, Arcade or Glass packs", cfg.sfx, v -> { cfg.sfx = v; });
        } else {
            ImageView logo = new ImageView(this);
            logo.setImageResource(R.mipmap.ic_launcher);
            box.addView(logo, lp(dp(110), dp(110), 20, 6));
            box.addView(text("You're all set", 28, Color.WHITE, true, Gravity.CENTER));
            box.addView(text("Tap the island to open it. Swipe sideways to change page, swipe up to close. Everything can be tuned in Settings.", 15, MUTED, false, Gravity.CENTER), lp(-1, -2, 10, 0));
        }
        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER);
        if (step > 0) nav.addView(pill("Back", false, v -> { step--; render(); }), lp(0, dp(50), 0, 0, 1f));
        nav.addView(pill(step == 3 ? "Finish" : step == 0 ? "Get started" : "Next", true, v -> {
            if (step == 3) { cfg.setupDone = true; applyAll(); HyperService.preview(IslandView.P_MUSIC); render(); }
            else { cfg.save(); step++; render(); }
        }), lp(0, dp(50), 0, 0, 1f));
        box.addView(nav, lp(-1, -2, 28, 0));
    }

    private void permRow(String ti, String sub, boolean ok, String btn, View.OnClickListener l) {
        int ic = ti.startsWith("Island") ? Icons.ISLAND : ti.startsWith("Calendar") ? Icons.CALENDAR : Icons.NOTE;
        LinearLayout row = card();
        row.addView(icon(ic, 0xFFB9A4FF, 26));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(ti, 16, Color.WHITE, true, Gravity.START));
        col.addView(text(sub, 12, MUTED, false, Gravity.START));
        row.addView(col, lp(0, -2, 0, 0, 1f));
        if (ok) { View ck = icon(Icons.CHECK, 0xFF34D399, 24); ((LinearLayout.LayoutParams) ck.getLayoutParams()).rightMargin = 0; row.addView(ck); }
        else {
            Button b = new Button(this);
            b.setText(btn); b.setAllCaps(false); b.setTextColor(Color.WHITE);
            b.setBackground(rounded(ACCENT, 30));
            b.setOnClickListener(l);
            row.addView(b, lp(dp(84), dp(42), 0, 0));
        }
        box.addView(row, lp(-1, -2, 10, 0));
    }

    private static final int[] PG_ICONS = {Icons.NOTE, Icons.TIMER, Icons.CLOCK, Icons.TORCH, Icons.FACE, Icons.BATT, Icons.BELL, Icons.PLAY};

    private void pageSwitches() {
        String[] n = {"Music + synced lyrics", "Timer", "Clock + calendar + alarm", "Flashlight", "Face + fingerprint (lock screen only)", "Battery", "Notifications", "Games (6 playable)"};
        for (int i = 0; i < n.length; i++) {
            final int bit = 1 << i;
            toggleI(PG_ICONS[i], n[i], null, (cfg.islandFeat & bit) != 0, v -> cfg.islandFeat = v ? (cfg.islandFeat | bit) : (cfg.islandFeat & ~bit));
        }
    }

    // -------------------------------------------------------------------- settings

    private void settings() {
        box.setGravity(Gravity.START);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable hb = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF12203F, 0xFF0B4B57, 0xFF16361F});
        hb.setCornerRadius(dp(24));
        head.setBackground(hb);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        head.addView(logo, new LinearLayout.LayoutParams(dp(68), dp(68)));
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        tc.setPadding(dp(14), 0, 0, 0);
        tc.addView(text("Oxri Island", 24, Color.WHITE, true, Gravity.START));
        tc.addView(text("More than just an island", 13, 0xFFB7C6D9, false, Gravity.START));
        TextView ver = text("V6  \u2022  6 games  \u2022  3 glass tiers", 11, 0xFF7CFFB2, true, Gravity.START);
        tc.addView(ver, lp(-2, -2, 6, 0));
        head.addView(tc, lp(0, -2, 0, 0, 1f));
        box.addView(head, lp(-1, -2, 0, 0));

        final EditText sr = new EditText(this);
        sr.setHint("Search features");
        sr.setHintTextColor(MUTED);
        sr.setTextColor(Color.WHITE);
        sr.setTextSize(14);
        sr.setSingleLine(true);
        sr.setText(query);
        sr.setBackground(rounded(CARD, 16));
        sr.setPadding(dp(16), dp(12), dp(16), dp(12));
        box.addView(sr, lp(-1, -2, 14, 0));

        final String[] cn = {"Idle", "Pills", "Glass", "Animation", "Sound", "Games & pages"};
        final String[] cs = {"Position, size, colour, shape", "Position, size, colour, entrance", "Lite, Elite or Better glass", "Speed, spring, transitions", "Sound packs and volume", "6 games, music, timer and more"};
        final int[] ci = {Icons.ISLAND, Icons.LIST, Icons.GLASS, Icons.WAVE, Icons.SOUND, Icons.PLAY};
        final String[][] ck = {
                {"idle", "expanded", "island"},
                {"pill"},
                {"glass", "clearness", "outline"},
                {"anim", "speed", "stiff", "damping", "smooth", "bouncy", "snappy", "custom", "transition", "entrance"},
                {"sound", "sfx", "volume", "pack"},
                {"game", "music", "timer", "clock", "flashlight", "face", "battery", "notification", "live", "lyric"}};
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        for (int r = 0; r < 3; r++) {
            LinearLayout line = new LinearLayout(this);
            for (int k = 0; k < 2; k++) {
                final int ix = r * 2 + k;
                LinearLayout cd = card();
                cd.setOrientation(LinearLayout.VERTICAL);
                cd.setGravity(Gravity.START);
                cd.addView(icon(ci[ix], 0xFFB9A4FF, 22));
                cd.addView(text(cn[ix], 14, Color.WHITE, true, Gravity.START), lp(-1, -2, 8, 0));
                cd.addView(text(cs[ix], 11, MUTED, false, Gravity.START), lp(-1, -2, 2, 0));
                cd.setOnClickListener(v -> { catName = cn[ix]; catKw = ck[ix]; query = ""; render(); });
                LinearLayout.LayoutParams cp = lp(0, -2, 0, 0, 1f);
                cp.setMargins(dp(k == 0 ? 0 : 4), dp(8), dp(k == 0 ? 4 : 0), 0);
                line.addView(cd, cp);
            }
            grid.addView(line, lp(-1, -2, 0, 0));
        }
        box.addView(grid, lp(-1, -2, 4, 0));
        cardsView = grid;
        TextView bk = pill("\u2039  " + (catName == null ? "" : catName), false, v -> { catKw = null; catName = null; query = ""; render(); });
        box.addView(bk, lp(-1, -2, 12, 0));
        backView = bk;
        filterStart = box.getChildCount();
        sr.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable e) {
                query = e.toString().trim().toLowerCase(java.util.Locale.US);
                if (!query.isEmpty()) { catKw = null; catName = null; }
                applyFilter();
            }
        });

        label("Status", Icons.CHECK);
        permRow("Island overlay", "Accessibility service", accOn(), "Open", v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        permRow("Music & live activities", "Notification access", notifOn(), "Open", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        permRow("Calendar events", "Shown on the clock page", calOn(), "Allow", v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1));
        deniedHelp();

        label("Idle", Icons.ISLAND);
        toggleI(Icons.ISLAND, "Oxri Island (master switch)", null, cfg.islandOn, v -> cfg.islandOn = v);
        toggle("Always show the idle pill", "Keeps the pill over your camera", cfg.islandAlways, v -> cfg.islandAlways = v);
        seek("Idle position X", -150, 150, cfg.islandX, " dp", v -> cfg.islandX = v);
        seek("Idle position Y", -20, 120, cfg.islandY, " dp", v -> cfg.islandY = v);
        seek("Idle depth (size)", 70, 130, cfg.islandZ, "%", v -> cfg.islandZ = v);
        seek("Idle width", 50, 220, cfg.islandW, " dp", v -> cfg.islandW = v);
        seek("Idle height", 16, 70, cfg.islandH, " dp", v -> cfg.islandH = v);
        colorRow("Idle colour", cfg.idleColor, v -> cfg.idleColor = v);
        seek("Idle opacity", 20, 100, cfg.idleOpacity, "%", v -> cfg.idleOpacity = v);
        seek("Idle roundness", 20, 100, cfg.idleRound, "%", v -> cfg.idleRound = v);
        colorRow("Idle outline colour", cfg.idleOutline, v -> cfg.idleOutline = v);
        seek("Expanded width", 220, 420, cfg.expW, " dp", v -> cfg.expW = v);
        seek("Expanded height", 110, 260, cfg.expH, " dp", v -> cfg.expH = v);
        colorRow("Expanded colour", cfg.expColor, v -> cfg.expColor = v);

        label("Pills", Icons.LIST);
        toggleI(Icons.LIST, "Pill style (stackable)", "Music: cover, title + 3 lyric lines. Charging, recording, camera, mic and notifications stack", cfg.pills, v -> cfg.pills = v);
        toggle("Keep pills visible", "Off = pills show for a few seconds then tuck away", cfg.pillsKeep, v -> cfg.pillsKeep = v);
        seek("Pill position X", -40, 40, cfg.pillX, " dp", v -> cfg.pillX = v);
        seek("Pill position Y", -10, 40, cfg.pillY, " dp", v -> cfg.pillY = v);
        seek("Pill size", 60, 120, cfg.pillScale, "%", v -> cfg.pillScale = v);
        seek("Pill width", 60, 100, cfg.pillW, "%", v -> cfg.pillW = v);
        seek("Pill roundness", 20, 100, cfg.pillRound, "%", v -> cfg.pillRound = v);
        seek("Pill opacity", 20, 100, cfg.pillOpacity, "%", v -> cfg.pillOpacity = v);
        colorRow("Pill colour", cfg.pillColor, v -> cfg.pillColor = v);
        colorRow("Pill outline colour", cfg.pillOutline, v -> cfg.pillOutline = v);
        chipsCard("Pill entrance", new String[]{"Pop", "Slide", "Fade", "None"}, cfg.pillAnim, i -> cfg.pillAnim = i);

        label("Glass", Icons.GLASS);
        toggleI(Icons.GLASS, "True Liquid Glass", "Translucent glass with a glass rim", cfg.glass, v -> cfg.glass = v);
        chipsCard("Glass quality", new String[]{"Lite", "Elite", "Better"}, cfg.glassMode, i -> cfg.glassMode = i);
        String gd = cfg.glassMode == 0 ? "Lite glass: smoothest on low-end phones. Still a real liquid glass look, optimized."
                : cfg.glassMode == 1 ? "Elite glass: for mid-range chipsets. Moving highlight and glass rim."
                : "Better glass: for high-end phones. Sheen, caustics, chromatic rim and inner glow. Heavier on weaker phones.";
        LinearLayout gdr = card();
        gdr.addView(text(gd, 12, MUTED, false, Gravity.START));
        box.addView(gdr, lp(-1, -2, 8, 0));
        seek("Glass clearness", 0, 100, cfg.glassClear, "%", v -> cfg.glassClear = v);
        toggle("Enable outline", null, cfg.outlineOn, v -> cfg.outlineOn = v);
        toggleI(Icons.ISLAND, "Better Outline", "Ring style like the iPhone lock pill", cfg.betterOutline, v -> cfg.betterOutline = v);
        colorRow("Outline colour (expanded)", cfg.outlineColor, v -> cfg.outlineColor = v);
        seek("Outline thickness", 1, 14, cfg.outlineThick, " \u00D70.5dp", v -> cfg.outlineThick = v);

        label("Animation", Icons.WAVE);
        chipsCard("Animation style", AnimConfig.ANIMS, cfg.anim, i -> cfg.anim = i);
        seek("Animation speed", 60, 180, cfg.animSpeed, "%", v -> cfg.animSpeed = v);
        seek("Open speed", 50, 160, cfg.openSpeed, "%", v -> cfg.openSpeed = v);
        seek("Close speed", 50, 160, cfg.closeSpeed, "%", v -> cfg.closeSpeed = v);
        if (cfg.anim == 3) {
            seek("Stiffness (snap)", 100, 900, cfg.animStiff, "", v -> cfg.animStiff = v);
            seek("Damping (low = bouncy)", 15, 120, cfg.animDamp, "%", v -> cfg.animDamp = v);
        }
        chipsCard("Page transition", new String[]{"Slide", "Fade", "Zoom", "None"}, cfg.pageAnim, i -> cfg.pageAnim = i);
        box.addView(new GraphView(), lp(-1, dp(150), 8, 0));

        label("Sound", Icons.SOUND);
        toggleI(Icons.SOUND, "Sound effects", null, cfg.sfx, v -> cfg.sfx = v);
        chipsCard("Sound pack", Sfx.PACKS, cfg.sfxPack, i -> { cfg.sfxPack = i; Sfx.play(cfg, Sfx.OK); });
        seek("Sound volume", 0, 100, cfg.sfxVol, "%", v -> cfg.sfxVol = v);
        box.addView(iconButton(Icons.PLAY, "Preview sound pack", v -> Sfx.play(cfg, Sfx.OK)), lp(-1, -2, 8, 0));

        label("Pages", Icons.LIST);
        pageSwitches();
        toggleI(Icons.CALENDAR, "Auto-detect live activities", "Calls, navigation, downloads, timers, screen recording and events appear by themselves", cfg.autoLive, v -> cfg.autoLive = v);
        toggleI(Icons.NOTE, "Synced lyrics (needs internet)", null, cfg.lyrics, v -> cfg.lyrics = v);

        label("Behaviour", Icons.GEAR);
        toggle("Hide over control center / shade", "Island disappears while they are open", cfg.shadeFade, v -> cfg.shadeFade = v);

        label("Try it", Icons.PLAY);
        String[] nm = {"Music", "Timer", "Clock", "Flashlight", "Face / fingerprint", "Battery"};
        for (int i = 0; i < nm.length; i++) {
            final int pg = i;
            box.addView(iconButton(PG_ICONS[i], "Preview " + nm[i], v -> HyperService.preview(pg)), lp(-1, -2, 8, 0));
        }
        box.addView(iconButton(Icons.PLAY, "Preview Games", v -> HyperService.preview(IslandView.P_GAME)), lp(-1, -2, 8, 0));
        box.addView(iconButton(Icons.PLAY, "Replay intro", v -> { cfg.setupDone = false; step = 0; cfg.save(); render(); }), lp(-1, -2, 14, 0));
        applyFilter();
    }

    private static final int[] SW = {0xFF000000, 0xFFFFFFFF, 0xFFB44BFF, 0xFF3D8BFF, 0xFF2AD4FF, 0xFF34D399,
            0xFFFFD23F, 0xFFFF9F0A, 0xFFFF6B6B, 0xFFFF5CCB, 0xFF1C1C1E, 0xFF0A2540};

    private void colorRow(final String ti, int curColor, final IntCb cb) {
        LinearLayout row = card();
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(text(ti, 14, Color.WHITE, false, Gravity.START));
        for (int rI = 0; rI < 2; rI++) {
            LinearLayout line = new LinearLayout(this);
            for (int k = 0; k < 6; k++) {
                final int col = SW[rI * 6 + k];
                View sv0 = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(col);
                boolean sel = (curColor & 0xFFFFFF) == (col & 0xFFFFFF);
                g.setStroke(sel ? dp(3) : dp(1), sel ? Color.WHITE : 0x55FFFFFF);
                sv0.setBackground(g);
                sv0.setOnClickListener(x -> { cb.on(col); applyAll(); HyperService.preview(IslandView.P_CLOCK); render(); });
                LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(30), dp(30));
                l.setMargins(0, dp(10), dp(12), 0);
                line.addView(sv0, l);
            }
            row.addView(line);
        }
        row.addView(text("Custom hue", 11, MUTED, false, Gravity.START), lp(-1, -2, 10, 0));
        SeekBar hue = new SeekBar(this);
        hue.setMax(360);
        float[] hsv = new float[3];
        Color.colorToHSV(curColor, hsv);
        hue.setProgress((int) hsv[0]);
        hue.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pr, boolean user) {
                if (user) cb.on(Color.HSVToColor(new float[]{pr, 1f, 1f}));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { }
            @Override public void onStopTrackingTouch(SeekBar sb) { applyAll(); HyperService.preview(IslandView.P_CLOCK); }
        });
        row.addView(hue);
        box.addView(row, lp(-1, -2, 8, 0));
    }

    private void chipsCard(String ti, final String[] names, int sel, final IntCb cb) {
        LinearLayout row = card();
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(text(ti, 14, Color.WHITE, false, Gravity.START));
        LinearLayout line = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            final int ix = i;
            TextView c = text(names[i], 13, Color.WHITE, true, Gravity.CENTER);
            c.setPadding(dp(6), dp(11), dp(6), dp(11));
            c.setBackground(rounded(i == sel ? ACCENT : 0xFF1B1E2C, 30));
            c.setOnClickListener(v -> { cb.on(ix); applyAll(); render(); });
            LinearLayout.LayoutParams l = lp(0, -2, 0, 0, 1f);
            l.setMargins(dp(3), dp(10), dp(3), 0);
            line.addView(c, l);
        }
        row.addView(line);
        box.addView(row, lp(-1, -2, 8, 0));
    }

    // ---------------------------------------------------- search + feature cards filter

    private String rowText(View v) {
        if (v instanceof TextView) return ((TextView) v).getText().toString();
        StringBuilder sb = new StringBuilder();
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sb.append(rowText(g.getChildAt(i))).append(' ');
        }
        return sb.toString();
    }

    private void applyFilter() {
        boolean home = query.isEmpty() && catKw == null;
        if (cardsView != null) cardsView.setVisibility(home ? View.VISIBLE : View.GONE);
        if (backView != null) backView.setVisibility(catKw != null ? View.VISIBLE : View.GONE);
        String sec = "";
        for (int i = filterStart; i < box.getChildCount(); i++) {
            View ch = box.getChildAt(i);
            if (ch.getTag() instanceof String) {
                sec = (String) ch.getTag();
                ch.setVisibility(home ? (sec.equals("Status") || sec.equals("Try it") ? View.VISIBLE : View.GONE) : View.GONE);
                continue;
            }
            boolean show;
            if (home) show = sec.equals("Status") || sec.equals("Try it");
            else {
                String t = rowText(ch).toLowerCase(java.util.Locale.US);
                show = false;
                if (!query.isEmpty()) show = t.contains(query);
                else for (String k : catKw) if (t.contains(k)) { show = true; break; }
            }
            ch.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    // ------------------------------------------------------- "Access denied" fix

    private void deniedHelp() {
        LinearLayout r = iconButton(Icons.HELP, "Access denied / can't turn it on?", v -> showDeniedHelp());
        box.addView(r, lp(-1, -2, 8, 0));
    }

    private void showDeniedHelp() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("Fix: access denied")
                .setMessage("Android blocks accessibility for apps installed outside the Play Store:\n\n"
                        + "1. Tap OPEN APP INFO below\n"
                        + "2. Tap the 3 dots (top right)\n"
                        + "3. Tap \"Allow restricted settings\" and confirm\n"
                        + "4. Come back and turn on Oxri Island in Accessibility\n\n"
                        + "No 3 dots? Try to enable it once first (it fails), then the option appears.\n"
                        + "Xiaomi / HyperOS: also set Autostart ON and Battery saver = No restrictions for this app.")
                .setPositiveButton("Open app info", (dd, w) -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))))
                .setNeutralButton("Accessibility", (dd, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Close", null)
                .show();
    }

    /** Live graph of the spring that drives the island (open animation, 0 -> 1). */
    private final class GraphView extends View {
        private final android.graphics.Paint g = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        GraphView() { super(MainActivity.this); setBackground(rounded(CARD, 18)); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), px = dp(14), py = dp(26);
            float[] s = cfg.spring();
            float x = 0f, v = 0f, T = 0.9f, dt = 0.004f;
            float top = 1.45f;
            g.setStyle(android.graphics.Paint.Style.STROKE);
            g.setStrokeWidth(dp(1));
            g.setColor(0x33FFFFFF);
            float y1 = h - py - (h - 2 * py) * (1f / top);
            c.drawLine(px, y1, w - px, y1, g);
            c.drawLine(px, h - py, w - px, h - py, g);
            g.setStrokeWidth(dp(3));
            g.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            g.setColor(ACCENT);
            path.reset();
            float peak = 0f;
            for (float t = 0f; t <= T; t += dt) {
                v += (s[0] * (1f - x) - s[1] * v) * dt;
                x += v * dt;
                peak = Math.max(peak, x);
                float gx = px + (w - 2 * px) * (t / T);
                float gy = h - py - (h - 2 * py) * (Math.max(0f, Math.min(top, x)) / top);
                if (t == 0f) path.moveTo(gx, gy); else path.lineTo(gx, gy);
            }
            c.drawPath(path, g);
            g.setStyle(android.graphics.Paint.Style.FILL);
            g.setTextSize(dp(11));
            g.setColor(MUTED);
            c.drawText("Animation graph: 0 to " + (int) (T * 1000) + " ms   overshoot " + Math.max(0, Math.round((peak - 1f) * 100)) + "%", px, dp(17), g);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP) HyperService.preview(IslandView.P_CLOCK);
            return true;
        }
    }

    // --------------------------------------------------------------------- widgets

    /** Draws one of the vector Icons. */
    private final class IconView extends View {
        private final int type, color;
        private final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        IconView(int type, int color) { super(MainActivity.this); this.type = type; this.color = color; }
        @Override protected void onDraw(android.graphics.Canvas c) {
            Icons.draw(c, type, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * 0.42f, color, pt);
        }
    }

    private View icon(int type, int color, int sizeDp) {
        View v = new IconView(type, color);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        l.rightMargin = dp(12);
        v.setLayoutParams(l);
        return v;
    }

    private int curIcon = Icons.GEAR;

    interface BoolCb { void on(boolean v); }
    interface IntCb { void on(int v); }

    private void toggle(String ti, String sub, boolean on, final BoolCb cb) { toggleI(curIcon, ti, sub, on, cb); }

    private void toggleI(int ic, String ti, String sub, boolean on, final BoolCb cb) {
        LinearLayout row = card();
        row.addView(icon(ic, 0xFFB9A4FF, 24));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(text(ti, 15, Color.WHITE, false, Gravity.START));
        if (sub != null) col.addView(text(sub, 12, MUTED, false, Gravity.START));
        row.addView(col, lp(0, -2, 0, 0, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setOnCheckedChangeListener((CompoundButton b, boolean c) -> { cb.on(c); applyAll(); });
        row.addView(sw);
        box.addView(row, lp(-1, -2, 8, 0));
    }

    private void seek(String ti, final int min, int max, int val, final String unit, final IntCb cb) {
        LinearLayout row = card();
        row.setOrientation(LinearLayout.VERTICAL);
        final TextView tv = text(ti + ": " + val + unit, 14, Color.WHITE, false, Gravity.START);
        row.addView(tv);
        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(val - min);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                tv.setText(ti + ": " + (p + min) + unit);
                if (u) { cb.on(p + min); for (int q = 0; q < box.getChildCount(); q++) if (box.getChildAt(q) instanceof GraphView) box.getChildAt(q).invalidate(); }
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { applyAll(); HyperService.preview(IslandView.P_CLOCK); }
        });
        row.addView(sb);
        box.addView(row, lp(-1, -2, 8, 0));
    }

    private void chips(final String[] names, int sel, final IntCb cb) {
        final LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            final int ix = i;
            TextView c = text(names[i], 14, Color.WHITE, true, Gravity.CENTER);
            c.setPadding(dp(8), dp(12), dp(8), dp(12));
            c.setBackground(rounded(i == sel ? ACCENT : CARD, 30));
            c.setOnClickListener(v -> { cb.on(ix); applyAll(); render(); });
            row.addView(c, lp(0, -2, 0, 0, 1f));
            ((LinearLayout.LayoutParams) c.getLayoutParams()).setMargins(dp(3), 0, dp(3), 0);
        }
        box.addView(row, lp(-1, -2, 8, 0));
    }

    private void colors() {
        TextView tv = text("Outline color", 14, Color.WHITE, false, Gravity.START);
        LinearLayout row = card();
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(tv);
        LinearLayout sw = new LinearLayout(this);
        for (final int col : AnimConfig.COLORS) {
            View v = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(col);
            g.setStroke(cfg.outlineColor == col ? dp(3) : dp(1), cfg.outlineColor == col ? Color.WHITE : 0x55FFFFFF);
            v.setBackground(g);
            v.setOnClickListener(x -> { cfg.outlineColor = col; applyAll(); HyperService.preview(IslandView.P_CLOCK); render(); });
            LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(32), dp(32));
            l.setMargins(0, dp(10), dp(10), 0);
            sw.addView(v, l);
        }
        row.addView(sw);
        box.addView(row, lp(-1, -2, 8, 0));
    }

    private void label(String s, int ic) {
        curIcon = ic;
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        View v = icon(ic, ACCENT, 18);
        ((LinearLayout.LayoutParams) v.getLayoutParams()).rightMargin = dp(8);
        r.addView(v);
        TextView t = text(s.toUpperCase(), 12, ACCENT, true, Gravity.START);
        t.setLetterSpacing(0.12f);
        r.addView(t);
        r.setTag(s);
        box.addView(r, lp(-1, -2, 24, 2));
    }

    private LinearLayout iconButton(int ic, String label, View.OnClickListener l) {
        LinearLayout r = card();
        r.setGravity(Gravity.CENTER);
        r.addView(icon(ic, Color.WHITE, 22));
        r.addView(text(label, 15, Color.WHITE, true, Gravity.CENTER));
        r.setOnClickListener(l);
        return r;
    }

    private TextView pill(String s, boolean primary, View.OnClickListener l) {
        TextView t = text(s, 16, Color.WHITE, true, Gravity.CENTER);
        t.setBackground(rounded(primary ? ACCENT : CARD, 40));
        t.setOnClickListener(l);
        t.setPadding(dp(12), dp(14), dp(12), dp(14));
        return t;
    }

    private LinearLayout card() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(12), dp(16), dp(12));
        r.setBackground(rounded(CARD, 18));
        return r;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(String s, int sp, int color, boolean bold, int gravity) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(gravity);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h);
        l.topMargin = dp(top); l.bottomMargin = dp(bottom);
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom, float weight) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(w, h, weight);
        l.topMargin = dp(top); l.bottomMargin = dp(bottom);
        return l;
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        render();
        HyperService.refresh();
    }
}
