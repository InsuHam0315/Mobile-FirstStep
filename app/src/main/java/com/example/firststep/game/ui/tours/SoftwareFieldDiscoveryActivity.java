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
import android.view.animation.OvershootInterpolator;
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
import com.example.firststep.BuildConfig;
import com.example.firststep.R;
import com.example.firststep.game.auth.AuthPort;
import com.example.firststep.game.composition.identity.H07VariantFactory;
import com.example.firststep.game.composition.identity.SessionActivity;
import com.example.firststep.game.device.DiscoveryCamera;
import com.example.firststep.game.presentation.discovery.DiscoveryState.CameraStatus;
import com.example.firststep.game.speech.IntroSpeech;

/** Call Kangrin by shaking the phone or covering the light sensor, then tap Kangrin at the tour stop. */
public final class SoftwareFieldDiscoveryActivity extends SessionActivity {
  private static final String ASKED = "camera_permission_requested";
  private static final String FALLBACK = "camera_free_selected";

  private FrameLayout previewHost;
  private ImageButton kangrin;
  private TextView statusText;
  private Button retry;
  private Button alternative;
  private FieldSummonInput summonInput;
  private View manualSummon;
  private boolean summoned;
  private boolean sensorAvailable = true;
  private int insetLeft;
  private int insetRight;
  private int displayedHint;
  private static final String SUMMONED = "kangrin_summoned";
  private static final String DIALOGUE_LINE = "dialogue_line";
  private View dialogue;
  private TextView dialogueText;
  private TextView dialogueStatus;
  private Button dialogueNext;
  private String[] lines;
  private int line = -1;
  private boolean leaving;
  private IntroSpeech speech;
  private DiscoveryCamera camera;
  private CameraStatus status = CameraStatus.STARTING;
  private boolean requested;
  private boolean cameraFree;
  private boolean resumed;
  private boolean found;
  private boolean choseMode;
  private int hintLevel;
  private static final String LIBRARY = "com.example.firststep.discovery.HWANGRYONG_LIBRARY";
  // Debug-only emulator entry: skips the GPS gate and records no progress, arrival or result.
  private static final String PREVIEW = "com.example.firststep.debug.KANGRIN_PREVIEW";
  private boolean preview;
  private boolean previewLibrary;
  private boolean libraryVisit;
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
    if (preview) return true;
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
    preview = BuildConfig.DEBUG && PREVIEW.equals(getIntent().getAction());
    previewLibrary = preview && getIntent().getBooleanExtra("library", false);
    cameraEncounter = CAMERA_ENCOUNTER.equals(getIntent().getAction());
    libraryVisit = LIBRARY.equals(getIntent().getAction()) || previewLibrary;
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
    dialogue = findViewById(R.id.field_dialogue);
    if (libraryVisit) {
      ImageView photo = findViewById(R.id.field_arrival_photo);
      photo.setImageResource(R.drawable.campus_photo_hwangryong_library);
    }
    summoned = state != null && state.getBoolean(SUMMONED);
    line = state == null ? -1 : state.getInt(DIALOGUE_LINE, -1);
    found = line >= 0;
    View root = findViewById(R.id.field_discovery_root);
    ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
          | WindowInsetsCompat.Type.displayCutout());
      insetLeft = bars.left;
      insetRight = bars.right;
      findViewById(R.id.field_look_header).setPadding(bars.left + dp(16), bars.top + dp(8), bars.right + dp(16), dp(8));
      findViewById(R.id.field_look_footer).setPadding(bars.left + dp(16), dp(12), bars.right + dp(16), bars.bottom + dp(8));
      dialogue.setPadding(bars.left + dp(12), bars.top, bars.right + dp(12), bars.bottom + dp(12));
      return insets;
    });
    previewHost = findViewById(R.id.field_discovery_preview);
    kangrin = findViewById(R.id.field_discovery_kangrin);
    statusText = findViewById(R.id.field_discovery_hint);
    retry = findViewById(R.id.field_discovery_retry);
    alternative = findViewById(R.id.field_discovery_alternative);
    manualSummon = findViewById(R.id.field_look_manual);
    summonInput = new FieldSummonInput(this, this::summon);
    manualSummon.setOnClickListener(v -> summon());
    previewHost.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    kangrin.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> {
      if (r - l != oright - ol || b - t != ob - ot) updateTarget();
    });
    findViewById(R.id.field_look_header).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    findViewById(R.id.field_look_footer).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, oright, ob) -> updateTarget());
    kangrin.setOnClickListener(v -> discover());
    findViewById(R.id.field_more_hint).setOnClickListener(v -> {
      hintLevel = Math.min(2, hintLevel + 1);
      if (journey != null && !preview) journey.rememberHint(SoftwareFieldJourney.Stage.ARRIVED, hintLevel);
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
    dialogueText = findViewById(R.id.field_dialogue_text);
    dialogueStatus = findViewById(R.id.field_dialogue_status);
    dialogueNext = findViewById(R.id.field_dialogue_next);
    lines = getResources().getStringArray(libraryVisit ? R.array.field_dialogue_library
        : cameraEncounter ? R.array.field_dialogue_camera : R.array.field_dialogue_software);
    if (line >= lines.length) line = lines.length - 1;
    speech = new IntroSpeech(this, null, message -> {
      dialogueStatus.setText(message);
      dialogueStatus.setVisibility(View.VISIBLE);
    });
    dialogueNext.setOnClickListener(v -> advance());
    findViewById(R.id.field_dialogue_box).setOnClickListener(v -> advance());
    findViewById(R.id.field_dialogue_replay).setOnClickListener(v -> speech.speak(lines[line]));
    findViewById(R.id.field_dialogue_skip).setOnClickListener(v -> leave());
    if (found) showDialogue(false);
  }

  @Override protected void onDestroy() {
    speech.close();
    super.onDestroy();
  }

  @Override protected void onResume() {
    super.onResume();
    resumed = true;
    if (preview) {
      stopWatching = null;
    } else if (encounterAuth == null) {
      stopWatching = journey.watchOwner(this::finish);
    } else {
      AuthPort.Subscription subscription = encounterAuth.observe(uid -> {
        if (!currentOwner()) finish();
      });
      stopWatching = subscription::cancel;
    }
    if (!currentOwner()) { finish(); return; }
    if (found) { showDialogue(false); return; }
    if (isFinishing()) return;
    if (!choseMode) { render(CameraStatus.STARTING); return; }
    if (cameraFree) render(CameraStatus.FALLBACK);
    else if (!hasPermission() && !requested) askPermission();
    else restartCamera();
  }

  @Override protected void onPause() {
    resumed = false;
    if (stopWatching != null) { stopWatching.run(); stopWatching = null; }
    summonInput.stop();
    speech.stop();
    closeCamera();
    super.onPause();
  }

  @Override protected void onSaveInstanceState(Bundle out) {
    out.putBoolean("look_mode_chosen", choseMode);
    out.putInt("look_hint_level", hintLevel);
    out.putBoolean(ASKED, requested);
    out.putBoolean(FALLBACK, cameraFree);
    out.putBoolean(SUMMONED, summoned);
    out.putInt(DIALOGUE_LINE, found ? line : -1);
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
        choseMode ? R.string.field_discovery_title : libraryVisit
            ? R.string.library_discovery_title : R.string.field_arrival_title);
    boolean playable = next == CameraStatus.READY || next == CameraStatus.FALLBACK;
    boolean blocked = next == CameraStatus.DENIED || next == CameraStatus.ERROR
        || next == CameraStatus.UNAVAILABLE;
    retry.setVisibility((!choseMode || blocked) ? View.VISIBLE : View.GONE);
    alternative.setVisibility(!cameraEncounter && (!choseMode || blocked) ? View.VISIBLE : View.GONE);
    if (playable && resumed && !summoned) {
      sensorAvailable = summonInput.start();
    } else {
      summonInput.stop();
    }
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
      if (summoned) hint = R.string.field_look_found;
      else if (!sensorAvailable) hint = R.string.field_summon_manual_hint;
      else if (hintLevel >= 2) hint = R.string.field_summon_hint_cover;
      else if (hintLevel == 1) hint = R.string.field_summon_hint_shake;
      else hint = status == CameraStatus.FALLBACK ? R.string.field_summon_fallback : R.string.field_summon_hint;
    } else if (status == CameraStatus.DENIED) hint = R.string.field_camera_denied;
    else if (status == CameraStatus.ERROR || status == CameraStatus.UNAVAILABLE) hint = R.string.field_camera_unavailable;
    else hint = R.string.field_camera_starting;
    if (hint != displayedHint) {
      displayedHint = hint;
      statusText.setText(hint);
    }
  }

  private void updateTarget() {
    if (kangrin == null || summonInput == null) return;
    boolean visible = resumed && playable() && summoned && !found;
    kangrin.setVisibility(visible ? View.VISIBLE : View.GONE);
    manualSummon.setVisibility(playable() && !summoned && (!sensorAvailable || hintLevel >= 1)
        ? View.VISIBLE : View.GONE);
    Button hintButton = findViewById(R.id.field_more_hint);
    hintButton.setVisibility(playable() && !visible && !found && sensorAvailable && hintLevel < 2
        ? View.VISIBLE : View.GONE);
    String hintLabel = getString(hintLevel == 0 ? R.string.field_more_hint : R.string.field_next_hint);
    if (!hintLabel.contentEquals(hintButton.getText())) hintButton.setText(hintLabel);
    updateHint();
    if (visible && previewHost.getWidth() > 0) {
      int width = kangrin.getWidth() > 0 ? kangrin.getWidth() : kangrin.getLayoutParams().width;
      int height = kangrin.getHeight() > 0 ? kangrin.getHeight() : kangrin.getLayoutParams().height;
      float available = Math.max(0, previewHost.getWidth() - insetLeft - insetRight - width);
      kangrin.setX(insetLeft + available / 2f);
      View header = findViewById(R.id.field_look_header);
      View footer = findViewById(R.id.field_look_footer);
      float top = header.getBottom();
      float bottom = footer.getTop();
      kangrin.setY(Math.max(top, top + (bottom - top - height) / 2f));
    }
  }

  private void summon() {
    if (!resumed || found || summoned || !playable()) return;
    summoned = true;
    summonInput.stop();
    updateTarget();
    kangrin.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    kangrin.setScaleX(0.2f);
    kangrin.setScaleY(0.2f);
    kangrin.setAlpha(0f);
    kangrin.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(320)
        .setInterpolator(new OvershootInterpolator()).start();
  }

  private void discover() {
    if (!resumed || found || !playable() || !summoned) return;
    if (!currentOwner()) { finish(); return; }
    found = true;
    kangrin.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    summonInput.stop();
    line = 0;
    showDialogue(true);
    View character = findViewById(R.id.field_dialogue_kangrin);
    character.setTranslationX(-dp(160));
    character.animate().translationX(0f).setDuration(380)
        .setInterpolator(new OvershootInterpolator(0.8f)).start();
  }

  /** Kangrin introduces the building in a dialogue box over the live view, read aloud when speech is available. */
  private void showDialogue(boolean speak) {
    kangrin.setVisibility(View.GONE);
    findViewById(R.id.field_look_header).setVisibility(View.GONE);
    findViewById(R.id.field_look_footer).setVisibility(View.GONE);
    if (camera == null) findViewById(R.id.field_arrival_photo).setVisibility(View.VISIBLE);
    dialogue.setVisibility(View.VISIBLE);
    dialogueText.setText(lines[line]);
    dialogueNext.setText(line == lines.length - 1 ? R.string.field_dialogue_continue : R.string.field_dialogue_next);
    dialogueStatus.setVisibility(View.GONE);
    if (speak) speech.speak(lines[line]);
  }

  private void advance() {
    if (!found || leaving) return;
    if (line < lines.length - 1) {
      line++;
      showDialogue(true);
    } else {
      leave();
    }
  }

  private void leave() {
    if (!found || leaving) return;
    if (!currentOwner()) { finish(); return; }
    leaving = true;
    speech.stop();
    closeCamera();
    if (preview) {
      finish();
      return;
    }
    if (cameraEncounter) {
      new com.example.firststep.game.tours.CampusJourneyStore(this, encounterOwner).collectCameraStamp();
      android.widget.Toast.makeText(this, R.string.camera_stamp_collected, android.widget.Toast.LENGTH_SHORT).show();
      startActivity(StudentTourActivity.softwareQuizIntent(this));
    } else if (encounterAuth != null) {
      setResult(RESULT_OK);
    } else {
      journey.reached(SoftwareFieldJourney.Stage.INTRODUCTION);
      startActivity(StudentTourActivity.fieldIntroductionIntent(this));
    }
    finish();
  }
}
