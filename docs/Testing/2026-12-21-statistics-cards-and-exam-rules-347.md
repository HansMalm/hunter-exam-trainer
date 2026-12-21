# Statistik summary cards, pass/fail per exam, configurable exam rules

- **Date:** 2026-12-21
- **Branch/commit:** fix/347-statistics-summary-cards
- **Related issues:** #347

## What we tested and why

- Statistik's two summary cards: the key number in each card title ("Behärskad
  kunskap" %, "Övningsprov" Antal), every value under its label, "Snitt"
  removed, "Bäst resultat" and "Senaste resultat" as "X av Y rätt".
- Pass/fail (✓ / ✗) for each mock exam in the cards and in the
  "Senaste provresultat" list, decided by the backend and readable without
  colour.
- The mock exam rules as server settings (number of questions, pass mark,
  time limit), with each exam keeping the deadline and result it got.
- The Statistik page's data loading moved into one shared hook.

## How

Automated:

- [x] Backend, full suite: `cd backend && ./mvnw test` (335 tests)
- [x] Frontend, full suite: `cd frontend && npx vitest run` (429 tests)
- [x] `npm run lint` and `npm run build` (includes the TypeScript check)

Manual, in the browser at 382 and 373 px and on a computer:

- [x] "Behärskad kunskap" shows its % at the right of the title; Starkaste and
  Svagaste ämne show their names under the labels, right-aligned.
- [x] "Övningsprov" shows "Antal: N" in the title; no "Snitt".
- [x] "Bäst resultat" and "Senaste resultat" show "X av Y rätt" with ✓ or ✗
  after it; no date on "Senaste resultat".
- [x] The "Senaste provresultat" list shows date, "X av Y rätt", then ✓ / ✗.
- [x] A passed and a failed mock exam show the right mark in the card and the
  list, matching the result page's "Godkänt" / "Ej godkänt".
- [x] Firefox's Accessibility panel reads the marks as "Godkänt" /
  "Ej godkänt" (role image); the icon inside is hidden.
- [x] "Din utveckling" stays on one line; the dropdown moves under it on a
  narrow screen.
- [x] A new student, with no exams and no answers, sees "Inga svar ännu." and
  "Inga övningsprov ännu." and no numbers in the titles.
- [x] Hem: the recommendations work as before.

Exam rules (backend restarted with environment variables):

- [x] `EXAM_TOTAL_QUESTIONS=5`, `EXAM_PASS_CORRECT_ANSWERS=1`: exams have
  5 questions; 1 of 5 correct shows "Godkänt", 0 of 5 "Ej godkänt".
- [x] `EXAM_TIME_LIMIT_MINUTES=2`: the timer starts at 02:00 and the exam is
  handed in automatically at 0.
- [x] An exam started under the 2-minute limit and left open (tab closed) is
  ended without a result after its saved deadline, also after a restart with
  the 60-minute default: it doesn't appear as an exam, its answers count.
- [x] `EXAM_PASS_CORRECT_ANSWERS=71`: the backend refuses to start with
  "Invalid exam rules: app.exam.total-questions=5,
  app.exam.pass-correct-answers=71, app.exam.time-limit-minutes=2".
- [x] Defaults again (variables removed): a new exam has 70 questions and a
  60-minute timer; the earlier 5-question exams still show ✓, as saved.

A late submit (after the deadline) is covered by the automated tests only: the
exam page always hands in on time while it is open.

## Result

All checked items behaved as described.

## Conclusion

The cards read the same way on a phone and a computer, each mock exam shows
whether it was passed, and the exam rules can follow a change in the real exam
without a code change, without changing results already shown.
