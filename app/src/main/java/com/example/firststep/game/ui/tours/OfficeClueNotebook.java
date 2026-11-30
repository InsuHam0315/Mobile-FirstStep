package com.example.firststep.game.ui.tours;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import com.example.firststep.R;

/** A local deduction aid. Only the separate plaque entry verifies the field visit. */
final class OfficeClueNotebook {
  private boolean open;
  private int stage;
  private boolean wrong;

  OfficeClueNotebook(Bundle saved) {
    if (saved == null) return;
    open = saved.getBoolean("office.notebook.open");
    stage = saved.getInt("office.notebook.stage");
    wrong = saved.getBoolean("office.notebook.wrong");
  }

  void save(Bundle state) {
    state.putBoolean("office.notebook.open", open);
    state.putInt("office.notebook.stage", stage);
    state.putBoolean("office.notebook.wrong", wrong);
  }

  void bind(View root) {
    root.findViewById(R.id.office_notes_toggle).setOnClickListener(v -> {
      open = !open;
      render(root);
    });
    root.findViewById(R.id.office_notes_option_a).setOnClickListener(v -> choose(root, stage == 1));
    root.findViewById(R.id.office_notes_option_b).setOnClickListener(v -> choose(root, stage == 0));
    render(root);
  }

  private void choose(View root, boolean right) {
    if (!open || stage >= 2) return;
    wrong = !right;
    if (right) stage++;
    render(root);
  }

  private void render(View root) {
    ((Button) root.findViewById(R.id.office_notes_toggle)).setText(
        open ? R.string.office_notes_close : R.string.office_notes_open);
    root.findViewById(R.id.office_notes_page).setVisibility(open ? View.VISIBLE : View.GONE);
    TextView question = root.findViewById(R.id.office_notes_question);
    question.setText(stage == 0 ? R.string.office_notes_building
        : stage == 1 ? R.string.office_notes_floor : R.string.office_notes_plaque);
    Button first = root.findViewById(R.id.office_notes_option_a);
    Button second = root.findViewById(R.id.office_notes_option_b);
    first.setVisibility(stage < 2 ? View.VISIBLE : View.GONE);
    second.setVisibility(stage < 2 ? View.VISIBLE : View.GONE);
    first.setText(stage == 0 ? R.string.office_notes_humanities : R.string.office_notes_first);
    second.setText(stage == 0 ? R.string.office_notes_digital : R.string.office_notes_second);
    TextView feedback = root.findViewById(R.id.office_notes_feedback);
    feedback.setVisibility(wrong ? View.VISIBLE : View.GONE);
    feedback.setText(stage == 0 ? R.string.office_notes_wrong_building : R.string.office_notes_wrong_floor);
  }
}
