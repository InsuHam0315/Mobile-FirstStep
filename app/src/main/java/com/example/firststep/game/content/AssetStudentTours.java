package com.example.firststep.game.content;

import android.content.Context;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Reads only the bundled tour catalog. */
public final class AssetStudentTours {
  private AssetStudentTours() {}

  public static StudentTourCatalog load(Context context) throws IOException {
    try (JsonReader reader = new JsonReader(new InputStreamReader(
        context.getAssets().open(StudentTourCatalog.ASSET),
        StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)))) {
      Object data = AssetGuideRepository.value(reader, 0);
      if (reader.peek() != JsonToken.END_DOCUMENT) throw new IOException("Trailing tour data");
      return StudentTourCatalog.decode(data);
    } catch (IllegalArgumentException | IllegalStateException invalid) {
      throw new IOException("Invalid student tour catalog", invalid);
    }
  }
}
