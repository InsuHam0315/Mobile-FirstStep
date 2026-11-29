package com.example.firststep.game.content;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A registered set of desk tours and their offline quizzes. */
public final class StudentTourCatalog {
  public static final String VERSION = "student_tours_v1";
  public static final String ASSET = "campus_content/" + VERSION + ".json";
  private static final Map<String, String> DEPARTMENTS;

  static {
    Map<String, String> departments = new LinkedHashMap<>();
    departments.put("software", "소프트웨어학과");
    departments.put("korean", "국어국문학과");
    departments.put("child_studies", "아동학과");
    departments.put("marine_bio_resources", "해양생물자원학과");
    departments.put("civil_engineering", "토목공학과");
    departments.put("nursing", "간호학과");
    departments.put("graduate_education", "교육대학원");
    DEPARTMENTS = Collections.unmodifiableMap(departments);
  }

  public static final class Source {
    public final String label;
    public final String url;

    private Source(Map<?, ?> data) {
      label = text(data.get("label"));
      url = text(data.get("url"));
      URI uri = URI.create(url);
      if (!"https".equals(uri.getScheme()) || !"www.kunsan.ac.kr".equals(uri.getHost())
          || uri.getUserInfo() != null || uri.getPort() != -1) throw invalid();
    }
  }

  public static final class Section {
    public final String title;
    public final String body;
    public final String prompt;
    public final List<String> observations;

    private Section(Map<?, ?> data) {
      title = text(data.get("title"));
      body = text(data.get("body"));
      prompt = text(data.get("prompt"));
      observations = options(data.get("observations"), 2, 5);
    }
  }

  public static final class Question {
    public final String question;
    public final List<String> options;
    public final int answerIndex;
    public final String explanation;

    private Question(Map<?, ?> data) {
      question = text(data.get("question"));
      options = options(data.get("options"), 2, 5);
      Object answer = data.get("answerIndex");
      if (!(answer instanceof Integer) || !validIndex((Integer) answer, options.size())) {
        throw invalid();
      }
      answerIndex = (Integer) answer;
      explanation = text(data.get("explanation"));
    }
  }

  public static final class Tour {
    public final String id;
    public final String name;
    public final String intro;
    public final List<Source> sources;
    public final List<Section> sections;
    public final List<Question> quiz;

    private Tour(Map<?, ?> data) {
      id = text(data.get("id"));
      name = text(data.get("name"));
      intro = text(data.get("intro"));
      if (!name.equals(departmentNameForId(id))) throw invalid();

      List<Source> official = new ArrayList<>();
      for (Object source : list(data.get("sources"), 1, 10)) {
        official.add(new Source(object(source, "label", "url")));
      }
      sources = Collections.unmodifiableList(official);

      List<Section> guides = new ArrayList<>();
      for (Object section : list(data.get("sections"), 3, 4)) {
        guides.add(new Section(object(section, "title", "body", "prompt", "observations")));
      }
      sections = Collections.unmodifiableList(guides);

      List<Question> questions = new ArrayList<>();
      for (Object question : list(data.get("quiz"), 3, 3)) {
        questions.add(new Question(object(question, "question", "options", "answerIndex", "explanation")));
      }
      quiz = Collections.unmodifiableList(questions);
    }

    public boolean hasAllAnswers(int[] answers) {
      if (answers == null || answers.length != quiz.size()) return false;
      for (int index = 0; index < answers.length; index++) {
        if (!validIndex(answers[index], quiz.get(index).options.size())) return false;
      }
      return true;
    }

    public int score(int[] answers) {
      if (!hasAllAnswers(answers)) throw new IllegalArgumentException("Incomplete student tour");
      int correct = 0;
      for (int index = 0; index < quiz.size(); index++) {
        if (answers[index] == quiz.get(index).answerIndex) correct++;
      }
      return correct;
    }
  }

  public final List<Tour> tours;

  private StudentTourCatalog(List<Tour> tours) {
    this.tours = Collections.unmodifiableList(tours);
  }

  public static boolean supportsDepartment(String name) {
    return DEPARTMENTS.containsValue(name);
  }

  public static String departmentNameForId(String id) {
    return DEPARTMENTS.get(id);
  }

  public Tour byName(String name) {
    for (Tour tour : tours) {
      if (tour.name.equals(name)) return tour;
    }
    return null;
  }

  public static StudentTourCatalog decode(Object data) {
    Map<?, ?> root = object(data, "departments");
    List<Tour> tours = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    for (Object row : list(root.get("departments"), DEPARTMENTS.size(), DEPARTMENTS.size())) {
      Tour tour = new Tour(object(row, "id", "name", "intro", "sources", "sections", "quiz"));
      if (!ids.add(tour.id)) throw invalid();
      tours.add(tour);
    }
    return new StudentTourCatalog(tours);
  }

  private static boolean validIndex(int index, int size) {
    return index >= 0 && index < size;
  }

  private static Map<?, ?> object(Object value, String... keys) {
    if (!(value instanceof Map)) throw invalid();
    Map<?, ?> map = (Map<?, ?>) value;
    if (!map.keySet().equals(new HashSet<>(Arrays.asList(keys)))) throw invalid();
    return map;
  }

  private static List<?> list(Object value, int minimum, int maximum) {
    if (!(value instanceof List)) throw invalid();
    List<?> list = (List<?>) value;
    if (list.size() < minimum || list.size() > maximum) throw invalid();
    return list;
  }

  private static String text(Object value) {
    if (!(value instanceof String)) throw invalid();
    String string = (String) value;
    if (string.isEmpty() || string.length() > 1800 || !string.equals(string.trim())) throw invalid();
    return string;
  }

  private static List<String> options(Object data, int minimum, int maximum) {
    List<String> choices = new ArrayList<>();
    for (Object choice : list(data, minimum, maximum)) choices.add(text(choice));
    if (new HashSet<>(choices).size() != choices.size()) throw invalid();
    return Collections.unmodifiableList(choices);
  }

  private static IllegalArgumentException invalid() {
    return new IllegalArgumentException("Invalid student tour content");
  }
}
