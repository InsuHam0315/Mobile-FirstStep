package com.example.firststep.game.ui.tours;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;
import com.example.firststep.R;
import com.google.android.material.button.MaterialButton;

/** Loads media from the official department board only after its play control is pressed. */
final class StudentTourVideoPlayer {
  private final Activity activity;
  private final LinearLayout container;
  private final StudentTourOffice office;
  private final Runnable openOriginal;
  private final MaterialButton play;
  private VideoView video;
  private MediaController controls;
  private FrameLayout frame;
  private TextView status;
  private int offset;
  private boolean playRequested;
  private final Runnable loadTimeout = this::showOriginalPageOption;

  StudentTourVideoPlayer(Activity activity, LinearLayout container, StudentTourOffice office,
      int offset, Runnable openOriginal) {
    this.activity = activity;
    this.container = container;
    this.office = office;
    this.offset = offset;
    this.openOriginal = openOriginal;
    play = (MaterialButton) activity.getLayoutInflater().inflate(R.layout.student_story_link, container, false);
    play.setText(office.videoLabel);
    play.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    play.setIconResource(R.drawable.game_guide_icon_play);
    play.setIconTint(android.content.res.ColorStateList.valueOf(0xffffd481));
    play.setTextColor(0xffdae5ff);
    play.setMinHeight(dp(48));
    play.setOnClickListener(ignored -> load());
    container.addView(play);
  }

  private void load() {
    if (video != null) return;
    play.setVisibility(View.GONE);
    status = new TextView(activity);
    status.setTextColor(Color.WHITE);
    status.setText(R.string.story_video_load);
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    container.addView(status);
    frame = new FrameLayout(activity);
    frame.setBackgroundColor(Color.BLACK);
    int width = Math.max(container.getWidth(), dp(240));
    container.addView(frame, new LinearLayout.LayoutParams(-1, width * 9 / 16));
    VideoView player = new VideoView(activity);
    video = player;
    frame.addView(player, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    controls = new MediaController(activity);
    player.setMediaController(controls);
    controls.setAnchorView(player);
    playRequested = true;
    player.setOnPreparedListener(ignored -> {
      if (video != player) return;
      container.removeCallbacks(loadTimeout);
      status.setVisibility(View.GONE);
      if (offset > 0) player.seekTo(offset);
      if (playRequested) player.start();
    });
    player.setOnCompletionListener(ignored -> {
      offset = 0;
      resetPlayer();
      container.removeView(status);
      play.setVisibility(View.VISIBLE);
    });
    player.setOnErrorListener((ignored, what, extra) -> {
      if (video == player) showOriginalPageOption();
      return true;
    });
    player.setVideoURI(Uri.parse(office.videoStream));
    container.postDelayed(loadTimeout, 30_000L);
  }

  private void showOriginalPageOption() {
    if (video == null) return;
    resetPlayer();
    status.setText(R.string.story_video_error);
    status.setVisibility(View.VISIBLE);
    play.setText(R.string.story_video_original);
    play.setOnClickListener(view -> openOriginal.run());
    play.setVisibility(View.VISIBLE);
  }

  int position() {
    return video == null || video.getCurrentPosition() <= 0 ? offset : video.getCurrentPosition();
  }

  void pause() {
    playRequested = false;
    if (video != null) {
      offset = position();
      video.pause();
      if (controls != null) controls.hide();
    }
  }

  void release() {
    resetPlayer();
  }

  private void resetPlayer() {
    container.removeCallbacks(loadTimeout);
    if (video == null) return;
    VideoView previous = video;
    video = null;
    controls.hide();
    previous.setOnPreparedListener(null);
    previous.setOnCompletionListener(null);
    previous.setOnErrorListener(null);
    previous.stopPlayback();
    container.removeView(frame);
    controls = null;
  }

  private int dp(int value) {
    return Math.round(value * activity.getResources().getDisplayMetrics().density);
  }
}
