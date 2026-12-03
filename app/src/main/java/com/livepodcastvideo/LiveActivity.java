package com.livepodcastvideo;

import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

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
 * Full screen live look: front camera preview OR a local video looping forever.
 * Camera path is PREVIEW only: no photos, no video recording, no files, no network.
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

    private View root;
    private PreviewView preview;
    private VideoView video;
    private LifecycleCameraController camera;
    private LinearLayout comments;
    private TextView viewersText;
    private TextView modeHint;
    private View dot;
    private View blackout;

    private boolean videoMode;
    private int viewers = START_VIEWERS;
    private int deckPos = 0;
    private int customPos = 0;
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

        root = findViewById(R.id.root);
        preview = findViewById(R.id.preview);
        video = findViewById(R.id.video);
        comments = findViewById(R.id.commentBox);
        viewersText = findViewById(R.id.viewers);
        modeHint = findViewById(R.id.modeHint);
        dot = findViewById(R.id.liveDot);
        blackout = findViewById(R.id.blackout);
        View top = findViewById(R.id.topBar);
        View bottom = findViewById(R.id.bottomBar);
        Button destroy = findViewById(R.id.btnDestroy);

        videoMode = Session.VIDEO != null;
        preview.setVisibility(videoMode ? View.GONE : View.VISIBLE);
        video.setVisibility(videoMode ? View.VISIBLE : View.GONE);
        modeHint.setText(videoMode ? R.string.hint_video : R.string.hint_camera);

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
        if (videoMode) startVideo(); else startCamera();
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
        stopVideo();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        wipe();
        Session.wipe();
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

    private void startVideo() {
        video.setOnPreparedListener(mp -> {
            mp.setLooping(true);
            fillScreen(mp.getVideoWidth(), mp.getVideoHeight());
            mp.start();
        });
        video.setOnErrorListener((mp, what, extra) -> {
            Toast.makeText(this, R.string.video_error, Toast.LENGTH_LONG).show();
            destroyNow();
            return true;
        });
        video.setVideoURI(Session.VIDEO);
    }

    private void stopVideo() {
        video.stopPlayback();
    }

    private void fillScreen(int vw, int vh) {
        if (vw <= 0 || vh <= 0) return;
        int pw = root.getWidth();
        int ph = root.getHeight();
        if (pw <= 0 || ph <= 0) return;
        float s = Math.max(pw / (float) vw, ph / (float) vh);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.round(vw * s), Math.round(vh * s));
        lp.gravity = Gravity.CENTER;
        video.setLayoutParams(lp);
    }

    private void wipe() {
        wiped = true;
        ui.removeCallbacksAndMessages(null);
        stopCamera();
        stopVideo();
        for (int i = 0; i < comments.getChildCount(); i++) {
            comments.getChildAt(i).animate().cancel();
        }
        comments.removeAllViews();
        deck.clear();
        deckPos = 0;
        customPos = 0;
        viewers = START_VIEWERS;
        viewersText.setText("0");
        blackout.setVisibility(View.VISIBLE);
    }

    private void destroyNow() {
        wipe();
        Session.wipe();
        finishAffinity();
        finishAndRemoveTask();
    }

    private void pushComment() {
        String name;
        String line;

        if (!Session.COMMENTS.isEmpty()) {
            String raw = Session.COMMENTS.get(customPos % Session.COMMENTS.size());
            customPos++;
            int bar = raw.indexOf('|');
            if (bar > 0 && bar < raw.length() - 1) {
                name = raw.substring(0, bar).trim();
                line = raw.substring(bar + 1).trim();
            } else {
                name = NAMES[rnd.nextInt(NAMES.length)];
                line = raw;
            }
            if (name.isEmpty()) name = NAMES[rnd.nextInt(NAMES.length)];
            if (line.isEmpty()) line = raw;
        } else {
            if (deckPos >= deck.size()) {
                deck.clear();
                for (int i = 0; i < LINES.length; i++) deck.add(i);
                Collections.shuffle(deck, rnd);
                deckPos = 0;
            }
            line = LINES[deck.get(deckPos++)];
            name = NAMES[rnd.nextInt(NAMES.length)];
        }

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
