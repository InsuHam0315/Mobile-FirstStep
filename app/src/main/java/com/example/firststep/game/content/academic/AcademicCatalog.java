package com.example.firststep.game.content.academic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Immutable academic labels; lookups compare exact strings. */
public final class AcademicCatalog {
  public static final class Group {
    public final String label;
    public final List<String> departments;

    public Group(String label, List<String> departments) {
      this.label = Objects.requireNonNull(label);
      if (label.isEmpty()) throw new IllegalArgumentException("Empty group label");
      ArrayList<String> copy = new ArrayList<>(Objects.requireNonNull(departments));
      Set<String> seen = new HashSet<>();
      for (String department : copy) {
        if (department == null || department.isEmpty() || !seen.add(department)) {
          throw new IllegalArgumentException("Invalid department label");
        }
      }
      this.departments = Collections.unmodifiableList(copy);
    }
  }

  private final List<Group> groups;

  public AcademicCatalog(List<Group> groups) {
    ArrayList<Group> copy = new ArrayList<>(Objects.requireNonNull(groups));
    Set<String> seen = new HashSet<>();
    for (Group group : copy) {
      if (group == null || !seen.add(group.label)) throw new IllegalArgumentException("Invalid group");
    }
    this.groups = Collections.unmodifiableList(copy);
  }

  public List<Group> groups() { return groups; }

  public Group findGroup(String label) {
    for (Group group : groups) if (group.label.equals(label)) return group;
    return null;
  }

  public List<String> departments(String label) {
    Group group = findGroup(label);
    return group == null ? Collections.emptyList() : group.departments;
  }

  public boolean contains(String college, String department) {
    return departments(college).contains(department);
  }
}
