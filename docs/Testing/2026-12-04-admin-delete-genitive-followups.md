# Admin "delete participant": genitive and test fixes after PR #313

- **Date:** 2026-12-04
- **Branch/commit:** fix/313-followups-and-phone-layout
- **Related issues:** #247 (PR #313)

## What we tested and why

After PR #313, `LearnerDetailPage.test.tsx` failed (18 of 23): it still mocked the translations, while the delete section now reads the app's language and a new test expected real Swedish texts. The dialog texts also added their own "s" to a name that `getGenitive` had already put in the genitive ("Annass", "Anna's's"). We checked that the tests use the real texts and pass, and that the dialog and the success message write the genitive once: an extra "s" for a name not ending in s, x or z, none for a name ending in s.

## How

- Automated:
  - `LearnerDetailPage.test.tsx` uses the real Swedish texts (no translation mock). New test, run for "Anna" and "Hans": the dialog's title is "Ta bort Annas konto?" / "Ta bort Hans konto?" and its text starts the same way. All 25 tests pass; all admin page tests pass (93).
  - `npm run lint`: 0 problems.
- Manual, as an admin: deleted "Anna Lindqvist" and "practice attempts" (a name ending in s) and read the dialog title, the dialog text and the success message on the list.

## Result

- All automated tests above passed.
- "Anna Lindqvist": "Ta bort Anna Lindqvists konto?", "Anna Lindqvists konto, alla deras svar …", and on the list "Anna Lindqvists konto har tagits bort."
- "practice attempts": "Ta bort practice attempts konto?", "practice attempts konto, alla deras svar …", and "practice attempts konto har tagits bort." (no extra "s").
- The password help text under "Bekräfta med ditt lösenord" looks as before.

## Conclusion

The delete dialog and the success message write the participant's name in the genitive once, for names with and without a final s, and the learner detail page tests pass again.
