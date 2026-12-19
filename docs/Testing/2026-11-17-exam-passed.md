# Test: Mock exam result page passed / not passed

- **Date:** 2026-11-17
- **Branch / commit:** `feature/exam-result-passed`
- **Related issues:** #205
- **Status:** this log was not finished: it stops after the first test
  command, with no results and no manual steps. The results were only written
  in PR #235: the backend and frontend tests passed, and a manual mock exam
  with 56 of 70 correct showed "Ej godkänt". The passing case ("Godkänt") was
  not checked by hand.

## What we tested and why

The mock exam result page showed the score and the answer breakdown but not
whether the exam was passed. The backend had the rule (60 of 70 correct)
but only used it on the admin's learner detail view. #205 asks for three
things:

1. The result page must clearly say "Godkänt" / "Ej godkänt"
   (and "Passed" / "Not passed" in English).
2. The pass mark (60 of 70) must live in **one place** in the backend, shared
   by the result page and the admin's view — the frontend must not repeat the
   number.
3. A backend test must cover the boundary (60 passes, 59 fails).

## How

**Automated, backend**

```bash
cd backend
./mvnw test -Dtest="ExamScoringTest,ExamServiceTests"
```

## Recommended follow-up test (checked against `develop` on 2026-12-19)

The pass/fail result is on today's `develop`. Worth one run, logged in a new
test log:

- [ ] Automated: `cd backend && ./mvnw test -Dtest="ExamScoringTest,ExamServiceTests"`
  (includes the 60-passes / 59-fails boundary).
- [ ] Manual: a mock exam with 60 or more correct shows "Godkänt"; one with
  fewer shows "Ej godkänt".
