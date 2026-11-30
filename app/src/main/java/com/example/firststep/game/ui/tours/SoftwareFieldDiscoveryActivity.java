package com.example.firststep.game.ui.tours;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.R;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.game.device.DiscoveryCamera;
import com.example.firststep.game.presentation.discovery.DiscoveryState.CameraStatus;

/** Search for Kangrin using the camera or manual controls at the current tour stop. */
public final class SoftwareFieldDiscoveryActivity extends SessionActivity {
  private static final String ASKED = "camera_permission_requested";
  private static final String FALLBACK = "camera_free_selected";

  private FrameLayout previewHost;
  private ImageButton kangrin;
  private TextView statusText;
  private Button retry;
  private Button alternative;
  private FieldLookInput lookInput;
  private FieldLookSearch search;
  private View manualControls;
  private boolean manual;
  private boolean sensorAvailable;
  private int insetLeft;
  private int insetRight;
  private int displayedHint;
  private static final String REMAINING = "look_remaining";
  private static final String MANUAL = "look_manual";
  private DiscoveryCamera camera;
  private CameraStatus status = CameraStatus.STARTING;
  private boolean requested;
  private boolean cameraFree;
  private boolean resumed;
  private boolean found;
  private boolean choseMode;
  private int hintLevel;
  private static final String LIBRARY = "com.example.firststep.discovery.HWANGRYONG_LIBRARY";
  private static final String LIBRARY_OWNER = "library.discovery.owner";
  private AuthPort encounterAuth;
  private String encounterOwner;
  private SoftwareFieldJourney journey;

  public static Intent libraryIntent(Context context, String uid) {
    return new Intent(context, SoftwareFieldDiscoveryActivity.class)
        .setAction(LIBRARY).putExtra(LIBRARY_OWNER, uid);
  }

  private static final String CAMERA_ENCOUNTER = "com.example.firststep.discovery.CAMERA_ENCOUNTER";
  private boolean cameraEncounter;

  public static Intent cameraIntent(Context context, String uid) {
    return new Intent(context, SoftwareFieldDiscoveryActivity.class)
        .setAction(CAMERA_ENCOUNTER).putExtra(LIBRARY_OWNER, uid);
  }

  private boolean currentOwner() {
    if (encounterAuth == null) return journey.isCurrent();
    return encounterOwner != null && !encounterOwner.isEmpty() && !encounterOwner.equalsIgnoreCase("guest")
        && !encounterOwner.equalsIgnoreCase("anonymous") && encounterOwner.equals(encounterAuth.currentUid());
  }
  private Runnable stopWatching;

