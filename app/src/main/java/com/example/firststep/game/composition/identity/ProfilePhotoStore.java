package com.example.firststep.game.composition.identity;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.Blob;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.Collections;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** A single small account-owned thumbnail, independent of required profile fields. */
public final class ProfilePhotoStore {
  public static final int MAX_BYTES = 65536;
  private final FirebaseFirestore database;
  private final FirebaseAuth auth;
  private final Predicate<String> authorized;

  ProfilePhotoStore(FirebaseFirestore database, FirebaseAuth auth, Predicate<String> authorized) {
    this.database = database;
    this.auth = auth;
    this.authorized = authorized;
  }

  private boolean owns(String uid) {
    return uid != null && auth.getCurrentUser() != null
        && uid.equals(auth.getCurrentUser().getUid()) && authorized.test(uid);
  }

  private DocumentReference ref(String uid) {
    return database.collection("users").document(uid).collection("privateProfile").document("avatar");
  }

  public Runnable observe(String uid, Consumer<byte[]> receiver, Runnable failed) {
    if (!owns(uid)) return () -> {};
    ListenerRegistration registration = ref(uid).addSnapshotListener((doc, error) -> {
      if (!owns(uid)) return;
      if (error != null) { failed.run(); return; }
      Object data = doc == null ? null : doc.get("jpeg");
      receiver.accept(data instanceof Blob ? ((Blob) data).toBytes() : null);
    });
    return registration::remove;
  }

  public Task<Void> save(String uid, byte[] image) {
    if (!owns(uid)) return Tasks.forException(new IllegalStateException("Account changed"));
    if (image == null) return ref(uid).delete();
    if (image.length == 0 || image.length > MAX_BYTES)
      return Tasks.forException(new IllegalArgumentException("Invalid thumbnail"));
    return ref(uid).set(Collections.singletonMap("jpeg", Blob.fromBytes(image)));
  }
}
