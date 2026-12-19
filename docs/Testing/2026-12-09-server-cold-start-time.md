# Test: Server cold start time

- **Date:** 2026-12-09
- **Branch / commit:** `fix/327-clear-swedish-messages`
- **Related issues:** #327

## What we tested and why

The deployed backend (Render, free plan) goes to sleep when nobody uses it, and
the first request wakes it up. The app's banner said the start could take "up
to a minute", and both the banner and each request gave up after 90 seconds.
Testers who registered while the server was starting saw a red "Det går inte
att nå servern" message and gave up.

## How

On the deployed app (`jagarquizzen.vercel.app`), after the backend had been
idle long enough to sleep: opened the login page, logged in, and timed from
opening the page.

## Result

| Time | What happened |
|------|---------------|
| 0:05 | Orange banner: "Servern startar…" |
| 1:28 | Banner turned red (gave up after 90 s) |
| 1:58 | The login request gave up (90 s after pressing "Logga in"): red text under the form |
| 2:35 | "Försök igen" on the banner reached the server: the banner disappeared |
| ~2:40 | A new login went through |

The server took about **2½ minutes** to start. Testers had reported about
3 minutes.

## Changes made from this

- Banner text: "Servern startar. Det kan ta upp till tre minuter…"
- The banner and each request now wait **5 minutes** before giving up
  (3 minutes measured, plus margin).

## Local check of the changes

With the backend stopped to imitate a sleeping server (local, before deploying):

- The orange banner showed "Servern startar. Det kan ta upp till tre minuter…".
- Pressing "Logga in" showed the calm notice "Servern startar fortfarande. Dina
  uppgifter finns kvar – tryck igen när meddelandet överst har försvunnit."
  under the form, not the red "Det går inte att nå servern" error. The typed
  email and password stayed in the fields.
- The backend was started about 2 minutes later: the banner disappeared by
  itself without turning red first, and "Logga in" then worked.

## To do on the deployed app (after merge and deployment)

A live test on the deployed app, after the backend has slept (15+ minutes
without requests, pinger off):

1. Time a cold start again, to confirm the 2½–3 minutes.
2. Log in during the start: the calm notice shows, not the red error, and the
   banner stays orange until the server answers.
3. Register a new account during the start: the same, and pressing again
   after the banner has gone creates the account (only once).
