package com.example.firststep.game.auth;

import static org.junit.Assert.*;

import com.example.firststep.game.auth.SessionInactivity.Lease;
import com.example.firststep.game.auth.SessionInactivity.Stage;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

public final class SessionInactivityTest {
  private static final int TASK = 17, OTHER_TASK = 18;
  private static final String OWNER = "student-a";
  private final Set<Integer> tasks = new HashSet<>();
  private long elapsed = 157L;
  private final MemoryStore store = new MemoryStore();

  private static final class MemoryStore implements SessionInactivity.Store {
    Lease saved;
    boolean fail;
    @Override public Lease read() { return saved; }
    @Override public boolean write(Lease value, boolean durable) {
      if (fail) return false;
      saved = value;
      return true;
    }
  }

  private SessionInactivity begin(Stage provider) {
    tasks.add(TASK);
    SessionInactivity lease = restore();
    assertTrue(lease.begin(provider, TASK));
    return lease;
  }

  private SessionInactivity restore() {
    return new SessionInactivity(() -> elapsed, tasks::contains, store);
  }

  @Test public void pendingLoginExpiresAtFifteenMinutesAndCannotExtendFromItsCallback() {
    for (Stage provider : new Stage[] {Stage.GOOGLE, Stage.KAKAO}) {
      SessionInactivity lease = begin(provider);
      elapsed += SessionInactivity.TIMEOUT_MILLIS;
      assertFalse(lease.accept(provider, OWNER));
      lease.contact(TASK); // First input after the deadline is already too late.
      assertEquals(TASK, lease.expireIfNeeded());
      assertEquals(Stage.EXPIRED, restore().recorded().stage);
      assertEquals(-1, lease.expireIfNeeded());
      assertNull(lease.authorization(OWNER));
    }
  }

  @Test public void userInputExtendsOnlyTheCurrentTaskAndSurvivesProcessRestore() {
    SessionInactivity lease = begin(Stage.GOOGLE);
    long originalDeadline = lease.current().deadline;
    elapsed = originalDeadline - 2;
    assertFalse(lease.accept(Stage.KAKAO, OWNER));
    assertTrue(lease.accept(Stage.GOOGLE, OWNER));
    assertEquals(originalDeadline, lease.current().deadline);
    assertFalse(lease.allowsOwner("student-b"));
    tasks.add(OTHER_TASK);
    lease.contact(OTHER_TASK);
    assertEquals(originalDeadline, lease.current().deadline);
    Object original = lease.authorization(OWNER);
    lease.contact(TASK);
    assertSame(original, lease.authorization(OWNER));

    elapsed = originalDeadline;
    SessionInactivity restored = restore();
    assertTrue(restored.allowsOwner(OWNER));
    elapsed = restored.recorded().deadline;
    assertFalse(restored.allowsOwner(OWNER));
    assertEquals(TASK, restored.expireIfNeeded());
  }

  @Test public void taskRemovalDeniesPendingAndCompletedAuthBeforeTheDeadline() {
    SessionInactivity lease = begin(Stage.KAKAO);
    tasks.add(OTHER_TASK);
    tasks.remove(TASK);
    assertFalse(restore().accept(Stage.KAKAO, OWNER));
    assertEquals(TASK, lease.expireIfNeeded());
    assertTrue(lease.begin(Stage.GOOGLE, OTHER_TASK));
    assertTrue(lease.accept(Stage.GOOGLE, OWNER));
    Object first = lease.authorization(OWNER);
    assertNotNull(first);
    tasks.remove(OTHER_TASK);
    assertNull(restore().authorization(OWNER));
    assertEquals(OTHER_TASK, lease.expireIfNeeded());
    assertFalse(lease.begin(Stage.GOOGLE, OTHER_TASK));

    tasks.add(TASK);
    assertTrue(lease.begin(Stage.GOOGLE, TASK));
    assertTrue(lease.accept(Stage.GOOGLE, OWNER));
    assertNotSame(first, lease.authorization(OWNER));
  }

  @Test public void durableWriteFailureCannotAuthorizeAProviderResult() {
    SessionInactivity lease = begin(Stage.GOOGLE);
    store.fail = true;
    assertFalse(lease.accept(Stage.GOOGLE, OWNER));
    assertFalse(lease.allowsOwner(OWNER));
    assertFalse(restore().allowsOwner(OWNER));
  }
}
