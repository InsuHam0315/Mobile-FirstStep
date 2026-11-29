package com.example.firststep.game.content.academic;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public final class AcademicCatalogTest {
  @Test public void exactLookupsAndDefensiveImmutableCopies() {
    ArrayList<String> names = new ArrayList<>(Arrays.asList("소프트웨어학과"));
    AcademicCatalog.Group group = new AcademicCatalog.Group("AIㆍ첨단대학", names);
    ArrayList<AcademicCatalog.Group> groups = new ArrayList<>(Collections.singletonList(group));
    AcademicCatalog catalog = new AcademicCatalog(groups);
    names.clear();
    groups.clear();
    assertTrue(catalog.contains("AIㆍ첨단대학", "소프트웨어학과"));
    assertFalse(catalog.contains("컴퓨터소프트웨어특성화대학", "소프트웨어학과"));
    assertNull(catalog.findGroup("missing"));
    assertTrue(catalog.departments("missing").isEmpty());
    assertThrows(UnsupportedOperationException.class, () -> catalog.groups().clear());
    assertThrows(UnsupportedOperationException.class, () -> group.departments.clear());
  }
}
