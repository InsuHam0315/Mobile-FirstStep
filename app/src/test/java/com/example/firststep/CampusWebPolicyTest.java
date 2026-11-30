package com.example.firststep;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public final class CampusWebPolicyTest {
  @Test public void opensUniversityAndMapCreditPages() {
    assertTrue(CampusWebActivity.allows("https://www.kunsan.ac.kr/vrtour/miryong/index.html"));
    assertTrue(CampusWebActivity.allows("https://library.kunsan.ac.kr/"));
    assertTrue(CampusWebActivity.allows("https://www.openstreetmap.org/copyright"));
  }

  @Test public void rejectsNonPublicOriginsAndNonHttpsNavigation() {
    for (String url : new String[] {null, "http://kunsan.ac.kr/", "https://kunsan.ac.kr.fake.test/",
        "https://kunsan.ac.kr@other.test/", "https://user@kunsan.ac.kr/", "https://kunsan.ac.kr:8081/",
        "file:///etc/hosts", "content://com.example.firststep/data", "javascript:alert(1)",
        "intent://site", "https://www.openstreetmap.org/edit"}) {
      assertFalse(url, CampusWebActivity.allows(url));
    }
  }
}
