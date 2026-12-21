# Choosing which subjects are part of the mock exam

- **Date:** 2026-12-21
- **Branch/commit:** fix/256-mock-exam-subject-setting
- **Related issues:** #256

## What we tested and why

- Each subject now stores whether it is part of the mock exam, instead of the
  backend leaving out "Introduktion" by its name. Every subject, seeded or new,
  is part of the mock exam until an admin changes it.
- Admins see and change the setting when they create or edit a subject; a
  left-out subject is marked in the subject list.
- A subject's description is optional, so the seeded subjects (which have
  none) can be edited.
- The mock exam's message when too few questions are left is translated and
  tells the participant to contact an administrator.

## How

Automated:

- [x] Backend, full suite: `cd backend && ./mvnw test` (336 tests)
- [x] Frontend, full suite: `cd frontend && npx vitest run` (430 tests)
- [x] `npx tsc -b` and `npm run lint`

Manual, in the browser on a computer:

- [x] A fresh database (new, empty): every subject is part of the mock exam,
  none is marked in the admin list.
- [x] An existing database: after the backend starts, the new column is there
  and every subject is still part of the mock exam.
- [x] Unticking "Ingår i övningsprovet" and saving marks the subject with
  "Ingår inte i övningsprovet" in the list.
- [x] Renaming a left-out subject keeps the setting and the mark.
- [x] A mock exam never shows questions from a left-out subject (questions in
  the left-out subjects were given images, and no image appeared in the exam).
- [x] Practice rounds still offer the left-out subjects and their questions.
- [x] Ticking the box again removes the mark.
- [x] A seeded subject with no description can be saved after changing only
  the checkbox.
- [x] A new subject can be created without a description; the box starts
  ticked.
- [x] With so many subjects left out that fewer than 70 questions remain,
  starting a mock exam shows "Det finns inte tillräckligt många frågor för att
  starta provet. Kontakta en administratör."

The English texts were not checked in the app: it has no language switch yet.

## Result

All checked items behaved as described.

## Conclusion

Which subjects are part of the mock exam is an admin setting per subject; a
rename no longer changes it, and no subject is left out by its name in the
code.
