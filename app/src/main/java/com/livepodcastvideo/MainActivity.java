package com.livepodcastvideo;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

public final class MainActivity extends AppCompatActivity {

    private ActivityResultLauncher<String> cameraPermission;
    private ActivityResultLauncher<PickVisualMediaRequest> pickVideo;
    private TextView status;
    private TextView clear;
    private EditText input;
    private AlertDialog dialog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        clear = findViewById(R.id.btnClear);
        Button go = findViewById(R.id.btnGo);
        Button comments = findViewById(R.id.btnComments);
        Button video = findViewById(R.id.btnVideo);

        cameraPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) {
                        openLive();
                    } else {
                        Toast.makeText(this, R.string.camera_needed, Toast.LENGTH_LONG).show();
                    }
                });

        // System picker: no storage permission, temporary in-memory URI grant only.
        pickVideo = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri != null) {
                Session.VIDEO = uri;
                refresh();
                Toast.makeText(this, R.string.video_ready, Toast.LENGTH_SHORT).show();
            }
        });

        go.setOnClickListener(v -> startFlow());
        comments.setOnClickListener(v -> openCommentsDialog());
        video.setOnClickListener(v -> pickVideo.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.VideoOnly.INSTANCE)
                .build()));
        clear.setOnClickListener(v -> {
            Session.wipe();
            refresh();
        });

        refresh();
        if (Session.DIALOG_OPEN) openCommentsDialog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    protected void onDestroy() {
        if (dialog != null && dialog.isShowing()) {
            Session.DRAFT = input.getText().toString();
            Session.DIALOG_OPEN = isChangingConfigurations();
            dialog.dismiss();
        }
        if (!isChangingConfigurations()) Session.wipe();
        super.onDestroy();
    }

    private void startFlow() {
        if (Session.VIDEO != null) {
            openLive();
            return;
        }
        if (!getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)) {
            Toast.makeText(this, R.string.no_front_camera, Toast.LENGTH_LONG).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            openLive();
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA);
        }
    }

    private void openLive() {
        startActivity(new Intent(this, LiveActivity.class));
    }

    private void openCommentsDialog() {
        input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE ? 4 : 7);
        input.setMaxLines(12);
        input.setHint(R.string.comments_hint);
        input.setTextSize(14f);
        input.setBackgroundResource(R.drawable.bg_input);
        int p = dp(14);
        input.setPadding(p, p, p, p);

        String prefill = Session.DRAFT;
        if (prefill == null) {
            StringBuilder sb = new StringBuilder();
            for (String s : Session.COMMENTS) sb.append(s).append('\n');
            prefill = sb.toString();
        }
        input.setText(prefill);
        input.setSelection(input.getText().length());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int m = dp(20);
        box.setPadding(m, dp(8), m, 0);
        box.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.comments_title)
                .setView(box)
                .setPositiveButton(R.string.use_these, (d, w) -> {
                    Session.COMMENTS.clear();
                    for (String line : input.getText().toString().split("\n")) {
                        String t = line.trim();
                        if (!t.isEmpty()) Session.COMMENTS.add(t);
                    }
                    refresh();
                    Toast.makeText(this, Session.COMMENTS.size() + " comments loaded",
                            Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton(R.string.use_default, (d, w) -> {
                    Session.COMMENTS.clear();
                    refresh();
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (!isChangingConfigurations()) {
                Session.DIALOG_OPEN = false;
                Session.DRAFT = null;
            }
            dialog = null;
        });
        Session.DIALOG_OPEN = true;
        dialog.show();
    }

    private void refresh() {
        String src = getString(Session.VIDEO != null ? R.string.mode_video : R.string.mode_camera);
        String c = Session.COMMENTS.isEmpty()
                ? getString(R.string.comments_default)
                : Session.COMMENTS.size() + " " + getString(R.string.comments_custom);
        status.setText(src + "  ·  " + c);
        clear.setVisibility(Session.VIDEO == null && Session.COMMENTS.isEmpty()
                ? View.GONE : View.VISIBLE);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
