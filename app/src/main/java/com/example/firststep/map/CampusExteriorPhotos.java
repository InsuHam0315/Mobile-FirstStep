package com.example.firststep.map;

import com.example.firststep.R;

public final class CampusExteriorPhotos {
    private CampusExteriorPhotos() {}

    public static int forBuilding(String buildingId) {
        switch (buildingId) {
            case "engineering-3": return R.drawable.campus_photo_engineering_3;
            case "outdoor-basketball": return R.drawable.campus_photo_outdoor_basketball;
            case "university-headquarters": return R.drawable.campus_photo_university_headquarters;
            case "digital-information-hall": return R.drawable.campus_photo_digital_information_hall;
            case "social-sciences": return R.drawable.campus_photo_social_sciences;
            case "academy-hall": return R.drawable.campus_photo_academy_hall;
            case "arts-college": return R.drawable.campus_photo_arts_college;
            case "campus-post-office": return R.drawable.campus_photo_campus_post_office;
            case "humanities": return R.drawable.campus_photo_humanities;
            case "natural-science-1": return R.drawable.campus_photo_natural_science_1;
            case "first-student-center": return R.drawable.campus_photo_first_student_center;
            case "second-student-center": return R.drawable.campus_photo_second_student_center;
            case "comprehensive-education": return R.drawable.campus_photo_comprehensive_education;
            case "central-library": return R.drawable.campus_photo_central_library;
            case "campus-gym": return R.drawable.campus_photo_campus_gym;
            case "residence-hall": return R.drawable.campus_photo_residence_hall;
            case "marine-science-2": return R.drawable.campus_photo_marine_science_2;
            case "hwangryong-library": return R.drawable.campus_photo_hwangryong_library;
            default: return 0;
        }
    }
}
