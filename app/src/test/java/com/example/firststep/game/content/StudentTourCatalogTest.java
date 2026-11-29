package com.example.firststep.game.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public final class StudentTourCatalogTest {
  @Test
  public void gradeRequiresEveryRegisteredAnswerAndCountsOnlyCorrectChoices() {
    StudentTourCatalog catalog = StudentTourCatalog.decode(Map.of("departments", departments()));
    StudentTourCatalog.Tour tour = catalog.byName("소프트웨어학과");
    assertEquals("software", tour.id);
    assertTrue(tour.hasAllAnswers(new int[] {1, 0, 1}));
    assertEquals(2, tour.score(new int[] {1, 0, 1}));
    assertFalse(tour.hasAllAnswers(new int[] {1, -1, 1}));
    assertFalse(tour.hasAllAnswers(new int[] {1, 2, 1}));
    assertThrows(IllegalArgumentException.class, () -> tour.score(new int[] {1, 1}));
    assertFalse(StudentTourCatalog.supportsDepartment("없는 학과"));
    assertNull(catalog.byName(null));
  }

  @Test
  public void rejectsWrongDepartmentPairAndExternalSource() {
    List<Map<String, Object>> rows = departments();
    rows.get(0).put("name", "간호학과");
    assertThrows(IllegalArgumentException.class,
        () -> StudentTourCatalog.decode(Map.of("departments", rows)));

    List<Map<String, Object>> external = departments();
    external.get(0).put("sources", List.of(Map.of(
        "label", "링크", "url", "https://www.kunsan.ac.kr.example.org/")));
    assertThrows(IllegalArgumentException.class,
        () -> StudentTourCatalog.decode(Map.of("departments", external)));
  }

  private static List<Map<String, Object>> departments() {
    List<Map<String, Object>> rows = new ArrayList<>();
    for (String id : Arrays.asList("software", "korean", "child_studies", "marine_bio_resources",
        "civil_engineering", "nursing", "graduate_education")) {
      Map<String, Object> section = Map.of("title", "안내", "body", "본문", "prompt", "질문",
          "observations", List.of("선택 가", "선택 나"));
      Map<String, Object> question = Map.of("question", "질문", "options", List.of("가", "나"),
          "answerIndex", 1, "explanation", "해설");
      Map<String, Object> row = new HashMap<>();
      row.put("id", id);
      row.put("name", StudentTourCatalog.departmentNameForId(id));
      row.put("intro", "학과 탐방");
      row.put("sources", List.of(Map.of("label", "공식 출처", "url", "https://www.kunsan.ac.kr/")));
      row.put("sections", Arrays.asList(section, section, section));
      row.put("quiz", Arrays.asList(question, question, question));
      rows.add(row);
    }
    return rows;
  }
}
