# Phone layout fixes: Statistik cards, Provöversikt, section spacing

- **Date:** 2026-12-04
- **Branch/commit:** fix/313-followups-and-phone-layout
- **Related issues:** none (found on a real phone)

## What we tested and why

Small layout problems seen on a phone (Samsung, Chrome) and in the browser at 390 px:

- Statistik: in the Kunskap and Övningsprov cards the small label sat higher than its value.
- Övningsprov: "Provöversikt" put Ämne, Frågor and Tid on one row each, with large gaps.
- Övningsprov, Profil, Hem and Statistik: section headings added their default top margin on top of the page's own spacing (a doubled gap).
- Statistik: its section headings were smaller only if Hem had been opened first in the same session.

## How

Manual, at 390 × 851 and on a computer: Statistik, Övningsprov, Profil and Hem.

- [x] Statistik cards: every label on the same text line as its value; the label stays on one line.
- [x] Provöversikt: Ämne, Frågor and Tid side by side on a phone, no big gap above the heading.
- [x] Profil, Hem and Statistik: the gap above each section heading is the page's normal spacing, not doubled.
- [x] Statistik opened directly (reload on /statistics): the section headings have the same size as after opening Hem first.

No automated tests: CSS only.

## Result

All checked items behaved as described.

## Conclusion

The cards and section headings read the same on a phone and on a computer, with even spacing between sections.
