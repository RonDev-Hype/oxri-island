package com.dynamicisron.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Random;

/** Six real, playable mini games that live inside the island: Snake, Flappy, Pong, Breakout, Tic-Tac-Toe, Memory. */
final class Games {
    static final String[] NAMES = {"Snake", "Flappy", "Pong", "Breakout", "Tic-Tac-Toe", "Memory"};
    static final String[] HINTS = {"Swipe to steer", "Tap to flap", "Drag the paddle", "Drag, tap to launch", "Tap a square", "Match the pairs"};
    private static final int[] PAL = {0xFF5C5C, 0xFFA23F, 0xFFE066, 0x34D399, 0x2AD4FF, 0xB44BFF};

    private final AnimConfig cfg;
    private final SharedPreferences sp;
    private final float d;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final Random rnd = new Random();
    private final int[] best = new int[6];

    private int cur = -1;
    private float W, H, al = 1f;
    private boolean over, won;
    private float overT;
    private int score;

    Games(Context ctx, AnimConfig cfg, float density) {
        this.cfg = cfg;
        this.d = density;
        sp = ctx.getSharedPreferences("oxri_games", Context.MODE_PRIVATE);
        for (int i = 0; i < 6; i++) best[i] = sp.getInt("best" + i, 0);
    }

    boolean active() { return cur >= 0; }
    int current() { return cur; }
    int score() { return score; }
    int best(int i) { return best[i]; }
    boolean isOver() { return over; }

    void start(int g, float w, float h) {
        cur = g; W = w; H = h;
        score = 0;
        reset();
    }

    void exit() { cur = -1; }

    private void restart() {
        if (cur != 4) score = 0;
        reset();
    }

    private void reset() {
        over = false; won = false; overT = 0f;
        switch (cur) {
            case 0: snakeReset(); break;
            case 1: flapReset(); break;
            case 2: pongReset(); break;
            case 3: brkReset(); break;
            case 4: tttReset(); break;
            default: memReset(); break;
        }
    }

    private void finish(boolean win) {
        if (over) return;
        over = true; won = win; overT = 0f;
        boolean better = cur == 5 ? (win && (best[5] == 0 || score < best[5])) : score > best[cur];
        if (better) { best[cur] = score; sp.edit().putInt("best" + cur, score).apply(); }
        Sfx.play(cfg, win ? Sfx.G_WIN : Sfx.G_LOSE);
    }

    // ------------------------------------------------------------------ main hooks

    void update(float dt) {
        if (cur < 0) return;
        if (over) { overT += dt; return; }
        switch (cur) {
            case 0: snakeUpdate(dt); break;
            case 1: flapUpdate(dt); break;
            case 2: pongUpdate(dt); break;
            case 3: brkUpdate(dt); break;
            case 4: tttUpdate(dt); break;
            default: memUpdate(dt); break;
        }
    }

    /** act: 0 down, 1 up, 2 move. x,y are local to the play area. */
    void touch(int act, float x, float y) {
        if (cur < 0) return;
        if (over) {
            if (act == 0 && overT > 0.5f) restart();
            return;
        }
        switch (cur) {
            case 0: snakeTouch(act, x, y); break;
            case 1: if (act == 0) { fv = -H * 1.45f; Sfx.play(cfg, Sfx.TICK); } break;
            case 2: if (act != 1) py = clamp(y, ph / 2f, H - ph / 2f); break;
            case 3: brkTouch(act, x); break;
            case 4: if (act == 0) tttTouch(x, y); break;
            default: if (act == 0) memTouch(x, y); break;
        }
    }

