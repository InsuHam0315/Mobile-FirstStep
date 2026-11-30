package com.example.firststep.game.ui.tours;

import com.example.firststep.R;

/** Published office information. These references contain no surveyed arrival data. */
enum StudentTourOffice {
  SOFTWARE("software", R.string.student_tour_office_software,
      R.string.student_tour_contact_software,
      "https://www.kunsan.ac.kr/sw/index.kunsan?menuCd=DOM_000009602001000000",
      R.string.student_tour_official_video_software,
      "https://www.kunsan.ac.kr/ssw/board/view.kunsan?boardId=BBS_0000875&dataSid=1274676&menuCd=DOM_000012406006000000",
      "https://www.kunsan.ac.kr/upload_data/board_data/BBS_0000875/166202299776832.mp4"),
  KOREAN("korean", R.string.student_tour_office_korean,
      R.string.student_tour_contact_korean,
      "https://www.kunsan.ac.kr/korean/index.kunsan?menuCd=DOM_000001101004000000"),
  CHILD("child_studies", R.string.student_tour_office_child,
      R.string.student_tour_contact_child,
      "https://www.kunsan.ac.kr/child_family/index.kunsan?menuCd=DOM_000007301000000000",
      R.string.student_tour_official_video,
      "https://www.kunsan.ac.kr/child_family/board/view.kunsan?boardId=BBS_0000875&dataSid=1338779&menuCd=DOM_000007305010000000",
      "https://www.kunsan.ac.kr/upload_data/board_data/BBS_0000875/171446401109691.mp4"),
  MARINE("marine_bio_resources", R.string.student_tour_office_marine,
      R.string.student_tour_contact_marine,
      "https://www.kunsan.ac.kr/mbiotec/index.kunsan?menuCd=DOM_000009101000000000"),
  CIVIL("civil_engineering", R.string.student_tour_office_civil,
      R.string.student_tour_contact_civil,
      "https://www.kunsan.ac.kr/gscivil/index.kunsan?menuCd=DOM_000008201000000000"),
  NURSING("nursing", R.string.student_tour_office_nursing,
      R.string.student_tour_contact_nursing,
      "https://www.kunsan.ac.kr/nursing/index.kunsan?menuCd=DOM_000007601003000000"),
  EDUCATION("graduate_education", R.string.student_tour_office_education,
      R.string.student_tour_contact_education,
      "https://www.kunsan.ac.kr/gradu_edu/board/view.kunsan?boardId=BBS_0000075&dataSid=1385552&menuCd=DOM_000005605001000000");

  final String departmentId;
  final int location;
  final int contact;
  final String sourceUrl;
  final int videoLabel;
  final String videoUrl;
  final String videoStream;

  StudentTourOffice(String departmentId, int location, int contact, String sourceUrl) {
    this(departmentId, location, contact, sourceUrl, 0, null, null);
  }

  StudentTourOffice(String departmentId, int location, int contact, String sourceUrl, int videoLabel,
      String videoUrl, String videoStream) {
    this.departmentId = departmentId;
    this.location = location;
    this.contact = contact;
    this.sourceUrl = sourceUrl;
    this.videoLabel = videoLabel;
    this.videoUrl = videoUrl;
    this.videoStream = videoStream;
  }

  static StudentTourOffice forDepartment(String departmentId) {
    for (StudentTourOffice office : values()) {
      if (office.departmentId.equals(departmentId)) return office;
    }
    return null;
  }
}
