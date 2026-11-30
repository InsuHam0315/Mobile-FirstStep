# Module guide

Use the student-facing guides to trace a screen from its launcher action to its data owner. The game and presentation pages below document the underlying components and earlier delivery checkpoints.

## Student app

| Start here | Screen or behavior |
| --- | --- |
| [Student home](student-home/README.md) | Launcher, session timeout and Home, Map, Explore and My navigation |
| [Sign-in](kakao-login/README.md) · [Firebase identity and records](firebase/README.md) | Google and Kakao, profile confirmation, photo, first online score and account ownership |
| [Department catalog](department-catalog/README.md) | College and department choices in the profile editor |
| [Campus life](campus-life/README.md) | Dining, shuttle PDFs and academic calendar |
| [Student timetable](student-timetable/README.md) | Opt-in class, classroom map and self-guided checklists on this installation |
| [Campus map](map-home/README.md) | Building pins, course and room search, saved-place shortcuts and location |
| [Student tours](student-tours/README.md) | Seven department overviews, resources, visit actions and online coursework |
| [Software field tour](software-field-tour/README.md) | Digital Information Hall entrance GPS, camera discovery, office room challenge and visit history |
| [Software guide](campus-content/README.md) · [Korean guide](korean-guide/README.md) | Packaged introductions, practice and guide routes |

## Game components and earlier integrations

| Area | Module pages |
| --- | --- |
| Shared Java/XML screen patterns and design history | [Foundation](foundation/README.md), [Reskin](reskin/README.md), [Campus glass](campus-glass/README.md) |
| Earlier launcher and account-to-campus navigation | [Home redesign](home-redesign/README.md), [App entry](app-entry/README.md) |
| Episode state, clocks and rewards | [Local progress](progress/README.md), [Introduction and quiz](intro-quiz/README.md) |
| Arrival, discovery and dataset routing | [Discovery](discovery/README.md), [Episode integration](integration/README.md) |
| Authored episode registration, durable upload and Home readback | [Account progress sync](progress-sync/README.md), [Home progress](home-progress/README.md) |
| Instrumentation fixtures and combined V1 review | [Validation](validation/README.md) |

## Verification and maintenance

The [checkpoint log](../harness/tasks.json) records the build, test scope and outstanding physical-device checks for each feature. For the student launcher, map, timetable and avatar, read `campusLauncherAndTimetable`. For the software entrance, discovery and office history, read `softwareFieldTour`. The [earlier V1 review](../harness/reviews/FINAL_V1-management.md) covers the authored-episode system.

Module owners maintain source paths, callable entry points, record ownership and verification limits on the relevant page. Management maintains this index. Keep historical results attached to the commit and environment that produced them.