    void draw(Canvas c, RectF r, float a) {
        if (cur < 0) return;
        W = r.width(); H = r.height(); al = a;
        c.save();
        c.translate(r.left, r.top);
        rf.set(0, 0, W, H);
        fill(0xFFFFFF, 0.07f);
        c.drawRoundRect(rf, 14f * d, 14f * d, p);
        c.clipRect(0, 0, W, H);
        switch (cur) {
            case 0: snakeDraw(c); break;
            case 1: flapDraw(c); break;
            case 2: pongDraw(c); break;
            case 3: brkDraw(c); break;
            case 4: tttDraw(c); break;
            default: memDraw(c); break;
        }
        if (over) {
            fill(0x000000, 0.62f);
            c.drawRect(0, 0, W, H, p);
            text(c, won ? "You win!" : "Game over", W / 2f, H / 2f - 4f * d, 20f, won ? 0x34D399 : 0xFF5C5C, 1f, Paint.Align.CENTER);
            text(c, "Tap to play again", W / 2f, H / 2f + 18f * d, 12f, 0xFFFFFF, 0.8f, Paint.Align.CENTER);
        }
        c.restore();
    }

    // ------------------------------------------------------------------ helpers

    private void fill(int rgb, float a) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000 | rgb);
        p.setAlpha((int) (255 * Math.max(0f, Math.min(1f, a * al))));
    }

    private void stroke(int rgb, float a, float w) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w);
        p.setColor(0xFF000000 | rgb);
        p.setAlpha((int) (255 * Math.max(0f, Math.min(1f, a * al))));
    }

    private void text(Canvas c, String s, float x, float y, float size, int rgb, float a, Paint.Align alg) {
        fill(rgb, a);
        p.setTextSize(size * d);
        p.setTextAlign(alg);
        p.setFakeBoldText(true);
        c.drawText(s, x, y, p);
        p.setFakeBoldText(false);
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }

    // ------------------------------------------------------------------ 1. SNAKE

    private int cols, rows, sLen, sDx, sDy, nDx, nDy, fx, fy;
    private final int[] sx = new int[1024], sy = new int[1024];
    private float cell, offX, sAcc, tx0, ty0;

    private void snakeReset() {
        cell = H / 8f;
        cols = Math.max(8, Math.min(60, (int) (W / cell)));
        rows = 8;
        offX = (W - cols * cell) / 2f;
        sLen = 3;
        for (int i = 0; i < sLen; i++) { sx[i] = cols / 3 - i; sy[i] = rows / 2; }
        sDx = nDx = 1; sDy = nDy = 0;
        sAcc = 0f;
        food();
    }

    private void food() {
        for (int tries = 0; tries < 200; tries++) {
            int x = rnd.nextInt(cols), y = rnd.nextInt(rows);
            boolean ok = true;
            for (int i = 0; i < sLen; i++) if (sx[i] == x && sy[i] == y) { ok = false; break; }
            if (ok) { fx = x; fy = y; return; }
        }
    }

    private void snakeUpdate(float dt) {
        float stepT = Math.max(0.055f, 0.13f - score * 0.0025f);
        sAcc += dt;
        while (sAcc >= stepT && !over) {
            sAcc -= stepT;
            sDx = nDx; sDy = nDy;
            int hx = sx[0] + sDx, hy = sy[0] + sDy;
            if (hx < 0 || hy < 0 || hx >= cols || hy >= rows) { finish(false); return; }
            for (int i = 0; i < sLen - 1; i++) if (sx[i] == hx && sy[i] == hy) { finish(false); return; }
            boolean eat = hx == fx && hy == fy;
            if (eat && sLen < sx.length - 1) sLen++;
            for (int i = sLen - 1; i > 0; i--) { sx[i] = sx[i - 1]; sy[i] = sy[i - 1]; }
            sx[0] = hx; sy[0] = hy;
            if (eat) { score++; Sfx.play(cfg, Sfx.G_SCORE); food(); }
        }
    }

    private void snakeTouch(int act, float x, float y) {
        if (act == 0) { tx0 = x; ty0 = y; return; }
        if (act != 2) return;
        float dx = x - tx0, dy = y - ty0;
        if (Math.abs(dx) < 14f * d && Math.abs(dy) < 14f * d) return;
        if (Math.abs(dx) > Math.abs(dy)) { if (sDx == 0) { nDx = dx > 0 ? 1 : -1; nDy = 0; } }
        else if (sDy == 0) { nDy = dy > 0 ? 1 : -1; nDx = 0; }
        tx0 = x; ty0 = y;
    }

    private void snakeDraw(Canvas c) {
        fill(0xFFFFFF, 0.05f);
        for (int i = 0; i < cols; i++) for (int j = 0; j < rows; j++) if (((i + j) & 1) == 0) {
            rf.set(offX + i * cell, j * cell, offX + (i + 1) * cell, (j + 1) * cell);
            c.drawRect(rf, p);
        }
        fill(0xFF5C5C, 1f);
        c.drawCircle(offX + (fx + 0.5f) * cell, (fy + 0.5f) * cell, cell * 0.36f, p);
        for (int i = sLen - 1; i >= 0; i--) {
            fill(i == 0 ? 0x7CFFB2 : 0x34D399, 1f);
            rf.set(offX + sx[i] * cell + 1f * d, sy[i] * cell + 1f * d, offX + (sx[i] + 1) * cell - 1f * d, (sy[i] + 1) * cell - 1f * d);
            c.drawRoundRect(rf, cell * 0.3f, cell * 0.3f, p);
        }
        text(c, String.valueOf(score), W - 8f * d, 16f * d, 14f, 0xFFFFFF, 0.8f, Paint.Align.RIGHT);
    }

    // ------------------------------------------------------------------ 2. FLAPPY

    private float fy0, fv;
    private final float[] pipeX = new float[3], gapY = new float[3];
    private final boolean[] passed = new boolean[3];

    private void flapReset() {
        fy0 = H / 2f; fv = 0f;
        for (int i = 0; i < 3; i++) { pipeX[i] = W * 0.85f + i * W * 0.5f; gapY[i] = H * (0.3f + 0.4f * rnd.nextFloat()); passed[i] = false; }
    }

    private void flapUpdate(float dt) {
        fv += H * 5.2f * dt;
        fy0 += fv * dt;
        float bx = W * 0.22f, br = H * 0.055f, pw = W * 0.07f, gap = H * 0.40f;
        float spd = W * (0.30f + Math.min(0.2f, score * 0.01f));
        for (int i = 0; i < 3; i++) {
            pipeX[i] -= spd * dt;
            if (pipeX[i] < -pw) { pipeX[i] += W * 1.5f; gapY[i] = H * (0.3f + 0.4f * rnd.nextFloat()); passed[i] = false; }
            if (!passed[i] && pipeX[i] + pw < bx - br) { passed[i] = true; score++; Sfx.play(cfg, Sfx.G_SCORE); }
            if (bx + br > pipeX[i] && bx - br < pipeX[i] + pw && (fy0 - br < gapY[i] - gap / 2f || fy0 + br > gapY[i] + gap / 2f)) { finish(false); return; }
        }
        if (fy0 - br < 0f || fy0 + br > H) finish(false);
    }

    private void flapDraw(Canvas c) {
        float pw = W * 0.07f, gap = H * 0.40f;
        for (int i = 0; i < 3; i++) {
            fill(0x34D399, 0.9f);
            c.drawRoundRect(pipeX[i], -10f * d, pipeX[i] + pw, gapY[i] - gap / 2f, 4f * d, 4f * d, p);
            c.drawRoundRect(pipeX[i], gapY[i] + gap / 2f, pipeX[i] + pw, H + 10f * d, 4f * d, 4f * d, p);
        }
        float bx = W * 0.22f, br = H * 0.055f;
        c.save();
        c.rotate(clamp(fv / H * 22f, -25f, 60f), bx, fy0);
        fill(0xFFE066, 1f);
        c.drawCircle(bx, fy0, br, p);
        fill(0xFFA23F, 1f);
        c.drawCircle(bx + br * 0.95f, fy0 + br * 0.15f, br * 0.4f, p);
        fill(0x000000, 1f);
        c.drawCircle(bx + br * 0.35f, fy0 - br * 0.3f, br * 0.2f, p);
        c.restore();
        text(c, String.valueOf(score), W / 2f, 24f * d, 22f, 0xFFFFFF, 0.9f, Paint.Align.CENTER);
    }

    // ------------------------------------------------------------------ 3. PONG

    private float py, ay, bx, by, bvx, bvy, ph, pw0, br0;
    private int aiScore;

    private void pongReset() {
        ph = H * 0.30f; pw0 = W * 0.022f; br0 = H * 0.045f;
        py = ay = H / 2f;
        aiScore = 0;
        serve(1);
    }

    private void serve(int dirX) {
        bx = W / 2f; by = H / 2f;
        float sp = W * 0.50f;
        float ang = (rnd.nextFloat() - 0.5f) * 0.9f;
        bvx = dirX * sp * (float) Math.cos(ang);
        bvy = sp * (float) Math.sin(ang);
    }

    private void pongUpdate(float dt) {
        float aiSp = H * 0.62f;
        ay += clamp(by - ay, -aiSp * dt, aiSp * dt);
        ay = clamp(ay, ph / 2f, H - ph / 2f);
        bx += bvx * dt; by += bvy * dt;
        if (by < br0) { by = br0; bvy = Math.abs(bvy); }
        if (by > H - br0) { by = H - br0; bvy = -Math.abs(bvy); }
        float lx = W * 0.04f + pw0, rx = W - W * 0.04f - pw0;
        if (bvx < 0 && bx - br0 < lx && bx > W * 0.02f && Math.abs(by - py) < ph / 2f + br0) {
            bx = lx + br0; bvx = Math.min(W * 1.1f, -bvx * 1.06f);
            bvy += (by - py) / (ph / 2f) * W * 0.25f;
            Sfx.play(cfg, Sfx.G_HIT);
        }
        if (bvx > 0 && bx + br0 > rx && bx < W * 0.98f && Math.abs(by - ay) < ph / 2f + br0) {
            bx = rx - br0; bvx = -Math.min(W * 1.1f, bvx * 1.06f);
            bvy += (by - ay) / (ph / 2f) * W * 0.25f;
            Sfx.play(cfg, Sfx.G_HIT);
        }
        if (bx < -br0 * 2f) { aiScore++; Sfx.play(cfg, Sfx.FAIL); if (aiScore >= 5) { finish(false); return; } serve(1); }
        if (bx > W + br0 * 2f) { score++; Sfx.play(cfg, Sfx.G_SCORE); if (score >= 5) { finish(true); return; } serve(-1); }
    }

    private void pongDraw(Canvas c) {
        fill(0xFFFFFF, 0.18f);
        for (float y = 4f * d; y < H; y += 12f * d) c.drawRect(W / 2f - 1f * d, y, W / 2f + 1f * d, y + 6f * d, p);
        fill(0x2AD4FF, 1f);
        c.drawRoundRect(W * 0.04f, py - ph / 2f, W * 0.04f + pw0, py + ph / 2f, 3f * d, 3f * d, p);
        fill(0xFF5CCB, 1f);
        c.drawRoundRect(W - W * 0.04f - pw0, ay - ph / 2f, W - W * 0.04f, ay + ph / 2f, 3f * d, 3f * d, p);
        fill(0xFFFFFF, 1f);
        c.drawCircle(bx, by, br0, p);
        text(c, String.valueOf(score), W / 2f - 22f * d, 24f * d, 20f, 0x2AD4FF, 0.9f, Paint.Align.CENTER);
        text(c, String.valueOf(aiScore), W / 2f + 22f * d, 24f * d, 20f, 0xFF5CCB, 0.9f, Paint.Align.CENTER);
    }

    // ------------------------------------------------------------------ 4. BREAKOUT

    private static final int BR = 4, BC = 10;
    private final boolean[][] brick = new boolean[BR][BC];
    private float padX, kx, ky, kvx, kvy, bw, bh, bmx;
    private boolean launched;
    private int lives, left;

    private void brkReset() {
        lives = 3; launched = false;
        padX = W / 2f;
        bmx = 8f * d; bw = (W - 2f * bmx) / BC; bh = H * 0.075f;
        left = 0;
        for (int r = 0; r < BR; r++) for (int cc = 0; cc < BC; cc++) { brick[r][cc] = true; left++; }
    }

    private void brkTouch(int act, float x) {
        padX = clamp(x, W * 0.09f, W * 0.91f);
        if (act == 0 && !launched) {
            launched = true;
            float sp = W * 0.50f;
            kvx = sp * 0.35f; kvy = -sp * 0.94f;
        }
    }

    private void brkUpdate(float dt) {
        float pw = W * 0.18f, pyy = H - H * 0.09f, r = H * 0.038f;
        if (!launched) { kx = padX; ky = pyy - r - 2f * d; return; }
        kx += kvx * dt; ky += kvy * dt;
        if (kx < r) { kx = r; kvx = Math.abs(kvx); }
        if (kx > W - r) { kx = W - r; kvx = -Math.abs(kvx); }
        if (ky < r) { ky = r; kvy = Math.abs(kvy); }
        if (kvy > 0 && ky + r > pyy && ky < pyy + H * 0.05f && Math.abs(kx - padX) < pw / 2f + r) {
            float off = clamp((kx - padX) / (pw / 2f), -1f, 1f);
            float sp = (float) Math.hypot(kvx, kvy) * 1.015f;
            kvx = sp * off * 0.85f;
            kvy = -(float) Math.sqrt(Math.max(sp * sp - kvx * kvx, sp * sp * 0.2f));
            ky = pyy - r;
            Sfx.play(cfg, Sfx.G_HIT);
        }
        int cx = (int) ((kx - bmx) / bw), cy = (int) ((ky - H * 0.08f) / bh);
        if (kx >= bmx && ky >= H * 0.08f && cx >= 0 && cx < BC && cy >= 0 && cy < BR && brick[cy][cx]) {
            brick[cy][cx] = false; left--; score++; kvy = -kvy;
            Sfx.play(cfg, Sfx.G_SCORE);
            if (left <= 0) { finish(true); return; }
        }
        if (ky > H + r) {
            lives--; launched = false;
            Sfx.play(cfg, Sfx.FAIL);
            if (lives <= 0) finish(false);
        }
    }

    private void brkDraw(Canvas c) {
        for (int r = 0; r < BR; r++) for (int cc = 0; cc < BC; cc++) if (brick[r][cc]) {
            fill(PAL[r % PAL.length], 0.95f);
            float x = bmx + cc * bw, y = H * 0.08f + r * bh;
            c.drawRoundRect(x + 1f * d, y + 1f * d, x + bw - 1f * d, y + bh - 1f * d, 3f * d, 3f * d, p);
        }
        float pw = W * 0.18f, pyy = H - H * 0.09f;
        fill(0xFFFFFF, 1f);
        c.drawRoundRect(padX - pw / 2f, pyy, padX + pw / 2f, pyy + H * 0.04f, 4f * d, 4f * d, p);
        c.drawCircle(kx, ky, H * 0.038f, p);
        for (int i = 0; i < lives; i++) { fill(0xFF5C5C, 1f); c.drawCircle(10f * d + i * 12f * d, H - 8f * d, 3.5f * d, p); }
        text(c, String.valueOf(score), W - 8f * d, H - 6f * d, 13f, 0xFFFFFF, 0.8f, Paint.Align.RIGHT);
        if (!launched) text(c, "Tap to launch", W / 2f, H * 0.62f, 12f, 0xFFFFFF, 0.7f, Paint.Align.CENTER);
    }

    // ------------------------------------------------------------------ 5. TIC-TAC-TOE (you = X, island = O)

    private final int[] board = new int[9];
    private boolean aiTurn;
    private float aiWait;
    private static final int[][] LINES = {{0, 1, 2}, {3, 4, 5}, {6, 7, 8}, {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, {0, 4, 8}, {2, 4, 6}};

    private void tttReset() {
        for (int i = 0; i < 9; i++) board[i] = 0;
        aiTurn = false; aiWait = 0f;
    }

    private int winner(int[] b) {
        for (int[] l : LINES) if (b[l[0]] != 0 && b[l[0]] == b[l[1]] && b[l[1]] == b[l[2]]) return b[l[0]];
        return 0;
    }

    private boolean full(int[] b) {
        for (int v : b) if (v == 0) return false;
        return true;
    }

    private int minimax(int[] b, boolean aiMove) {
        int w = winner(b);
        if (w == 2) return 1;
        if (w == 1) return -1;
        if (full(b)) return 0;
        int bestV = aiMove ? -2 : 2;
        for (int i = 0; i < 9; i++) if (b[i] == 0) {
            b[i] = aiMove ? 2 : 1;
            int v = minimax(b, !aiMove);
            b[i] = 0;
            if (aiMove ? v > bestV : v < bestV) bestV = v;
        }
        return bestV;
    }

    private void tttCheckEnd() {
        int w = winner(board);
        if (w == 1) { score++; finish(true); }
        else if (w == 2) finish(false);
        else if (full(board)) { finish(false); won = false; }
    }

    private void tttUpdate(float dt) {
        if (!aiTurn) return;
        aiWait += dt;
        if (aiWait < 0.4f) return;
        int move = -1;
        if (rnd.nextFloat() < 0.25f) {
            int n = 0;
            for (int i = 0; i < 9; i++) if (board[i] == 0) n++;
            int k = rnd.nextInt(Math.max(1, n));
            for (int i = 0; i < 9; i++) if (board[i] == 0 && k-- == 0) { move = i; break; }
        } else {
            int bv = -2;
            for (int i = 0; i < 9; i++) if (board[i] == 0) {
                board[i] = 2;
                int v = minimax(board, false);
                board[i] = 0;
                if (v > bv) { bv = v; move = i; }
            }
        }
        if (move >= 0) { board[move] = 2; Sfx.play(cfg, Sfx.TICK); }
        aiTurn = false;
        tttCheckEnd();
    }

    private void tttTouch(float x, float y) {
        if (aiTurn) return;
        float s = H * 0.94f, ox = (W - s) / 2f, oy = (H - s) / 2f;
        int cx = (int) ((x - ox) / (s / 3f)), cy = (int) ((y - oy) / (s / 3f));
        if (x < ox || y < oy || cx < 0 || cx > 2 || cy < 0 || cy > 2) return;
        int i = cy * 3 + cx;
        if (board[i] != 0) return;
        board[i] = 1;
        Sfx.play(cfg, Sfx.TICK);
        tttCheckEnd();
        if (!over) { aiTurn = true; aiWait = 0f; }
    }

    private void tttDraw(Canvas c) {
        float s = H * 0.94f, ox = (W - s) / 2f, oy = (H - s) / 2f, q = s / 3f;
        stroke(0xFFFFFF, 0.35f, 2f * d);
        for (int i = 1; i < 3; i++) {
            c.drawLine(ox + i * q, oy + 4f * d, ox + i * q, oy + s - 4f * d, p);
            c.drawLine(ox + 4f * d, oy + i * q, ox + s - 4f * d, oy + i * q, p);
        }
        for (int i = 0; i < 9; i++) {
            float cx = ox + (i % 3 + 0.5f) * q, cy = oy + (i / 3 + 0.5f) * q, r = q * 0.28f;
            if (board[i] == 1) {
                stroke(0x2AD4FF, 1f, 3.4f * d);
                c.drawLine(cx - r, cy - r, cx + r, cy + r, p);
                c.drawLine(cx - r, cy + r, cx + r, cy - r, p);
            } else if (board[i] == 2) {
                stroke(0xFF5CCB, 1f, 3.4f * d);
                c.drawCircle(cx, cy, r, p);
            }
        }
        text(c, "You " + score, 10f * d, 18f * d, 13f, 0x2AD4FF, 0.9f, Paint.Align.LEFT);
        if (over && !won) { /* draw (or loss) is shown by the overlay */ }
    }

    // ------------------------------------------------------------------ 6. MEMORY

    private final int[] card = new int[12], cst = new int[12];
    private int first, second, moves;
    private float memWait;

    private void memReset() {
        for (int i = 0; i < 12; i++) { card[i] = i / 2; cst[i] = 0; }
        for (int i = 11; i > 0; i--) { int j = rnd.nextInt(i + 1); int t = card[i]; card[i] = card[j]; card[j] = t; }
        first = second = -1; moves = 0; memWait = 0f; score = 0;
    }

    private void memUpdate(float dt) {
        if (memWait > 0f) {
            memWait -= dt;
            if (memWait <= 0f && first >= 0 && second >= 0) {
                cst[first] = 0; cst[second] = 0;
                first = second = -1;
            }
        }
    }

    private void memTouch(float x, float y) {
        if (memWait > 0f) return;
        float gw = (W - 16f * d) / 6f, gh = (H - 16f * d) / 2f;
        int cx = (int) ((x - 8f * d) / gw), cy = (int) ((y - 8f * d) / gh);
        if (x < 8f * d || y < 8f * d || cx < 0 || cx > 5 || cy < 0 || cy > 1) return;
        int i = cy * 6 + cx;
        if (cst[i] != 0) return;
        cst[i] = 1;
        Sfx.play(cfg, Sfx.TICK);
        if (first < 0) { first = i; return; }
        second = i;
        moves++; score = moves;
        if (card[first] == card[second]) {
            cst[first] = 2; cst[second] = 2;
            first = second = -1;
            Sfx.play(cfg, Sfx.G_SCORE);
            boolean all = true;
            for (int k = 0; k < 12; k++) if (cst[k] != 2) all = false;
            if (all) finish(true);
        } else memWait = 0.7f;
    }

    private void memDraw(Canvas c) {
        float gw = (W - 16f * d) / 6f, gh = (H - 16f * d) / 2f;
        for (int i = 0; i < 12; i++) {
            float x = 8f * d + (i % 6) * gw, y = 8f * d + (i / 6) * gh;
            rf.set(x + 3f * d, y + 3f * d, x + gw - 3f * d, y + gh - 3f * d);
            if (cst[i] == 0) {
                fill(0xFFFFFF, 0.14f);
                c.drawRoundRect(rf, 10f * d, 10f * d, p);
                text(c, "?", rf.centerX(), rf.centerY() + 6f * d, 18f, 0xFFFFFF, 0.5f, Paint.Align.CENTER);
            } else {
                fill(PAL[card[i]], cst[i] == 2 ? 0.55f : 1f);
                c.drawRoundRect(rf, 10f * d, 10f * d, p);
                fill(0xFFFFFF, cst[i] == 2 ? 0.5f : 0.9f);
                c.drawCircle(rf.centerX(), rf.centerY(), Math.min(rf.width(), rf.height()) * 0.18f, p);
            }
        }
        text(c, "Moves " + moves, W - 8f * d, H - 2f * d, 11f, 0xFFFFFF, 0.6f, Paint.Align.RIGHT);
    }
}
