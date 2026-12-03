package com.livepodcast;

import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.view.LifecycleCameraController;
import androidx.camera.view.PreviewView;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Random;

/**
 * Full screen FRONT camera preview only.
 * PREVIEW use case only: no photo capture, no video capture, no analysis, no files, no network.
 * Everything lives in RAM and is wiped on stop / destroy / manual destroy.
 */
public final class LiveActivity extends AppCompatActivity {

    private static final long COMMENT_EVERY_MS = 5000L;
    private static final int MAX_COMMENTS = 4;
    private static final int START_VIEWERS = 100;
    private static final int TARGET_VIEWERS = 1000;

    private static final String[] NAMES = {
            "Aarav", "Diya", "Rohan", "Isha", "Kabir", "Meera", "Vihaan", "Anaya", "Arjun", "Sara",
            "Neel", "Tara", "Dev", "Nisha", "Yash", "Riya", "Om", "Zara", "Veer", "Anvi"
    };

    private static final String[] LINES = {
            "joined the live", "this is amazing 😍", "hello from Delhi 👋", "audio is crystal clear",
            "❤️❤️❤️", "best podcast ever", "waited all day for this", "🔥🔥🔥",
            "you look great today", "greetings from Mumbai", "keep going 👏", "so helpful, thank you",
            "sharing this right now", "first time here, love it", "wow 😮", "good vibes only ✨",
            "listening while working 🎧", "legend 🙌", "much love from Pune", "quality is top notch",
            "hello from Bengaluru", "this topic is gold", "stay awesome 🌟", "watching from Jaipur"
    };

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final ArrayList<Integer> deck = new ArrayList<>();

    private PreviewView preview;
    private LifecycleCameraController camera;
    private LinearLayout comments;
    private TextView viewersText;
    private View dot;
    private View blackout;

    private int viewers = START_VIEWERS;
    private int deckPos = 0;
    private boolean dotOn = true;
    private boolean wiped = false;

    private final Runnable counter = new Runnable() {
        @Override public void run() {
            if (wiped) return;
            if (viewers < TARGET_VIEWERS) {
                viewers = Math.min(TARGET_VIEWERS, viewers + 9 + rnd.nextInt(26));
                viewersText.setText(String.format(Locale.US, "%,d", viewers));
                ui.postDelayed(this, 80L);
            } else {
                viewers = Math.max(970, Math.min(1500, viewers + rnd.nextInt(15) - 5));
                viewersText.setText(String.format(Locale.US, "%,d", viewers));
                ui.postDelayed(this, 700L);
            }
        }
    };

    private final Runnable chatter = new Runnable() {
        @Override public void run() {
            if (wiped) return;
            pushComment();
            ui.postDelayed(this, COMMENT_EVERY_MS);
        }
    };

    private final Runnable blink = new Runnable() {
        @Override public void run() {
            if (wiped) return;
            dotOn = !dotOn;
            dot.setAlpha(dotOn ? 1f : 0.25f);
            ui.postDelayed(this, 600L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_live);

        preview = findViewById(R.id.preview);
        comments = findViewById(R.id.commentBox);
        viewersText = findViewById(R.id.viewers);
        dot = findViewById(R.id.liveDot);
        blackout = findViewById(R.id.blackout);
        View top = findViewById(R.id.topBar);
        View bottom = findViewById(R.id.bottomBar);
        Button destroy = findViewById(R.id.btnDestroy);

        preview.setImplementationMode(PreviewView.ImplementationMode.PERFORMANCE);
        preview.setScaleType(PreviewView.ScaleType.FILL_CENTER);

        final int pad = dp(12);
        ViewCompat.setOnApplyWindowInsetsListener(top, (v, insets) -> {
            int t = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()).top;
            v.setPadding(pad, t + pad, pad, pad);
            return insets;
        });
        ViewCompat.setOnApplyWindowInsetsListener(bottom, (v, insets) -> {
            int b = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()).bottom;
            v.setPadding(pad, pad, pad, b + pad);
            return insets;
        });

        destroy.setOnClickListener(v -> destroyNow());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { destroyNow(); }
        });

        viewersText.setText(String.format(Locale.US, "%,d", viewers));
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (wiped) return;
        hideSystemBars();
        startCamera();
        ui.postDelayed(counter, 150L);
        ui.postDelayed(chatter, 1200L);
        ui.postDelayed(blink, 600L);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !wiped) hideSystemBars();
    }

    @Override
    protected void onStop() {
        ui.removeCallbacksAndMessages(null);
        stopCamera();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        wipe();
        super.onDestroy();
    }

    private void startCamera() {
        if (camera != null) return;
        camera = new LifecycleCameraController(this);
        // Preview is always enabled by CameraController. 0 = no ImageCapture,
        // no ImageAnalysis, no VideoCapture -> live preview only.
        camera.setEnabledUseCases(0);
        camera.setCameraSelector(CameraSelector.DEFAULT_FRONT_CAMERA);
        preview.setController(camera);
        camera.bindToLifecycle(this);
    }

    private void stopCamera() {
        if (camera != null) {
            camera.unbind();
            camera = null;
        }
        preview.setController(null);
    }

    private void wipe() {
        wiped = true;
        ui.removeCallbacksAndMessages(null);
        stopCamera();
        for (int i = 0; i < comments.getChildCount(); i++) {
            comments.getChildAt(i).animate().cancel();
        }
        comments.removeAllViews();
        deck.clear();
        deckPos = 0;
        viewers = START_VIEWERS;
        viewersText.setText("0");
        blackout.setVisibility(View.VISIBLE);
    }

    private void destroyNow() {
        wipe();
        finishAffinity();
        finishAndRemoveTask();
    }

    private void pushComment() {
        if (deckPos >= deck.size()) {
            deck.clear();
            for (int i = 0; i < LINES.length; i++) deck.add(i);
            Collections.shuffle(deck, rnd);
            deckPos = 0;
        }
        String line = LINES[deck.get(deckPos++)];
        String name = NAMES[rnd.nextInt(NAMES.length)];

        SpannableString s = new SpannableString(name + "  " + line);
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(0xFFFFB3C7), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        TextView tv = new TextView(this);
        tv.setText(s);
        tv.setTextSize(13f);
        tv.setTextColor(0xFFF3F4F8);
        tv.setMaxWidth(dp(290));
        tv.setBackgroundResource(R.drawable.bg_comment);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        comments.addView(tv, lp);

        while (comments.getChildCount() > MAX_COMMENTS) comments.removeViewAt(0);

        tv.setAlpha(0f);
        tv.setTranslationY(dp(14));
        tv.animate().alpha(1f).translationY(0f).setDuration(240L).start();
    }

    private void hideSystemBars() {
        WindowInsetsControllerCompat c =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsetsCompat.Type.systemBars());
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
