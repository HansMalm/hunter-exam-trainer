# Contributing

How we work in this repository. Short on purpose: if something here is unclear or outdated, fix it through a PR.

## Workflow

1. Pick an issue from the Project board, or create one for code work.
2. Pull the latest `develop` and create a branch off it, named after the type and issue, for example `feature/38-frontend-tests`, `fix/49-exam-contract` or `docs/documentation-update`.
3. Commit on your own branch as often as you like.
4. Open a pull request into `develop`. The PR template shows the Definition of Done checklist.
5. Merge when the checklist is done. Self-merging is allowed: you may merge your own PR yourself, so a review by a teammate is optional. Asking someone to review is still welcome, especially for bigger or risky changes.
6. Delete your branch after merging (GitHub offers this on the merged PR). Don't delete other people's branches without asking them.

## Code Style

- **Formatting:** Code formatting is standardized via the root `.editorconfig` file. If you are using VS Code, make sure to install the [EditorConfig extension](https://marketplace.visualstudio.com/items?itemName=EditorConfig.EditorConfig).
- **Styling:** Frontend styling uses plain CSS files located in `src/styles/`. Tailwind CSS is not installed or supported.
- **Buttons:** Use the shared button classes from `src/styles/buttons.css`: `btn` plus `btn-primary` (main action), `btn-secondary` (other options, "Avbryt") or `btn-danger` (destructive actions), e.g. `<button className="btn btn-primary">`. Don't add colours, padding or hover rules for buttons in page CSS; a page class may only add layout (width, margins).
- **Backend layers:** when changing the database structure or an API, review the entity, repository, service, controller and DTO classes together; a change in one layer often needs matching changes in the others.
- **Texts the user sees:** every text lives in `frontend/src/i18n/locales/sv.json` and `en.json`, under the same key in both files, never written in a component. In a component: `const { t } = useTranslation();` then `t("area.key")`, with values as placeholders, e.g. `t("practice.progress", { current, total })`. Show the backend's error `code` through a key, not its English `message`.
- **Keys only, one text per key:** write `t("area.key")`, never `t("area.key", "default text")`. The translation files are bundled with the app, so a default text only hides a missing key, and the two copies of the text drift apart. A text that means something else gets its own key, even if the words are the same today.
- **Keys written in full:** don't build a key from a value (`` t(`area.${value}`) ``). Map the value to full keys in an object, e.g. `const TYPE_LABEL_KEYS = { APP: "feedback.types.APP", ... } as const`, so every key in use can be found with a text search.
- **No `alert()`, `confirm()` or `prompt()`:** show messages on the page next to what they are about (`role="alert"`), and ask questions with the app's own dialog components (`role="dialog"`, e.g. `LeaveExamDialog`). Browser pop-ups block the page (timers too), can't be styled and can be turned off by the browser.
- **Docs and comments describe only the current state of the app:** the README, API specification, diagrams, SRS and code comments say how the app works, not how it used to work or why it changed. Decisions, history and issue or PR numbers go in commits, PRs, the DevLog and test logs.

## Shared branches only change through PRs

Every change to `develop` and `main` goes through a pull request, even a one-line docs fix. There is no "small enough to commit directly".

`main` is the production branch. It is updated from `develop` when the group agrees a version is tested and ready.

## Definition of Done

Before a PR is merged, every item in the Definition of Done in the [PR template](.github/pull_request_template.md) is ticked, or deleted if it doesn't apply to the PR. The template is the single source; update it there.

## Where things are documented

- Setup and environment variables: [README](README.md)
- Decisions and meeting notes: [docs/DevLog](docs/DevLog/00-README.md)
- Testing and test logs: [docs/Testing](docs/Testing/00-Test-Plan.md)