  private final ActivityResultLauncher<String> permission = registerForActivityResult(
      new ActivityResultContracts.RequestPermission(), granted -> {
        if (resumed && !found && !cameraFree) restartCamera();
      });

  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    cameraEncounter = CAMERA_ENCOUNTER.equals(getIntent().getAction());
    if (cameraEncounter || LIBRARY.equals(getIntent().getAction())) {
      encounterAuth = H07VariantFactory.create(getApplicationContext()).auth();
      encounterOwner = getIntent().getStringExtra(LIBRARY_OWNER);
    } else {
      journey = SoftwareFieldJourney.bind(this, getIntent());
    }
    choseMode = cameraEncounter || state != null && state.getBoolean("look_mode_chosen");
    hintLevel = Math.max(journey == null ? 0 : journey.hintLevel(SoftwareFieldJourney.Stage.ARRIVED),
        state == null ? 0 : state.getInt("look_hint_level"));
    requested = state != null && state.getBoolean(ASKED);
    cameraFree = state != null && state.getBoolean(FALLBACK);
    WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
    setContentView(R.layout.student_field_discovery);
    if (encounterAuth != null) {
      ImageView photo = findViewById(R.id.field_arrival_photo);
      photo.setImageResource(R.drawable.campus_photo_hwangryong_library);
    }
    search = state != null && state.containsKey(REMAINING)
        ? new FieldLookSearch(state.getFloat(REMAINING)) : FieldLookSearch.newVisit();
    manual = state != null && state.getBoolean(MANUAL);
    View root = findViewById(R.id.field_discovery_root);
    ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
          | WindowInsetsCompat.Type.displayCutout());
      insetLeft = bars.left;
      insetRight = bars.right;
      findViewById(R.id.field_look_header).setPadding(bars.left + dp(16), bars.top + dp(8), bars.right + dp(16), dp(8));
      findViewById(R.id.field_look_footer).setPadding(bars.left + dp(16), dp(12), bars.right + dp(16), bars.bottom + dp(8));
      return insets;
    });
    previewHost = findViewById(R.id.field_discovery_preview);
    kangrin = findViewById(R.id.field_discovery_kangrin);
    statusText = findViewById(R.id.field_discovery_hint);
    retry = findViewById(R.id.field_discovery_retry);
    alternative = findViewById(R.id.field_discovery_alternative);
    manualControls = findViewById(R.id.field_look_controls);
    lookInput = new FieldLookInput(this, heading -> {
      if (!manual && resumed && playable()) {
        search.observe(heading);
        updateTarget();
      }
    });
    findViewById(R.id.field_look_manual).setOnClickListener(v -> {
      manual = true;
      lookInput.stop();
      render(status);
    });
    findViewById(R.id.field_look_sensor).setOnClickListener(v -> {
      search = new FieldLookSearch(search.remainingDegrees());
      manual = false;
      render(status);
    });
    findViewById(R.id.field_look_left).setOnClickListener(v -> { search.step(-15f); updateTarget(); });
    findViewById(R.id.field_look_right).setOnClickListener(v -> { search.step(15f); updateTarget(); });
    previewHost.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    kangrin.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> {
      if (r - l != oright - ol || b - t != ob - ot) updateTarget();
    });
    findViewById(R.id.field_look_header).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    findViewById(R.id.field_look_footer).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    kangrin.setOnClickListener(v -> discover());
    findViewById(R.id.field_more_hint).setOnClickListener(v -> {
      hintLevel = Math.min(2, hintLevel + 1);
      if (journey != null) journey.rememberHint(SoftwareFieldJourney.Stage.ARRIVED, hintLevel);
      updateTarget();
    });
    retry.setOnClickListener(v -> {
      if (!currentOwner()) { finish(); return; }
      if (choseMode) { retryCamera(); return; }
      choseMode = true;
      if (hasPermission()) restartCamera();
      else askPermission();
    });
    alternative.setOnClickListener(v -> {
      if (!currentOwner()) { finish(); return; }
      choseMode = true;
      closeCamera();
      cameraFree = true;
      render(CameraStatus.FALLBACK);
    });
    findViewById(R.id.field_discovery_back).setOnClickListener(v -> finish());
  }

  @Override protected void onResume() {
    super.onResume();
    resumed = true;
    if (encounterAuth == null) {
      stopWatching = journey.watchOwner(this::finish);
    } else {
      AuthPort.Subscription subscription = encounterAuth.observe(uid -> {
        if (!currentOwner()) finish();
      });
      stopWatching = subscription::cancel;
    }
    if (!currentOwner()) { finish(); return; }
    if (found || isFinishing()) return;
    if (!choseMode) { render(CameraStatus.STARTING); return; }
    if (cameraFree) render(CameraStatus.FALLBACK);
    else if (!hasPermission() && !requested) askPermission();
    else restartCamera();
  }

  @Override protected void onPause() {
    resumed = false;
    if (stopWatching != null) { stopWatching.run(); stopWatching = null; }
    lookInput.stop();
    search = new FieldLookSearch(search.remainingDegrees());
    closeCamera();
    super.onPause();
  }

  @Override protected void onSaveInstanceState(Bundle out) {
    out.putBoolean("look_mode_chosen", choseMode);
    out.putInt("look_hint_level", hintLevel);
    out.putBoolean(ASKED, requested);
    out.putBoolean(FALLBACK, cameraFree);
    out.putFloat(REMAINING, search.remainingDegrees());
    out.putBoolean(MANUAL, manual);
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
    render(CameraStatus.STARTING);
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
    findViewById(R.id.field_arrival_photo).setVisibility(choseMode ? View.GONE : View.VISIBLE);
    ((TextView) findViewById(R.id.field_discovery_title)).setText(
        choseMode ? R.string.field_discovery_title : encounterAuth != null
            ? R.string.library_discovery_title : R.string.field_arrival_title);
    boolean playable = next == CameraStatus.READY || next == CameraStatus.FALLBACK;
    boolean blocked = next == CameraStatus.DENIED || next == CameraStatus.ERROR
        || next == CameraStatus.UNAVAILABLE;
    retry.setVisibility((!choseMode || blocked) ? View.VISIBLE : View.GONE);
    alternative.setVisibility(!cameraEncounter && (!choseMode || blocked) ? View.VISIBLE : View.GONE);
    if (playable && resumed) {
      sensorAvailable = lookInput.start();
      if (!sensorAvailable) manual = true;
      if (manual) lookInput.stop();
    } else {
      lookInput.stop();
    }
    findViewById(R.id.field_look_manual).setVisibility(playable && !manual ? View.VISIBLE : View.GONE);
    manualControls.setVisibility(playable && manual ? View.VISIBLE : View.GONE);
    findViewById(R.id.field_look_sensor).setVisibility(playable && manual && sensorAvailable
        ? View.VISIBLE : View.GONE);
    updateTarget();
    retry.setText(next == CameraStatus.DENIED
        && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        ? R.string.field_camera_settings : R.string.field_camera_retry);
    if (!choseMode) retry.setText(R.string.field_arrival_camera);
    updateHint();
  }

  private boolean playable() {
    return status == CameraStatus.READY || status == CameraStatus.FALLBACK;
  }

  private int dp(int value) {
    return Math.round(value * getResources().getDisplayMetrics().density);
  }

  private void updateHint() {
    int hint;
    if (!choseMode) hint = R.string.field_arrival_choice;
    else if (playable()) {
      if (search.isVisible()) hint = R.string.field_look_found;
      else if (hintLevel >= 2) hint = search.remainingDegrees() < 0
          ? R.string.field_hint_turn_left : R.string.field_hint_turn_right;
      else if (hintLevel == 1) hint = search.remainingDegrees() < 0
          ? R.string.field_hint_left : R.string.field_hint_right;
      else if (manual) hint = R.string.field_look_manual_hint;
      else hint = status == CameraStatus.FALLBACK ? R.string.field_look_fallback : R.string.field_look_hint;
    } else if (status == CameraStatus.DENIED) hint = R.string.field_camera_denied;
    else if (status == CameraStatus.ERROR || status == CameraStatus.UNAVAILABLE) hint = R.string.field_camera_unavailable;
    else hint = R.string.field_camera_starting;
    if (hint != displayedHint) {
      displayedHint = hint;
      statusText.setText(hint);
    }
  }

  private void updateTarget() {
    if (kangrin == null || search == null) return;
    boolean visible = resumed && playable() && search.isVisible();
    kangrin.setVisibility(visible ? View.VISIBLE : View.GONE);
    Button hintButton = findViewById(R.id.field_more_hint);
    hintButton.setVisibility(playable() && !visible && hintLevel < 2 ? View.VISIBLE : View.GONE);
    String hintLabel = getString(hintLevel == 0 ? R.string.field_more_hint : R.string.field_next_hint);
    if (!hintLabel.contentEquals(hintButton.getText())) hintButton.setText(hintLabel);
    updateHint();
    if (visible && previewHost.getWidth() > 0) {
      int width = kangrin.getWidth() > 0 ? kangrin.getWidth() : kangrin.getLayoutParams().width;
      int height = kangrin.getHeight() > 0 ? kangrin.getHeight() : kangrin.getLayoutParams().height;
      float available = Math.max(0, previewHost.getWidth() - insetLeft - insetRight - width);
      kangrin.setX(insetLeft + available * Math.max(0f, Math.min(1f, search.horizontalFraction())));
      View header = findViewById(R.id.field_look_header);
      View footer = findViewById(R.id.field_look_footer);
      float top = header.getBottom();
      float bottom = footer.getTop();
      kangrin.setY(Math.max(top, top + (bottom - top - height) / 2f));
    }
  }

  private void discover() {
    if (!resumed || found || !playable() || !search.isVisible()) return;
    if (!currentOwner()) { finish(); return; }
    found = true;
    kangrin.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    lookInput.stop();
    closeCamera();
    if (cameraEncounter) {
      new com.example.firststep.game.tours.CampusJourneyStore(this, encounterOwner).collectCameraStamp();
      android.widget.Toast.makeText(this, R.string.camera_stamp_collected, android.widget.Toast.LENGTH_SHORT).show();
      startActivity(StudentTourActivity.intent(this));
    } else if (encounterAuth != null) {
      setResult(RESULT_OK);
    } else {
      journey.reached(SoftwareFieldJourney.Stage.INTRODUCTION);
      startActivity(StudentTourActivity.fieldIntroductionIntent(this));
    }
    finish();
  }
}
