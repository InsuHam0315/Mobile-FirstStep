package com.example.firststep.game.auth;

import java.util.function.IntPredicate;
import java.util.function.LongSupplier;

/** A local authorization lease. Lifecycle events may expire it. Only input can extend it. */
public final class SessionInactivity {
  public static final long TIMEOUT_MILLIS = 15 * 60_000L;

  public enum Stage { GOOGLE, KAKAO, SIGNED_IN, EXPIRED }

  public static final class Lease {
    public final Stage stage;
    public final int taskId;
    public final long deadline;
    public final String owner;
    private final Object grant;

    public Lease(Stage stage, int taskId, long deadline, String owner) {
      this(stage, taskId, deadline, owner, new Object());
    }

    private Lease(Stage stage, int taskId, long deadline, String owner, Object grant) {
      this.stage = stage;
      this.taskId = taskId;
      this.deadline = deadline;
      this.owner = owner;
      this.grant = grant;
    }
  }

  public interface Store {
    Lease read();
    boolean write(Lease lease, boolean durable);
  }

  private final LongSupplier elapsed;
  private final IntPredicate taskExists;
  private final Store store;
  private volatile Lease lease;

  public SessionInactivity(LongSupplier elapsed, IntPredicate taskExists, Store store) {
    this.elapsed = elapsed;
    this.taskExists = taskExists;
    this.store = store;
    lease = store.read();
  }

  public Lease current() {
    Lease snapshot = lease;
    if (snapshot == null || snapshot.stage == Stage.EXPIRED || elapsed.getAsLong() >= snapshot.deadline
        || !taskExists.test(snapshot.taskId)) return null;
    Lease latest = lease;
    return latest != null && latest.grant == snapshot.grant && elapsed.getAsLong() < latest.deadline
        ? latest : null;
  }

  public boolean allowsOwner(String owner) {
    return authorization(owner) != null;
  }

  /** A process-local capability for asynchronous work started under this specific login. */
  public Object authorization(String owner) {
    Lease snapshot = current();
    return owner != null && snapshot != null && snapshot.stage == Stage.SIGNED_IN
        && owner.equals(snapshot.owner) ? snapshot.grant : null;
  }

  public Lease recorded() {
    return lease;
  }

  public boolean begin(Stage provider, int taskId) {
    if ((provider != Stage.GOOGLE && provider != Stage.KAKAO) || !taskExists.test(taskId)) return false;
    Lease next = new Lease(provider, taskId, elapsed.getAsLong() + TIMEOUT_MILLIS, null);
    if (!store.write(next, true)) return false;
    lease = next;
    return true;
  }

  /** Provider completion does not reset the clock. */
  public boolean accept(Stage provider, String owner) {
    Lease current = current();
    if (current == null || current.stage != provider || owner == null || owner.isEmpty()) return false;
    Lease next = new Lease(Stage.SIGNED_IN, current.taskId, current.deadline, owner);
    if (!store.write(next, true)) return false;
    lease = next;
    return true;
  }

  public void contact(int taskId) {
    Lease current = current();
    if (current == null || current.taskId != taskId) return;
    long deadline = elapsed.getAsLong() + TIMEOUT_MILLIS;
    if (deadline <= current.deadline) return;
    lease = new Lease(current.stage, taskId, deadline, current.owner, current.grant);
    store.write(lease, false);
  }

  /** Returns the revoked task ID once, retaining a tombstone for a cold child restore. */
  public int expireIfNeeded() {
    Lease snapshot = lease;
    if (snapshot == null || snapshot.stage == Stage.EXPIRED || current() != null) return -1;
    lease = new Lease(Stage.EXPIRED, snapshot.taskId, 0, null);
    store.write(lease, true);
    return snapshot.taskId;
  }

  public void clear() {
    lease = null;
    store.write(null, true);
  }
}
