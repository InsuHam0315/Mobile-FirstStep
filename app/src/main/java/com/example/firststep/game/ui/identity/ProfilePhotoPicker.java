package com.example.firststep.game.ui.identity;

import android.app.AlertDialog;
import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Build;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.firststep.R;
import com.example.firststep.game.composition.identity.ProfilePhotoStore;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

/** Owns the system picker and observes only the visible account's thumbnail. */
final class ProfilePhotoPicker {
  private final IdentityActivity activity;
  private final ProfilePhotoStore store;
  private final Supplier<String> currentUid;
  private final ExecutorService worker;
  private final ImageButton avatar;
  private final ActivityResultLauncher<String> picker;
  private String observedUid, pickerUid;
  private Runnable stop;
  private boolean hasPhoto;

  ProfilePhotoPicker(IdentityActivity activity, ProfilePhotoStore store, Supplier<String> currentUid,
      ExecutorService worker, String previousPickerUid) {
    this.activity = activity;
    this.store = store;
    this.currentUid = currentUid;
    this.worker = worker;
    this.pickerUid = previousPickerUid;
    avatar = activity.findViewById(R.id.my_photo);
    picker = activity.registerForActivityResult(new ActivityResultContracts.GetContent(), this::picked);
    avatar.setOnClickListener(v -> choose());
  }

  String pendingUid() { return pickerUid; }

  void bind(String uid) {
    if (Objects.equals(uid, observedUid)) return;
    if (stop != null) stop.run();
    stop = null;
    observedUid = uid;
    display(null);
    avatar.setEnabled(store != null && uid != null);
    if (store != null && uid != null) stop = store.observe(uid, bytes -> {
      if (uid.equals(observedUid)) display(bytes);
    }, () -> { if (uid.equals(observedUid)) notifyError(); });
  }

  private void display(byte[] jpeg) {
    Bitmap photo = null;
    if (jpeg != null && jpeg.length <= ProfilePhotoStore.MAX_BYTES) {
      BitmapFactory.Options bounds = new BitmapFactory.Options();
      bounds.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, bounds);
      if (bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 256 && bounds.outHeight <= 256)
        photo = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
    }
    hasPhoto = photo != null;
    if (hasPhoto) avatar.setImageBitmap(photo);
    else avatar.setImageResource(R.drawable.my_profile_avatar);
  }

  private void choose() {
    String owner = observedUid;
    if (owner == null || !owner.equals(currentUid.get())) return;
    String[] actions = hasPhoto ? new String[]{activity.getString(R.string.photo_change), activity.getString(R.string.photo_delete)} : new String[]{activity.getString(R.string.photo_pick)};
    new AlertDialog.Builder(activity).setTitle(R.string.photo_title).setItems(actions, (dialog, which) -> {
      if (!owner.equals(currentUid.get())) return;
      if (which == 0) {
        pickerUid = owner;
        picker.launch("image/*");
      } else {
        new AlertDialog.Builder(activity).setMessage(R.string.photo_delete_confirm)
            .setNegativeButton(R.string.photo_cancel, null).setPositiveButton(R.string.photo_delete_short, (d, w) -> save(owner, null)).show();
      }
    }).show();
  }

  private void picked(Uri uri) {
    String owner = pickerUid;
    pickerUid = null;
    if (uri == null || owner == null) return;
    worker.execute(() -> {
      try {
        byte[] image = thumbnail(activity.getContentResolver(), uri);
        activity.runOnUiThread(() -> save(owner, image));
      } catch (IOException | RuntimeException invalid) {
        activity.runOnUiThread(() -> { if (owner.equals(currentUid.get())) notifyError(); });
      }
    });
  }

  private void save(String owner, byte[] image) {
    if (activity.isDestroyed() || store == null || !owner.equals(currentUid.get())) return;
    store.save(owner, image).addOnFailureListener(error -> {
      if (!activity.isDestroyed() && owner.equals(currentUid.get())) notifyError();
    });
  }

  private void notifyError() {
    Toast.makeText(activity, R.string.photo_failed, Toast.LENGTH_SHORT).show();
  }

  private static byte[] thumbnail(ContentResolver resolver, Uri uri) throws IOException {
    Bitmap source;
    if (Build.VERSION.SDK_INT >= 28) {
      source = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri), (decoder, info, src) -> {
        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
        int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
        decoder.setTargetSampleSize(Math.max(1, max / 512));
      });
    } else {
      BitmapFactory.Options options = new BitmapFactory.Options();
      options.inJustDecodeBounds = true;
      try (InputStream input = resolver.openInputStream(uri)) { BitmapFactory.decodeStream(input, null, options); }
      int max = Math.max(options.outHeight, options.outWidth);
      options.inJustDecodeBounds = false;
      options.inSampleSize = Math.max(1, Integer.highestOneBit(max / 512));
      try (InputStream input = resolver.openInputStream(uri)) { source = BitmapFactory.decodeStream(input, null, options); }
    }
    if (source == null) throw new IOException("Unsupported image");
    Bitmap square = ThumbnailUtils.extractThumbnail(source, 192, 192, ThumbnailUtils.OPTIONS_RECYCLE_INPUT);
    try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      if (!square.compress(Bitmap.CompressFormat.JPEG, 84, out)) throw new IOException("JPEG encoding failed");
      return out.toByteArray();
    } finally { square.recycle(); }
  }
}
