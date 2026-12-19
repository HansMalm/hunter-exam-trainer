# Test: Admin delete student follow-ups

- **Date:** 2026-12-04
- **Branch / commit:** `fix/247-admin-delete-followups`
- **Related issues:** #247

## What we tested and why

We verified the fixes for the admin "delete student" flow from #214. Specifically, that the Swedish genitive works correctly for names ending in s, x, or z, and that the tests now check real texts instead of translation keys.

## How

1. **Automated tests:** Ran `npx vitest run src/__tests__/pages/Admin/LearnerDetailPage.test.tsx src/__tests__/utils/swedishGenitive.test.ts` to verify the UI flow and the genitive helper.
2. **Manual test:**
    - Created a student named "Hans" in the local database.
    - Logged in as an admin, navigated to Admin → Participants → Hans.
    - Clicked "Ta bort deltagarkonto" (Delete participant account).
    - Verified the confirmation dialog title: *"Ta bort Hans konto?"* (Not "Hanss konto").
    - Entered the admin password and confirmed deletion.
    - Verified the success banner on the list page: *"Hans konto har tagits bort."*

## Result

- Automated tests: **PASS** (all 32+ tests in the affected files pass).
- Manual test: **PASS**. The dialog and success message correctly omit the extra "s" for names ending in "s".

## Conclusion

The follow-up issues from #247 are resolved. The Swedish genitive is handled cleanly in a shared utility, and the UI text is now robust for all names.
