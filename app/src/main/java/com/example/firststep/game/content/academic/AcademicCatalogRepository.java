package com.example.firststep.game.content.academic;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Reads the dedicated bundled catalog. load() performs blocking I/O on a worker thread. */
public final class AcademicCatalogRepository {
  private static final String ASSET = "academic_catalog/catalog_2027_v1.sqlite";
  private static final String FILE = "academic_catalog_2027_v1.sqlite";
  private static final String SHA256 =
      "c9f50af693ffc174bd5dfa3dfd0e6aba29163633c49a3e69426bd555f9b29c49";
  private static final Object LOCK = new Object();
  private static final int[] COUNTS = {9, 12, 10, 11, 8, 8, 4};
  private static final String[] LABELS = {
      "인문콘텐츠융합대학", "사회과학대학", "AIㆍ첨단대학", "해양과학대학", "공과대학", "자연예술대학", "대학원"
  };
  interface AssetSource {
    InputStream open() throws IOException;
  }

  private final Context context;
  private final AssetSource assetSource;

  public AcademicCatalogRepository(Context context) {
    this.context = Objects.requireNonNull(context).getApplicationContext();
    this.assetSource = () -> this.context.getAssets().open(ASSET);
  }

  AcademicCatalogRepository(Context context, AssetSource assetSource) {
    this.context = Objects.requireNonNull(context).getApplicationContext();
    this.assetSource = Objects.requireNonNull(assetSource);
  }

  public AcademicCatalog load() throws IOException {
    synchronized (LOCK) {
      File file = new File(context.getFilesDir(), FILE);
      if (file.exists()) {
        try {
          return readFile(file);
        } catch (IOException invalidCache) {
          // Only this generated catalog cache is eligible for replacement.
        }
      }
      File temporary = File.createTempFile("academic_catalog_2027_v1_", ".tmp", context.getFilesDir());
      try {
        try (InputStream input = assetSource.open();
            FileOutputStream output = new FileOutputStream(temporary)) {
          byte[] buffer = new byte[8192];
          int count;
          while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
          output.getFD().sync();
        }
        AcademicCatalog catalog = readFile(temporary);
        if (!temporary.renameTo(file)) throw new IOException("Cannot publish academic catalog");
        return catalog;
      } finally {
        // Only the temporary file created by this invocation may be removed.
        if (temporary.exists()) temporary.delete();
      }
    }
  }

  private static AcademicCatalog readFile(File file) throws IOException {
    verifyDigest(file);
    try (SQLiteDatabase db =
        SQLiteDatabase.openDatabase(
            file.getPath(), null, SQLiteDatabase.OPEN_READONLY, ignored -> {})) {
      return read(db);
    } catch (RuntimeException e) {
      throw new IOException("Invalid academic catalog", e);
    }
  }

  private static void verifyDigest(File file) throws IOException {
    final MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IOException("SHA-256 is unavailable", e);
    }
    try (InputStream input = new FileInputStream(file)) {
      byte[] buffer = new byte[8192];
      int count;
      while ((count = input.read(buffer)) != -1) digest.update(buffer, 0, count);
    }
    StringBuilder actual = new StringBuilder();
    for (byte value : digest.digest()) {
      int unsigned = value & 0xff;
      actual.append(Character.forDigit(unsigned >>> 4, 16));
      actual.append(Character.forDigit(unsigned & 0xf, 16));
    }
    if (!SHA256.contentEquals(actual)) throw new IOException("Invalid catalog digest");
  }

  private static AcademicCatalog read(SQLiteDatabase db) throws IOException {
    if (!db.isReadOnly() || db.getVersion() != 1) throw new IOException("Invalid catalog version");
    String typeQuery =
        "SELECT (SELECT COUNT(*) FROM metadata WHERE typeof(key) != 'text'"
            + " OR typeof(value) != 'text')"
            + " + (SELECT COUNT(*) FROM groups WHERE typeof(position) != 'integer'"
            + " OR typeof(label) != 'text')"
            + " + (SELECT COUNT(*) FROM departments WHERE typeof(group_position) != 'integer'"
            + " OR typeof(position) != 'integer' OR typeof(label) != 'text')";
    try (Cursor c = db.rawQuery(typeQuery, null)) {
      if (!c.moveToFirst() || c.getInt(0) != 0) throw new IOException("Invalid catalog value types");
    }
    Map<String, String> metadata = new HashMap<>();
    try (Cursor c = db.rawQuery("SELECT key, value FROM metadata", null)) {
      while (c.moveToNext()) {
        if (metadata.put(c.getString(0), c.getString(1)) != null) {
          throw new IOException("Duplicate metadata");
        }
      }
    }
    require(metadata, "schema_version", "1");
    require(metadata, "catalog_year", "2027");
    require(metadata, "group_count", "7");
    require(metadata, "undergraduate_count", "58");
    require(metadata, "graduate_school_count", "4");
    require(metadata, "retrieved_date", "2026-11-28");
    require(metadata, "live_crosscheck_date", "2026-11-29");
    require(metadata, "primary_url",
        "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101012000000&sso=ok");
    require(metadata, "crosscheck_url",
        "https://www.kunsan.ac.kr/index.kunsan?menuCd=DOM_000000101000000000&sso=ok");
    if (metadata.size() != 9) throw new IOException("Unexpected metadata");
    try (Cursor c = db.rawQuery("PRAGMA integrity_check", null)) {
      if (!c.moveToFirst() || !"ok".equals(c.getString(0)) || c.moveToNext()) {
        throw new IOException("Corrupt catalog");
      }
    }
    ArrayList<AcademicCatalog.Group> groups = new ArrayList<>();
    try (Cursor c = db.rawQuery("SELECT position, label FROM groups ORDER BY position", null)) {
      while (c.moveToNext()) {
        int index = groups.size();
        if (index >= COUNTS.length || c.getInt(0) != index || !LABELS[index].equals(c.getString(1))) {
          throw new IOException("Invalid group order");
        }
        ArrayList<String> departments = new ArrayList<>();
        try (Cursor d = db.rawQuery(
            "SELECT position, label FROM departments WHERE group_position=? ORDER BY position",
            new String[] {String.valueOf(index)})) {
          while (d.moveToNext()) {
            String label = d.getString(1);
            if (d.getInt(0) != departments.size() || label == null || label.isEmpty()
                || label.length() > 120 || !label.equals(label.trim())
                || departments.contains(label)) {
              throw new IOException("Invalid department");
            }
            departments.add(label);
          }
        }
        if (departments.size() != COUNTS[index]) throw new IOException("Invalid department count");
        groups.add(new AcademicCatalog.Group(LABELS[index], departments));
      }
    }
    if (groups.size() != 7) throw new IOException("Invalid group count");
    try (Cursor c = db.rawQuery("SELECT COUNT(*) FROM departments", null)) {
      if (!c.moveToFirst() || c.getInt(0) != 62) {
        throw new IOException("Invalid department relationships");
      }
    }
    AcademicCatalog catalog = new AcademicCatalog(groups);
    if (!catalog.contains("AIㆍ첨단대학", "소프트웨어학과")
        || !catalog.contains("AIㆍ첨단대학", "IT융합통신공학과(AX융합통신공학과)")
        || !catalog.contains("사회과학대학", "교직과")
        || !catalog.contains("인문콘텐츠융합대학", "국어국문학과")) {
      throw new IOException("Missing required labels");
    }
    return catalog;
  }

  private static void require(Map<String, String> values, String key, String expected)
      throws IOException {
    if (!expected.equals(values.get(key))) throw new IOException("Invalid catalog metadata: " + key);
  }
}
