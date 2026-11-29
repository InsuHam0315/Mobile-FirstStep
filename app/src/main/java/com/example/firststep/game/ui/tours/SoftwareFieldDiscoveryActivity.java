package com.example.firststep.game.ui.tours;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.R;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.game.device.DiscoveryCamera;
import com.example.firststep.game.presentation.discovery.DiscoveryState.CameraStatus;

/** The map launches this internal screen after confirming arrival at Digital Information Hall. */
public final class SoftwareFieldDiscoveryActivity extends SessionActivity {
  private static final String ASKED = "camera_permission_requested";
  private static final String FALLBACK = "camera_free_selected";

  private FrameLayout previewHost;
  private ImageButton kangrin;
  private TextView statusText;
  private Button retry;
  private Button alternative;
  private TourShakeInput shake;
  private DiscoveryCamera camera;
  private CameraStatus status = CameraStatus.STARTING;
  private boolean requested;
  private boolean cameraFree;
  private boolean resumed;
  private boolean found;

  private final ActivityResultLauncher<String> permission = registerForActivityResult(
      new ActivityResultContracts.RequestPermission(), granted -> {
        if (resumed && !found && !cameraFree) restartCamera();
      });

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    requested = state != null && state.getBoolean(ASKED);
    cameraFree = state != null && state.getBoolean(FALLBACK);
    setContentView(R.layout.student_field_discovery);
    View root = findViewById(R.id.field_discovery_root);
    ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
          | WindowInsetsCompat.Type.displayCutout());
      v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
      return insets;
    });
    findViewById(R.id.field_discovery_frame).setClipToOutline(true);
    previewHost = findViewById(R.id.field_discovery_preview);
    kangrin = findViewById(R.id.field_discovery_kangrin);
    statusText = findViewById(R.id.field_discovery_hint);
    retry = findViewById(R.id.field_discovery_retry);
    alternative = findViewById(R.id.field_discovery_alternative);
    shake = new TourShakeInput(this, this::discover);
    kangrin.setOnClickListener(v -> discover());
    retry.setOnClickListener(v -> retryCamera());
    alternative.setOnClickListener(v -> {
      closeCamera();
      cameraFree = true;
      render(CameraStatus.FALLBACK);
    });
    findViewById(R.id.field_discovery_back).setOnClickListener(v -> finish());
  }

  @Override protected void onResume() {
    super.onResume();
    resumed = true;
    if (found || isFinishing()) return;
    if (cameraFree) render(CameraStatus.FALLBACK);
    else if (!hasPermission() && !requested) askPermission();
    else restartCamera();
  }

  @Override protected void onPause() {
    resumed = false;
    shake.stop();
    closeCamera();
    super.onPause();
  }

  @Override protected void onSaveInstanceState(Bundle out) {
    out.putBoolean(ASKED, requested);
    out.putBoolean(FALLBACK, cameraFree);
    super.onSaveInstanceState(out);
  }

  private boolean hasPermission() {
    return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
        == PackageManager.PERMISSION_GRANTED;
  }

  private void askPermission() {
    requested = true;
    render(CameraStatus.STARTING);
    permission.launch(Manifest.permission.CAMERA);
  }

  private void retryCamera() {
    if (hasPermission()) {
      restartCamera();
    } else if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
      askPermission();
    } else {
      try {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", getPackageName(), null)));
      } catch (ActivityNotFoundException unavailable) {
        render(CameraStatus.DENIED);
      }
    }
  }

  private void restartCamera() {
    closeCamera();
    if (!hasPermission()) {
      render(CameraStatus.DENIED);
      return;
    }
    PreviewView preview = new PreviewView(this);
    preview.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
    previewHost.addView(preview);
    camera = new DiscoveryCamera(this, this, preview, next -> {
      if (resumed && !found && !cameraFree) render(next);
    });
    camera.start();
  }

  private void closeCamera() {
    if (camera == null) return;
    camera.close();
    camera = null;
    previewHost.removeAllViews();
  }

  private void render(CameraStatus next) {
    status = next;
    boolean playable = next == CameraStatus.READY || next == CameraStatus.FALLBACK;
    boolean blocked = next == CameraStatus.DENIED || next == CameraStatus.ERROR
        || next == CameraStatus.UNAVAILABLE;
    kangrin.setVisibility(playable ? View.VISIBLE : View.GONE);
    retry.setVisibility(blocked ? View.VISIBLE : View.GONE);
    alternative.setVisibility(blocked ? View.VISIBLE : View.GONE);
    int hint;
    if (playable) {
      boolean motion = shake.start();
      if (next == CameraStatus.READY) {
        hint = motion ? R.string.field_find_camera : R.string.field_find_camera_touch;
      } else {
        hint = motion ? R.string.field_find_without_camera : R.string.field_find_without_camera_touch;
      }
    } else {
      shake.stop();
      if (next == CameraStatus.DENIED) {
        hint = R.string.field_camera_denied;
      } else if (blocked) {
        hint = R.string.field_camera_unavailable;
      } else {
        hint = R.string.field_camera_starting;
      }
    }
    retry.setText(next == CameraStatus.DENIED
        && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        ? R.string.field_camera_settings : R.string.field_camera_retry);
    statusText.setText(hint);
  }

  private void discover() {
    if (!resumed || found || (status != CameraStatus.READY && status != CameraStatus.FALLBACK)) return;
    found = true;
    shake.stop();
    closeCamera();
    startActivity(StudentTourActivity.fieldIntroductionIntent(this));
    finish();
  }
}
