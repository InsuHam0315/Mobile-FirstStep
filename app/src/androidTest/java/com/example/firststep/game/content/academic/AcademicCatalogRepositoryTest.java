package com.example.firststep.game.content.academic;

import static org.junit.Assert.*;

import android.content.Context;
import android.content.ContextWrapper;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public final class AcademicCatalogRepositoryTest {
  private static final String CACHE = "academic_catalog_2027_v1.sqlite";

  private static final class IsolatedContext extends ContextWrapper {
    final File directory;

    IsolatedContext(Context base) {
      super(base);
      directory = new File(base.getCacheDir(), "academic_test_" + UUID.randomUUID());
      if (!directory.mkdirs()) throw new AssertionError("Could not create isolated test directory");
    }

    @Override
    public Context getApplicationContext() { return this; }

    @Override
    public File getFilesDir() { return directory; }
  }

  private static byte[] bytes(File file) throws IOException {
    try (FileInputStream input = new FileInputStream(file);
        ByteArrayOutputStream output = new ByteArrayOutputStream()) {
      byte[] buffer = new byte[4096];
      int count;
      while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
      return output.toByteArray();
    }
  }

  private static File sentinel(IsolatedContext context) throws IOException {
    File sentinel = new File(context.directory, "user_data_sentinel");
    try (FileOutputStream out = new FileOutputStream(sentinel)) {
      out.write("unchanged".getBytes(StandardCharsets.UTF_8));
    }
    return sentinel;
  }

  private static void assertSentinel(File file) throws IOException {
    assertEquals("unchanged", new String(bytes(file), StandardCharsets.UTF_8));
  }

  @Test
  public void bundledCatalogLoadsExactGroupsAndReadOnlyDatabase() throws Exception {
    IsolatedContext context = new IsolatedContext(ApplicationProvider.getApplicationContext());
    AcademicCatalog catalog = new AcademicCatalogRepository(context).load();
    assertEquals(7, catalog.groups().size());
    int[] counts = {9, 12, 10, 11, 8, 8, 4};
    for (int i = 0; i < counts.length; i++) {
      assertEquals(counts[i], catalog.groups().get(i).departments.size());
    }
    assertTrue(catalog.contains("AIㆍ첨단대학", "IT융합통신공학과(AX융합통신공학과)"));
    assertTrue(catalog.contains("사회과학대학", "교직과"));
    assertTrue(catalog.contains("대학원", "일반대학원"));
    assertFalse(catalog.contains("컴퓨터소프트웨어특성화대학", "소프트웨어학과"));
    File file = new File(context.directory, CACHE);
    try (SQLiteDatabase db =
        SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY)) {
      assertTrue(db.isReadOnly());
      assertThrows(
          android.database.sqlite.SQLiteException.class,
          () -> db.execSQL("UPDATE metadata SET value='bad' WHERE key='catalog_year'"));
    }
    assertEquals(7, new AcademicCatalogRepository(context).load().groups().size());
  }

  @Test
  public void corruptMetadataAndTruncatedCacheRecoverWithoutTouchingSentinel() throws Exception {
    IsolatedContext context = new IsolatedContext(ApplicationProvider.getApplicationContext());
    File sentinel = sentinel(context);
    AcademicCatalogRepository repository = new AcademicCatalogRepository(context);
    repository.load();
    File file = new File(context.directory, CACHE);
    try (SQLiteDatabase db =
        SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
      db.execSQL("UPDATE metadata SET value='broken' WHERE key='catalog_year'");
    }
    assertEquals(7, repository.load().groups().size());
    try (SQLiteDatabase db =
        SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
        android.database.Cursor cursor =
            db.rawQuery("SELECT value FROM metadata WHERE key='catalog_year'", null)) {
      assertTrue(cursor.moveToFirst());
      assertEquals("2027", cursor.getString(0));
    }
    try (FileOutputStream out = new FileOutputStream(file)) {
      out.write(new byte[] {1, 2, 3});
    }
    assertEquals(7, repository.load().groups().size());
    assertSentinel(sentinel);
  }

  @Test
  public void modifiedOrdinaryLabelRecoversExactAssetWithoutTouchingSentinel() throws Exception {
    IsolatedContext context = new IsolatedContext(ApplicationProvider.getApplicationContext());
    File sentinel = sentinel(context);
    AcademicCatalogRepository repository = new AcademicCatalogRepository(context);
    AcademicCatalog original = repository.load();
    String originalLabel = original.groups().get(0).departments.get(1);
    File file = new File(context.directory, CACHE);
    try (SQLiteDatabase db =
        SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READWRITE)) {
      db.execSQL(
          "UPDATE departments SET label='변경된학과' WHERE group_position=0 AND position=1");
    }
    AcademicCatalog recovered = repository.load();
    assertEquals(originalLabel, recovered.groups().get(0).departments.get(1));
    assertFalse(recovered.contains(recovered.groups().get(0).label, "변경된학과"));
    assertSentinel(sentinel);
  }

  @Test
  public void invalidAssetIsNotPublishedAndRetryRecovers() throws Exception {
    IsolatedContext context = new IsolatedContext(ApplicationProvider.getApplicationContext());
    File sentinel = sentinel(context);
    File file = new File(context.directory, CACHE);
    try (FileOutputStream out = new FileOutputStream(file)) {
      out.write(new byte[] {1, 2, 3});
    }
    byte[] original = bytes(file);
    AcademicCatalogRepository bad = new AcademicCatalogRepository(
        context, () -> new ByteArrayInputStream(new byte[] {4, 5, 6}));
    assertThrows(IOException.class, bad::load);
    assertArrayEquals(original, bytes(file));
    assertSentinel(sentinel);
    assertEquals(7, new AcademicCatalogRepository(context).load().groups().size());
    assertSentinel(sentinel);
  }
}
