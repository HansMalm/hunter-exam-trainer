# Clear message when a mock exam has already ended

- **Date:** 2026-12-21
- **Branch/commit:** fix/345-mock-exam-ended-message
- **Related issues:** #345

## What we tested and why

- Handing in a mock exam that is already over used to show the general "try
  again" error, while the page still looked like a running exam.
- The backend now sends a code for each case: handed in too late, already
  submitted (there is a result), or already ended without a result.
- The exam page shows a message for each case instead of the questions and the
  timer, with buttons to Hem and Övningsprov.

## How

Automated:

- [x] Backend, full suite: `cd backend && ./mvnw test` (339 tests)
- [x] Frontend, full suite: `cd frontend && npx vitest run` (433 tests),
  including one test per code on the exam page
- [x] `npm run lint` and `npm run build`

Manual, in the browser on a computer:

- [x] Late: an exam's start time and deadline were moved back in the local
  database, then the exam was handed in without reloading. The page shows
  "Tiden för provet har gått ut. Provet är avslutat utan resultat, men svaren
  du gav i tid räknas i din statistik."
- [x] Already ended: an exam was started in one tab and a new one in another
  tab, then the first was handed in. The page shows "Provet är redan avslutat
  utan resultat, till exempel för att tiden gick ut eller för att du startade
  ett nytt övningsprov i en annan flik. Svaren du gav i tid räknas i din
  statistik."

"Already submitted" is covered only by the automated tests: it needs a first
hand-in whose reply is lost on the way back.

The English texts were not checked in the app: it has no language switch yet.

## Result

All checked items behaved as described.

## Conclusion

A participant whose exam is over is told what happened and whether there is a
result, and is no longer asked to try again.
