package com.example.firststep.game.composition.home.account;

import static org.junit.Assert.*;

import com.example.firststep.facility.Facility;
import com.example.firststep.game.sync.DatasetRegistry;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import org.junit.Test;

public final class AccountHomeReaderTest {
  @Test public void productionRegistrationRemainsClosed() {
    assertFalse(AccountHomeReader.registered(DatasetRegistry.production()));
  }

  @Test public void favoritesOnlyIncludeSavedIdsPresentInOfflineCatalog() {
    Facility library = facility("library", "Library");
    Facility center = facility("center", "Student center");
    assertEquals(Arrays.asList(library, center), AccountHomeReader.savedFacilities(
        Arrays.asList(library, facility("food", "Cafeteria"), center),
        new HashSet<>(Arrays.asList("center", "removed", "library"))));
  }

  private static Facility facility(String id, String name) {
    return new Facility(id, name, "", "", Collections.emptyList(), Collections.emptyList(),
        "", "", "", "", "");
  }
}
