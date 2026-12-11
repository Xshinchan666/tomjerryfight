package com.custom.danapp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private GameView gameView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        gameView = new GameView(this);
        rootLayout.addView(gameView);

        // Control Panel
        LinearLayout controlLayout = new LinearLayout(this);
        controlLayout.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams controlParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        controlParams.gravity = android.view.Gravity.BOTTOM;
        controlParams.setMargins(20, 20, 20, 30);
        controlLayout.setLayoutParams(controlParams);

        // Action row 1: Move Left, Move Right, Jump
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setWeightSum(3);

        Button btnLeft = createGameButton("◀ KIRI");
        Button btnRight = createGameButton("KANAN ▶");
        Button btnJump = createGameButton("LOMPAT ⬆");

        row1.addView(btnLeft);
        row1.addView(btnJump);
        row1.addView(btnRight);

        // Action row 2: Attacks
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setWeightSum(3);
        row2.setPadding(0, 15, 0, 0);

        Button btnPunch = createGameButton("TINJU 👊");
        Button btnCheese = createGameButton("LEMPAR KEJU 🧀");
        Button btnSuper = createGameButton("PALU GADA 🔨");

        row2.addView(btnPunch);
        row2.addView(btnCheese);
        row2.addView(btnSuper);

        controlLayout.addView(row1);
        controlLayout.addView(row2);

        rootLayout.addView(controlLayout);
        setContentView(rootLayout);

        // Button Listeners for Jerry (Player)
        btnLeft.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) gameView.moveJerry(-1);
            else if (event.getAction() == MotionEvent.ACTION_UP) gameView.stopJerry();
            return true;
        });

        btnRight.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) gameView.moveJerry(1);
            else if (event.getAction() == MotionEvent.ACTION_UP) gameView.stopJerry();
            return true;
        });

        btnJump.setOnClickListener(v -> gameView.jumpJerry());
        btnPunch.setOnClickListener(v -> gameView.attackPunch());
        btnCheese.setOnClickListener(v -> gameView.throwCheese());
        btnSuper.setOnClickListener(v -> gameView.hammerSmash());
    }

    private Button createGameButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(13);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackgroundColor(Color.parseColor("#222222"));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        p.setMargins(8, 0, 8, 0);
        btn.setLayoutParams(p);
        return btn;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gameView != null) gameView.pause();
    }

    // GAME VIEW CLASS
    public static class GameView extends View {
        private final Handler gameHandler = new Handler(Looper.getMainLooper());
        private boolean isRunning = true;

        // Player (Jerry the Mouse)
        private float jerryX = 150;
        private float jerryY = 0;
        private float jerryVY = 0;
        private int jerryHP = 100;
        private int jerryScore = 0;
        private int jerryDir = 0; // -1 left, 1 right
        private boolean jerryAttacking = false;
        private int jerryAttackTimer = 0;
        private String jerryAttackType = "";

        // Enemy (Tom the Cat)
        private float tomX = 600;
        private float tomY = 0;
        private float tomVY = 0;
        private int tomHP = 120;
        private boolean tomAttacking = false;
        private int tomAttackTimer = 0;
        private int tomAIInterval = 0;

        // Projectiles
        private static class Projectile {
            float x, y;
            float vx;
            String type; // "CHEESE" or "FISHBONE"
            Projectile(float x, float y, float vx, String type) {
                this.x = x;
                this.y = y;
                this.vx = vx;
                this.type = type;
            }
        }
        private final ArrayList<Projectile> projectiles = new ArrayList<>();

        // Hit Effects
        private static class HitEffect {
            float x, y;
            String text;
            int life;
            HitEffect(float x, float y, String text) {
                this.x = x;
                this.y = y;
                this.text = text;
                this.life = 20;
            }
        }
        private final ArrayList<HitEffect> effects = new ArrayList<>();

        private Paint paint;
        private float groundY = 0;
        private final Random random = new Random();

        public GameView(Context context) {
            super(context);
            paint = new Paint();
            paint.setAntiAlias(true);

            // Loop runnable
            Runnable loop = new Runnable() {
                @Override
                public void run() {
                    if (isRunning) {
                        updateGame();
                        invalidate();
                    }
                    gameHandler.postDelayed(this, 30);
                }
            };
            gameHandler.post(loop);
        }

        public void resume() {
            isRunning = true;
        }

        public void pause() {
            isRunning = false;
        }

        public void moveJerry(int dir) {
            this.jerryDir = dir;
        }

        public void stopJerry() {
            this.jerryDir = 0;
        }

        public void jumpJerry() {
            if (jerryY >= groundY - 5) {
                jerryVY = -28f;
            }
        }

        public void attackPunch() {
            jerryAttacking = true;
            jerryAttackType = "PUNCH";
            jerryAttackTimer = 10;
            // Check hit Tom
            if (Math.abs((jerryX + 40) - tomX) < 110) {
                tomHP -= 10;
                jerryScore += 50;
                effects.add(new HitEffect(tomX, tomY - 50, "POW! -10"));
            }
        }

        public void throwCheese() {
            projectiles.add(new Projectile(jerryX + 50, jerryY - 30, 18f, "CHEESE"));
        }

        public void hammerSmash() {
            jerryAttacking = true;
            jerryAttackType = "HAMMER";
            jerryAttackTimer = 14;
            if (Math.abs((jerryX + 40) - tomX) < 140) {
                tomHP -= 25;
                jerryScore += 150;
                effects.add(new HitEffect(tomX, tomY - 80, "CLANG!! -25"));
            }
        }

        private void updateGame() {
            if (groundY == 0) return;

            // Jerry movement & gravity
            jerryX += jerryDir * 12;
            if (jerryX < 40) jerryX = 40;
            if (jerryX > getWidth() - 80) jerryX = getWidth() - 80;

            jerryY += jerryVY;
            jerryVY += 1.8f;
            if (jerryY > groundY) {
                jerryY = groundY;
                jerryVY = 0;
            }

            if (jerryAttackTimer > 0) {
                jerryAttackTimer--;
            } else {
                jerryAttacking = false;
            }

            // Tom AI
            tomAIInterval++;
            if (tomHP > 0 && jerryHP > 0) {
                // Move towards or jump away
                float dist = tomX - jerryX;
                if (tomAIInterval % 40 == 0) {
                    if (random.nextBoolean() && tomY >= groundY - 5) {
                        tomVY = -24f; // Tom jump
                    }
                }

                if (dist > 130) {
                    tomX -= 5;
                } else if (dist < -50) {
                    tomX += 5;
                } else {
                    // Close combat attack
                    if (tomAIInterval % 25 == 0) {
                        tomAttacking = true;
                        tomAttackTimer = 12;
                        jerryHP -= 12;
                        effects.add(new HitEffect(jerryX, jerryY - 40, "SWIPE! -12"));
                    }
                }

                // Tom throw fishbone
                if (tomAIInterval % 70 == 0 && dist > 150) {
                    projectiles.add(new Projectile(tomX - 40, tomY - 40, -14f, "FISHBONE"));
                }
            }

            tomY += tomVY;
            tomVY += 1.8f;
            if (tomY > groundY) {
                tomY = groundY;
                tomVY = 0;
            }

            if (tomAttackTimer > 0) {
                tomAttackTimer--;
            } else {
                tomAttacking = false;
            }

            // Update Projectiles
            Iterator<Projectile> itP = projectiles.iterator();
            while (itP.hasNext()) {
                Projectile p = itP.next();
                p.x += p.vx;

                if (p.type.equals("CHEESE")) {
                    if (Math.abs(p.x - tomX) < 40 && Math.abs(p.y - (tomY - 40)) < 70) {
                        tomHP -= 15;
                        jerryScore += 75;
                        effects.add(new HitEffect(tomX, tomY - 60, "SPLAT! -15"));
                        itP.remove();
                        continue;
                    }
                } else if (p.type.equals("FISHBONE")) {
                    if (Math.abs(p.x - jerryX) < 35 && Math.abs(p.y - (jerryY - 30)) < 60) {
                        jerryHP -= 14;
                        effects.add(new HitEffect(jerryX, jerryY - 40, "OUCH! -14"));
                        itP.remove();
                        continue;
                    }
                }

                if (p.x < 0 || p.x > getWidth()) {
                    itP.remove();
                }
            }

            // Update Effects
            Iterator<HitEffect> itE = effects.iterator();
            while (itE.hasNext()) {
                HitEffect e = itE.next();
                e.y -= 2;
                e.life--;
                if (e.life <= 0) {
                    itE.remove();
                }
            }

            // Respawn / Reset if dead
            if (tomHP <= 0) {
                tomHP = 120 + (jerryScore / 100) * 10;
                tomX = getWidth() - 100;
                effects.add(new HitEffect(getWidth() / 2f, getHeight() / 2f, "TOM K.O.! +500"));
                jerryScore += 500;
            }
            if (jerryHP <= 0) {
                jerryHP = 100;
                jerryScore = Math.max(0, jerryScore - 200);
                jerryX = 100;
                effects.add(new HitEffect(getWidth() / 2f, getHeight() / 2f, "JERRY RESPAWNED"));
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            int width = getWidth();
            int height = getHeight();
            groundY = height * 0.65f;

            // Background Living Room Scene
            paint.setColor(Color.parseColor("#1A1110")); // Dark cartoon wall
            canvas.drawRect(0, 0, width, groundY, paint);

            // Wallpaper stripes
            paint.setColor(Color.parseColor("#2B1D1A"));
            paint.setStrokeWidth(4);
            for (int x = 0; x < width; x += 60) {
                canvas.drawLine(x, 0, x, groundY, paint);
            }

            // Floor (Wooden parquet)
            paint.setColor(Color.parseColor("#4A2E18"));
            canvas.drawRect(0, groundY, width, height, paint);
            paint.setColor(Color.parseColor("#342010"));
            for (float y = groundY; y < height; y += 35) {
                canvas.drawLine(0, y, width, y, paint);
            }

            // Mouse hole in wall
            paint.setColor(Color.parseColor("#0A0A0A"));
            RectF hole = new RectF(40, groundY - 70, 110, groundY);
            canvas.drawArc(hole, 180, 180, true, paint);
            canvas.drawRect(40, groundY - 35, 110, groundY, paint);

            // Draw HUD (Health and Score)
            drawHUD(canvas, width);

            // Draw Jerry (Brown Cartoon Mouse)
            drawJerry(canvas, jerryX, jerryY);

            // Draw Tom (Grey/Blue Cartoon Cat)
            drawTom(canvas, tomX, tomY);

            // Draw Projectiles
            for (Projectile p : projectiles) {
                if (p.type.equals("CHEESE")) {
                    paint.setColor(Color.parseColor("#FFD700")); // Yellow cheese
                    canvas.drawCircle(p.x, p.y, 14, paint);
                    paint.setColor(Color.parseColor("#FFA500"));
                    canvas.drawCircle(p.x - 4, p.y - 3, 3, paint);
                    canvas.drawCircle(p.x + 3, p.y + 4, 4, paint);
                } else {
                    paint.setColor(Color.LTGRAY);
                    canvas.drawLine(p.x - 12, p.y, p.x + 12, p.y, paint);
                    canvas.drawLine(p.x - 6, p.y - 6, p.x - 6, p.y + 6, paint);
                    canvas.drawLine(p.x + 6, p.y - 6, p.x + 6, p.y + 6, paint);
                }
            }

            // Draw Hit Effects
            paint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            paint.setTextSize(28);
            for (HitEffect e : effects) {
                paint.setColor(Color.YELLOW);
                canvas.drawText(e.text, e.x - 30, e.y, paint);
            }
        }

        private void drawHUD(Canvas canvas, int width) {
            // Jerry Health Bar (Left)
            paint.setColor(Color.WHITE);
            paint.setTextSize(22);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            canvas.drawText("🐭 JERRY (HP: " + jerryHP + ")", 30, 50, paint);
            paint.setColor(Color.DKGRAY);
            canvas.drawRect(30, 65, 330, 85, paint);
            paint.setColor(Color.parseColor("#00E676"));
            canvas.drawRect(30, 65, 30 + Math.max(0, jerryHP * 3), 85, paint);

            // Tom Health Bar (Right)
            paint.setColor(Color.WHITE);
            canvas.drawText("🐱 TOM (HP: " + tomHP + ")", width - 330, 50, paint);
            paint.setColor(Color.DKGRAY);
            canvas.drawRect(width - 330, 65, width - 30, 85, paint);
            paint.setColor(Color.parseColor("#FF3D00"));
            canvas.drawRect(width - 330, 65, width - 330 + Math.max(0, (tomHP / 120.0f) * 300), 85, paint);

            // Score Board (Center)
            paint.setColor(Color.YELLOW);
            paint.setTextSize(26);
            String scoreStr = "SKOR: " + jerryScore;
            float textW = paint.measureText(scoreStr);
            canvas.drawText(scoreStr, (width - textW) / 2, 75, paint);
        }

        private void drawJerry(Canvas canvas, float x, float y) {
            // Body
            paint.setColor(Color.parseColor("#8D5524")); // Jerry brown
            canvas.drawOval(new RectF(x - 22, y - 55, x + 22, y), paint);

            // Belly
            paint.setColor(Color.parseColor("#E0AC69"));
            canvas.drawOval(new RectF(x - 12, y - 45, x + 12, y - 10), paint);

            // Head
            paint.setColor(Color.parseColor("#8D5524"));
            canvas.drawCircle(x, y - 65, 20, paint);

            // Big Ears
            paint.setColor(Color.parseColor("#8D5524"));
            canvas.drawCircle(x - 18, y - 82, 14, paint);
            canvas.drawCircle(x + 18, y - 82, 14, paint);
            paint.setColor(Color.parseColor("#FFB6C1")); // Inner pink ear
            canvas.drawCircle(x - 18, y - 82, 8, paint);
            canvas.drawCircle(x + 18, y - 82, 8, paint);

            // Eyes & Nose
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x + 5, y - 68, 5, paint);
            paint.setColor(Color.BLACK);
            canvas.drawCircle(x + 7, y - 68, 2.5f, paint);
            canvas.drawCircle(x + 16, y - 63, 3, paint); // Snout/Nose

            // Feet
            paint.setColor(Color.parseColor("#8D5524"));
            canvas.drawOval(new RectF(x - 25, y - 8, x - 5, y + 4), paint);
            canvas.drawOval(new RectF(x + 5, y - 8, x + 25, y + 4), paint);

            // Tail
            paint.setColor(Color.parseColor("#6A3D18"));
            paint.setStrokeWidth(4);
            canvas.drawLine(x - 20, y - 20, x - 45, y - 35, paint);

            // Action Render (Punch or Hammer)
            if (jerryAttacking) {
                if ("HAMMER".equals(jerryAttackType)) {
                    // Big Cartoon Mallet
                    paint.setColor(Color.parseColor("#8D6E63"));
                    paint.setStrokeWidth(6);
                    canvas.drawLine(x + 10, y - 40, x + 50, y - 65, paint);
                    paint.setColor(Color.parseColor("#5D4037"));
                    canvas.drawRect(x + 40, y - 85, x + 75, y - 45, paint);
                } else {
                    // Boxing glove
                    paint.setColor(Color.RED);
                    canvas.drawCircle(x + 35, y - 45, 14, paint);
                }
            }
        }

        private void drawTom(Canvas canvas, float x, float y) {
            // Body
            paint.setColor(Color.parseColor("#5A6B7C")); // Tom blue-gray
            canvas.drawOval(new RectF(x - 35, y - 95, x + 35, y), paint);

            // Belly
            paint.setColor(Color.parseColor("#D5D8DC"));
            canvas.drawOval(new RectF(x - 20, y - 80, x + 20, y - 10), paint);

            // Head
            paint.setColor(Color.parseColor("#5A6B7C"));
            canvas.drawCircle(x, y - 110, 30, paint);

            // Pointed Cat Ears
            paint.setColor(Color.parseColor("#5A6B7C"));
            paint.setStyle(Paint.Style.FILL);
            android.graphics.Path earLeft = new android.graphics.Path();
            earLeft.moveTo(x - 25, y - 130);
            earLeft.lineTo(x - 35, y - 155);
            earLeft.lineTo(x - 10, y - 135);
            earLeft.close();
            canvas.drawPath(earLeft, paint);

            android.graphics.Path earRight = new android.graphics.Path();
            earRight.moveTo(x + 25, y - 130);
            earRight.lineTo(x + 35, y - 155);
            earRight.lineTo(x + 10, y - 135);
            earRight.close();
            canvas.drawPath(earRight, paint);

            // Yellow Green Cartoon Eyes
            paint.setColor(Color.parseColor("#FFEB3B"));
            canvas.drawCircle(x - 10, y - 115, 7, paint);
            paint.setColor(Color.BLACK);
            canvas.drawCircle(x - 10, y - 115, 3, paint);

            // Whiskers
            paint.setColor(Color.WHITE);
            paint.setStrokeWidth(2);
            canvas.drawLine(x - 15, y - 105, x - 45, y - 112, paint);
            canvas.drawLine(x - 15, y - 100, x - 45, y - 100, paint);

            // Feet
            paint.setColor(Color.parseColor("#D5D8DC"));
            canvas.drawOval(new RectF(x - 38, y - 12, x - 10, y + 4), paint);
            canvas.drawOval(new RectF(x + 10, y - 12, x + 38, y + 4), paint);

            // Tom Attack Claws
            if (tomAttacking) {
                paint.setColor(Color.WHITE);
                paint.setStrokeWidth(4);
                canvas.drawLine(x - 30, y - 70, x - 65, y - 60, paint);
                canvas.drawLine(x - 30, y - 65, x - 65, y - 50, paint);
                canvas.drawLine(x - 30, y - 60, x - 65, y - 40, paint);
            }
        }
    }
}
