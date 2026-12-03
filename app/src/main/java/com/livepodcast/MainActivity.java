package com.livepodcast;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

/** Single centered "Go Live" button. Nothing is stored, ever. */
public final class MainActivity extends AppCompatActivity {

    private ActivityResultLauncher<String> cameraPermission;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        cameraPermission = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(), granted -> {
                    if (granted) {
                        openLive();
                    } else {
                        Toast.makeText(this, R.string.camera_needed, Toast.LENGTH_LONG).show();
                    }
                });

        Button go = findViewById(R.id.btnGo);
        go.setOnClickListener(v -> {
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
        });
    }

    private void openLive() {
        startActivity(new Intent(this, LiveActivity.class));
    }
}
