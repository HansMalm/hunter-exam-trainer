# Centred pages, even spacing, burger menu on tablets, admin tabs

- **Date:** 2026-12-21
- **Branch/commit:** fix/349-center-content-and-spacing
- **Related issues:** #349

## What we tested and why

- Every participant page is one column, centred beside the sidebar (or in the
  full width without it). The admin pages stay left-aligned under their tabs:
  they are lists and forms, and they share their left edge.
- The burger menu is used up to 1023 px (before: 768 px), so a tablet held
  upright gets the full width for the page.
- Page titles, subtitles and section headings have the same size and space on
  every page, from one spacing scale.
- Admin tabs: the current tab has an edge on all four sides; tabs that don't fit
  are reached by scrolling the row, with a thin arrow on the side that has more.
- Mock exam: the buttons stay inside their bar at every width; the question
  overview on phones leaves a strip of the page visible and has a close button.
- Two layouts tried in two versions, the better one kept: "Provöversikt" across
  the whole width, and Profil's labels above their values on phones.

## How

Automated:

- [x] Frontend, full suite: `cd frontend && npx vitest run` (431 tests)
- [x] `npm run lint` and `npm run build` (includes the TypeScript check)

New tests: the admin tabs' arrows, and the close button of the exam's question
overview. The rest is CSS, which the tests can't see.

Measured in Chromium with a script and made-up data, at 390, 744, 834, 1000,
1366 and 1920 px, and at 320 px:

- [x] Hem, Quiz, "Öva per ämne", a practice round, Övningsprov, a running mock
  exam, Statistik and Profil: the space on the left and right is equal, and
  nothing sticks out of the page.
- [x] Deltagare, a participant's page, Feedback, Frågor and Ämnen: left-aligned,
  nothing sticks out. Exception: at 320 px, "Skapa återställningslänk" is a
  little wider than its card.
- [x] Mock exam, 19 widths from 320 to 1920 px: Föregående, Nästa, "Lämna in"
  and "Lämnar in…" stay inside the bar; the title and the counter stay on one
  line.

Manual, in Firefox:

- [x] The menu switches between burger menu and sidebar at 1023 / 1024 px; at
  834 px it opens and closes, and the header stays at the top while scrolling.
- [x] A running mock exam at 834 px: the question overview stops below the header.
- [x] Quiz: three cards side by side above 768 px, one per row below.
- [x] Profil: the password and delete forms' buttons are side by side on a
  computer and stacked on a phone. As a student: all fields and forms.
- [x] Admin tabs at 320, 375, 834 and 1366 px, also with a temporary fifth tab:
  the row scrolls, the arrows show on the right side, and the current tab is in
  view after a reload.
- [x] Mock exam at 390 px: the overview closes with the ×, by tapping below it
  and by tapping beside it.

## Result

All checked items behaved as described. Found and fixed on the way: on a small
phone, a student's Profil was wider than the screen because of the button
"Spara inställningar", and in a practice round at 320 px Nästa stuck out of its
bar.

## Conclusion

The pages look the same way on phones, tablets and computers. A new page is
centred and spaced by the shared rules, and only sets its own width if it needs
another one than the default.
