## API Specification

This file is the canonical list of endpoints. README.md only links here; new
endpoints are added to this table, not duplicated elsewhere.

## Contents

- [Endpoints](#endpoints)
- [Passwords: the rule on every endpoint that sets one](#passwords-the-rule-on-every-endpoint-that-sets-one)
- [Question management: request and response](#question-management-request-and-response)
- [Subject management: request and response](#subject-management-request-and-response)
- [Mock exam: request and response](#mock-exam-request-and-response)
  - [`POST /api/exam/start`](#post-apiexamstart)
  - [`POST /api/exam/{attemptId}/answer`](#post-apiexamattemptidanswer)
  - [`POST /api/exam/submit`](#post-apiexamsubmit)
  - [`POST /api/exam/{attemptId}/abandon`](#post-apiexamattemptidabandon)
  - [Errors when the exam is over](#errors-when-the-exam-is-over)
- [Admin learners: request and response](#admin-learners-request-and-response)
- [Result sharing: what course leaders see](#result-sharing-what-course-leaders-see)
  - [`GET /api/users/me/result-sharing`](#get-apiusersmeresult-sharing)
  - [`PUT /api/users/me/result-sharing`](#put-apiusersmeresult-sharing)
  - [How the admin response is filtered](#how-the-admin-response-is-filtered)
- [Statistics: what the numbers count](#statistics-what-the-numbers-count)
- [Practice rounds: request and response](#practice-rounds-request-and-response)
  - [`POST /api/practice/attempts`](#post-apipracticeattempts)
  - [`POST /api/practice/attempts/random`](#post-apipracticeattemptsrandom)
  - [`POST /api/practice/attempts/weak`](#post-apipracticeattemptsweak)
  - [`POST /api/practice/attempts/{id}/answers`](#post-apipracticeattemptsidanswers)
  - [`POST /api/practice/attempts/{id}/finish`](#post-apipracticeattemptsidfinish)
- [Feedback: request and response](#feedback-request-and-response)
- [Account Deletion (GDPR): request and response](#account-deletion-gdpr-request-and-response)
  - [`DELETE /api/users/me`](#delete-apiusersme)
  - [`DELETE /api/admin/users/{id}`](#delete-apiadminusersid)
  - [Requests after deletion](#requests-after-deletion)
- [Role changes (promote / demote / step down): request and response](#role-changes-promote--demote--step-down-request-and-response)
  - [`PUT /api/admin/users/{id}/role`](#put-apiadminusersidrole)
- [Password reset request: rate limit](#password-reset-request-rate-limit)
  - [`POST /api/auth/forgot-password`](#post-apiauthforgot-password)
- [Password reset: invalid links](#password-reset-invalid-links)
  - [`POST /api/auth/reset-password/check`](#post-apiauthreset-passwordcheck)
- [Password reset link from an administrator: request and response](#password-reset-link-from-an-administrator-request-and-response)
  - [`POST /api/admin/users/{id}/password-reset-link`](#post-apiadminusersidpassword-reset-link)
- [Roles](#roles)

## Endpoints

| Method | Endpoint                      | Purpose                                         | Authentication   |
|--------|-------------------------------|-------------------------------------------------|------------------|
| POST   | /api/auth/register            | Register new user                               | Public           |
| POST   | /api/auth/login               | Authenticate user and return JWT                | Public           |
| POST   | /api/auth/forgot-password     | Request a password reset email                  | Public           |
| POST   | /api/auth/reset-password      | Set a new password using a reset token          | Public           |
| POST   | /api/auth/reset-password/check | Check a reset token without using it           | Public           |
| POST   | /api/auth/oauth2/exchange     | Exchange a one-time OAuth2 code for an app JWT  | Public           |
| GET    | /api/auth/google/status       | Whether Google login is enabled                 | Public           |
| GET    | /api/users/me                 | Get logged-in user's profile                    | Required         |
| PUT    | /api/users/me/password        | Change the logged-in user's password            | Required         |
| GET    | /api/users/me/result-sharing  | Get the logged-in student's result sharing choices | Required      |
| PUT    | /api/users/me/result-sharing  | Replace the logged-in student's result sharing choices | Required   |
| GET    | /api/subjects                 | Get all subjects and question counts            | Required         |
| GET    | /api/subjects/{id}            | Get one subject                                 | Required         |
| POST   | /api/admin/subjects           | Create a new subject                            | Required (ADMIN) |
| PUT    | /api/admin/subjects/{id}      | Update an existing subject                      | Required (ADMIN) |
| DELETE | /api/admin/subjects/{id}      | Delete a subject                                | Required (ADMIN) |
| POST   | /api/practice/attempts        | Start a practice round for a subject            | Required         |
| POST   | /api/practice/attempts/random | Start a random practice round (questions from all subjects) | Required |
| POST   | /api/practice/attempts/weak | Start a round with the student's weak questions (last answered wrong) | Required |
| POST   | /api/practice/attempts/{id}/answers | Answer one question in a practice round (checked by the server) | Required |
| POST   | /api/practice/attempts/{id}/finish | Finish a practice round and get its totals | Required         |
| POST   | /api/exam/start               | Start a mock exam and receive its questions     | Required         |
| POST   | /api/exam/{attemptId}/answer | Save or change one answer in the running mock exam | Required |
| POST   | /api/exam/submit              | Submit the mock exam; the server scores the saved answers | Required |
| POST   | /api/exam/{attemptId}/abandon | End the running mock exam without scoring it | Required         |
| GET    | /api/dashboard                | Get dashboard statistics for the logged-in user | Required         |
| GET    | /api/dashboard/recent         | Get the user's 5 most recent scored mock exams  | Required         |
| GET    | /api/statistics/subjects      | Get the user's question mastery by subject (practice and eligible mock exam answers) | Required |
| GET    | /api/statistics/progress      | Get question mastery over time (`weeks` 1–12, default 4) | Required |
| GET    | /api/admin/learners           | List all users (admins first, then students) | Required (ADMIN) |
| GET    | /api/admin/learners/{userId}  | Get one user's progress (`404` if the id doesn't exist) | Required (ADMIN) |
| GET    | /api/admin/stats              | Get question, subject and learner counts, and unhandled feedback | Required (ADMIN) |
| GET    | /api/admin/questions?subjectId={id} | Get a subject's questions, including the correct answer (admin Question Bank) | Required (ADMIN) |
| GET    | /api/admin/questions/{id}     | Get one question, including the correct answer (`404` if unknown) | Required (ADMIN) |
| POST   | /api/admin/questions          | Create a question (201, with `Location` header) | Required (ADMIN) |
| PUT    | /api/admin/questions/{id}     | Replace a question (200)                        | Required (ADMIN) |
| DELETE | /api/admin/questions/{id}     | Delete a question (204)                         | Required (ADMIN) |
| POST   | /api/feedback                 | Send feedback or report a question (201)        | Required         |
| GET    | /api/admin/feedback?type=&handled= | List feedback, newest first (filters optional) | Required (ADMIN) |
| PATCH  | /api/admin/feedback/{id}/handled | Mark feedback as handled or unhandled         | Required (ADMIN) |
| DELETE | /api/users/me                 | Delete own account and all personal data        | Required         |
| DELETE | /api/admin/users/{id}         | Delete a student account                        | Required (ADMIN) |
| PUT    | /api/admin/users/{id}/role    | Promote a participant to ADMIN or demote an ADMIN to STUDENT | Required (ADMIN) |
| POST   | /api/admin/users/{id}/password-reset-link | Create a one-time password reset link to pass on to the user | Required (ADMIN) |

Subject writes are under `/api/admin/subjects`. `/api/subjects` has no write
handlers: an ADMIN write call to it answers
`405 Method Not Allowed`, and STUDENT or anonymous calls are rejected with
`403`/`401` by the security rules before dispatch. Reads stay on
`GET /api/subjects` and `GET /api/subjects/{id}` for any authenticated user.

## Passwords: the rule on every endpoint that sets one

`POST /api/auth/register` (`password`), `POST /api/auth/reset-password`
(`newPassword`) and `PUT /api/users/me/password` (`newPassword`) all use the
same rule:

- required and not only spaces;
- at least 8 characters;
- at most 72 bytes in UTF-8 (BCrypt ignores anything after 72 bytes, so
  longer passwords are rejected, not cut). Letters like å, ä, ö count as 2 bytes.

A password that breaks the rule answers `400`. `PUT /api/users/me/password`
also requires `currentPassword`; a wrong current password answers `400`.
There is no rule about digits or symbols.

## Question management: request and response

`POST /api/admin/questions` and `PUT /api/admin/questions/{id}` accept the same
JSON body:

```json
{
  "questionText": "Which option is correct?",
  "optionA": "First option",
  "optionB": "Second option",
  "optionC": "Third option",
  "optionD": "Fourth option",
  "correctAnswer": "A",
  "explanation": "Optional explanation",
  "imageUrl": "https://example.com/images/questions.jpg",
  "subjectId": 1
}
```

All fields except `explanation` and `imageUrl` are required. Text fields have a
maximum length of 255 characters. `imageUrl` is optional: a complete HTTP(S) URL
to an image hosted elsewhere (at most 1000 characters), or `null`. `PUT` replaces
every field, so an omitted `imageUrl` becomes `null`. `subjectId` must be positive
and refer to an existing subject.
`correctAnswer` must be a single letter `A`-`D` matching the correct option's
position. Invalid input returns 400; a missing
question or subject returns 404. PUT replaces all editable fields, including
clearing the explanation or image URL when omitted. Students receive
`403 Forbidden` on these admin routes, and requests without a token
`401 Unauthorized`.

## Subject management: request and response

`POST /api/admin/subjects` and `PUT /api/admin/subjects/{id}` accept:

```json
{ "name": "Wildlife", "description": "Animals", "includedInMockExam": true }
```

`name` is required. `description` is optional (left out or empty, it is saved
as `""`). Both are limited to 255 characters. `includedInMockExam` says whether
the subject's questions can be picked for a mock exam; left out, it is `true`.
`PUT` replaces all three fields. The subject responses (also from
`GET /api/subjects`) carry `id`, `name`, `description`, `questionCount` and
`includedInMockExam`. `POST` answers `201`,
`PUT` answers `200`, `DELETE /api/admin/subjects/{id}` answers `204`. A duplicate
name or a subject still in use returns `409`, an unknown id `404`.

## Mock exam: request and response

A mock exam is stored as an attempt of type `MOCK_EXAM`, in the same tables as
practice rounds (`attempts` + `attempt_questions`); `attemptId` is the
exam's id in those tables. The server enforces the time limit from the exam's start.

The exam rules follow the real exam and are settings on the server
(`application.properties`, overridable by environment variables): the number of
questions (`app.exam.total-questions`, default 70), the correct answers needed
to pass (`app.exam.pass-correct-answers`, default 60) and the time limit
(`app.exam.time-limit-minutes`, default 60). A change applies to exams started
after it: each exam saves its answer deadline when it starts and its pass/fail
when it is scored, so results already shown don't change. Exams from before
these were saved use the earlier fixed rules (70 questions, 60 correct,
60 minutes + 2 minutes grace).

### `POST /api/exam/start`

No request body. Creates a mock exam for the logged-in user with the configured
number of random questions, stored in the order shown, and returns them without
the correct answers, together with the time limit in minutes. `409 Conflict` if
there are fewer questions than that.

Any mock exam of the same student that is still running (tab closed, abandoned
through the menu, ...) is closed **without scoring it** first, so at most one
mock exam can be open at a time; its answers given within the time limit count
in statistics as usual (see "Counted answers" below). Practice rounds are never
touched by this.

Questions from subjects whose `includedInMockExam` is `false` are left out
(an admin sets this per subject, for example for a subject that introduces the
course and isn't part of the real theory exam). Practice rounds (subject and
random) offer questions from every subject.

```json
{
  "attemptId": 12,
  "questions": [
    { "id": 5, "questionText": "...", "optionA": "...", "optionB": "...", "optionC": "...", "optionD": "...", "imageUrl": null }
  ],
  "timeLimitMinutes": 60
}
```

### `POST /api/exam/{attemptId}/answer`

```json
{ "questionId": 5, "answer": "A" }
```

- Saves one answer as the student gives it (the page calls it on each
  selection), so a lost connection, expired token or closed tab doesn't lose it.
- Answering the same question again **replaces** the earlier answer, until the
  exam is submitted. (Practice is different: each answer is final.)
- `answer` must be `A`, `B`, `C` or `D` (`400` otherwise).
- Response: `204 No Content`. Nothing is said about correct or not before submit.
- `404` if the exam doesn't exist (a practice round's id also gives `404`),
  `403` if it belongs to another user, `409` if the exam is
  already over (see [Errors when the exam is over](#errors-when-the-exam-is-over)),
  `400` if the question isn't part of the exam.

### `POST /api/exam/submit`

```json
{ "attemptId": 12 }
```

- `attemptId` is required and must come from `/api/exam/start`.
- The server scores the answers saved with `/answer`; unanswered questions count
  as not correct. The client sends only the exam's id, no answers or question list.
- Submitting closes the exam (no more answers or submits). Its answers count
  in statistics (see "Counted answers" below).
- `400` if the exam's answer deadline (time limit + 2 minutes grace) has passed: the
  exam is closed, but not scored. Its answers given within the time limit still
  count in statistics as usual (see "Counted answers" below). `409` if the
  exam is already over. Both carry a `code`, see
  [Errors when the exam is over](#errors-when-the-exam-is-over). `403` if it belongs to another user, `404` if it doesn't exist.
- `passed` is `true` only when the exam has the configured number of questions
  and at least the configured number are correct (see `ExamRules` in the
  backend). It is saved with the exam. The frontend shows "Godkänt" /
  "Ej godkänt" based on this flag; it never repeats the numbers.

Response:

```json
{ "totalQuestions": 70, "correctAnswers": 52, "incorrectAnswers": 10, "unanswered": 8, "score": 74, "passed": false }
```

### `POST /api/exam/{attemptId}/abandon`

No request body. Ends the student's running mock exam **without scoring it**:
the attempt is closed (finish time set, `scored` stays `false`), so it can never
be answered or submitted again and never appears as a result or in the mock exam
summary. Its answers given within the time limit count in statistics as usual
(see "Counted answers" below), exactly once no matter how often the exam is
ended afterwards. Used when the student confirms leaving a running exam through
the menu or the browser's back button.

- Response: `204 No Content`.
- `409` if the exam is already over (see
  [Errors when the exam is over](#errors-when-the-exam-is-over)), `403` if it belongs to another user, `404` if it doesn't exist —
  a practice round's id also gives `404`.

### Errors when the exam is over

Error bodies have the shape `{ "code": "...", "message": "..." }`. Clients
should check `code`, not `message`.

| `code`                   | Status | Meaning |
|--------------------------|--------|---------|
| `EXAM_TIME_EXPIRED`      | 400    | Submit only: the answer deadline has passed. This request ended the exam, without a result. |
| `EXAM_ALREADY_SUBMITTED` | 409    | The exam was submitted earlier and has a result. |
| `EXAM_ALREADY_ENDED`     | 409    | The exam ended earlier without a result: abandoned, out of time, or closed because the student started a new one. |

Exams past their deadline are also closed by the server every few minutes, so
a late submit can get `EXAM_ALREADY_ENDED` instead of `EXAM_TIME_EXPIRED`.

On submit, the frontend shows a text of its own for each code, and the exam
page shows the exam as ended.

## Admin learners: request and response

- `GET /api/admin/learners` returns one entry per user with `userId`, `fullName`
  and `role` (`ADMIN` or `STUDENT`): admins first, then students, each group
  sorted by name.
- `GET /api/admin/learners/{userId}` returns one user's progress (student or
  admin) with `userId`, `fullName`, `email`, `createdAt` and:
  - `subjectPerformances` — performance per subject, weakest first (same numbers as `/api/statistics/subjects`); `null` when the student has not shared this category
  - `mockExams` — mock exam summary (count, latest/best score, latest pass/fail), scored mock exams only; `null` when the student has not shared this category
  - `lastActivityAt` — the latest counted answer (practice or mock exam) or mock exam submit **among the shared categories**; `null` if there is none (including when nothing is shared)

Which categories a student shares is described in the next section.

## Result sharing: what course leaders see

Students choose per result category whether course leaders (admins) may see
their results. **Default: private** — both flags are `false` for new students
and for students who existed before this feature, so nobody is shared without
opting in.

Two categories, matching what the admin endpoint actually returns:

- `shareSubjectStatistics` — the per-subject performance in Learner Progress.
  The per-subject statistics count practice answers and mock exam answers
  together, so one flag covers both.
- `shareMockExamResults` — the scored mock exam summary (count, latest/best
  score, pass/fail).

### `GET /api/users/me/result-sharing`

Returns the caller's own choices. The owner comes from the JWT; there is no id
in the URL or body.

```json
{ "shareSubjectStatistics": false, "shareMockExamResults": false }
```

### `PUT /api/users/me/result-sharing`

```json
{ "shareSubjectStatistics": true, "shareMockExamResults": false }
```

- Both fields are required booleans; a missing field answers `400`. The
  response is the persisted state, which is also what the next read returns.
- The owner is always the authenticated user, so no student can read or change
  another student's preferences, whatever the body contains.
- Students always see **all** of their own results (`/api/statistics/subjects`,
  `/api/statistics/progress`, `/api/dashboard`, ...) regardless of these
  choices; only admin reads are filtered.

### How the admin response is filtered

`GET /api/admin/learners/{userId}` is filtered in the backend before the
response DTO is built:

- a category the student has not shared is `null` — never an empty list or a
  zero-filled summary that could be misread as "no performance";
- `lastActivityAt` is derived only from shared categories, so hidden answers
  cannot leak through a timestamp;
- hidden categories are not read from the database at all.

No other admin endpoint returns individual student results (`GET
/api/admin/learners` is names and roles only, `GET /api/admin/stats` is
counts). These are technical controls only; they do not by themselves
guarantee GDPR compliance.

## Statistics: what the numbers count

The statistics are calculated from the stored answers (`attempts`,
`attempt_questions`), with one shared rule for which answers count.

- **Counted answers:** every answered practice question, and every answer a
  student gave **within a mock exam's time limit** (up to its answer
  deadline: start + time limit + 2 minutes grace) — no matter whether the exam ends as a scored result
  (submitted in time) or without one (abandon, late submit `400`,
  closed by starting the next exam, or ended by the backend after its
  deadline). Such an answer counts exactly once, no matter how often or
  through which path the exam is ended afterwards; answers given after the
  limit don't count, and an exam that is still open counts nothing yet.
  A mock exam nobody ends (tab closed, connection lost) is ended without a
  result by the backend once its deadline has passed: when the backend
  starts, and then every 5 minutes while it runs. Unanswered questions are not counted as answers (in a
  scored mock exam's score they count as not correct).
- **Per subject** (`/api/statistics/subjects`, `subjectPerformances` in
  `/api/admin/learners/{userId}`): `mastered` counts each question whose
  latest counted answer is correct; `total` is every question currently in
  that subject, including unanswered questions; `answered` is the number of
  questions in the subject answered at least once (a question answered three
  times counts once); `percentage` is mastered ÷ total, rounded (0 when the
  subject has no questions). Subjects with no answers are included with zero
  mastered. Student and admin values use the same calculation.

  ```json
  { "subjectId": 3, "subjectName": "Ekologi", "mastered": 12, "total": 24, "answered": 15, "percentage": 50 }
  ```
- **Progress over time** (`/api/statistics/progress?weeks=N`): the last `N`
  calendar weeks (Monday–Sunday), the current week included; `N` is 1–12
  (default 4, values outside are clamped). Up to 4 weeks there is one point
  per calendar day; above that one point per week, dated the week's last day
  (the current week: today). Oldest first. `date` is the day, `mastered` is
  the number mastered at that day's end, `total` is the current question bank
  size, `percentage` is mastered ÷ total, rounded, and `practised` is `true`
  when the student gave a counted answer that day (for a weekly point: that
  week). Days without answers keep the previous state. The denominator is
  current because the schema does not record historical bank sizes. A student
  with no counted answers or an empty question bank gets no points.

  ```json
  { "date": "2026-11-23", "percentage": 28, "mastered": 28, "total": 100, "practised": true }
  ```
- **Dashboard** (`/api/dashboard`): from scored mock exams, `mockExams` (how
  many) and the best one (highest score; on a tie the newest):
  `bestCorrectAnswers` of `bestTotalQuestions`, and `bestPassed`. Without
  exams: 0, 0 and `false`.

  ```json
  { "mockExams": 24, "bestCorrectAnswers": 63, "bestTotalQuestions": 70, "bestPassed": true }
  ```
- **Recent activity** (`/api/dashboard/recent`): the 5 most recent scored mock
  exams, newest first. `id` is the exam's attempt id; `score` is correct ÷
  total questions, rounded; `passed` is the exam's pass/fail (as on the
  result page).

  ```json
  [{ "id": 12, "correctAnswers": 52, "totalQuestions": 70, "score": 74, "passed": false, "completedAt": "2026-12-05T10:15:00" }]
  ```

## Practice rounds: request and response

Practice rounds are stored per question. The server checks each answer, so
the client never gets the correct answers in advance and never sends its own score.

### `POST /api/practice/attempts`

```json
{ "subjectId": 2 }
```

Starts a round with all questions of the subject, in random order. The order is
shuffled once at start and stays the same for the whole round. Response (no `correctAnswer` or `explanation`):

```json
{
  "attemptId": 10,
  "subjectName": "Viltvård",
  "questions": [
    { "id": 8, "questionText": "...", "optionA": "...", "optionB": "...", "optionC": "...", "optionD": "...", "imageUrl": null }
  ]
}
```

- `400` if `subjectId` is missing, `404` if the subject doesn't exist, `409` if it has no questions.
- Starting a round (either start endpoint) closes the student's earlier unfinished practice round (one open practice round per student).

### `POST /api/practice/attempts/random`

No request body. Starts a random practice round: the server picks up to
**20 questions** at random from the whole question bank, across all subjects.
The questions are spread over as many subjects as the round size allows (a
subject with many questions can't fill the round alone), each question appears
at most once, and the order is random. When the round has room for a second
question from some subjects, which subjects get it varies from round to round. A smaller bank gives a shorter round.

Response has the same shape as `/api/practice/attempts`, but `subjectName` is
`null`, because a random round mixes subjects:

```json
{
  "attemptId": 11,
  "subjectName": null,
  "questions": [
    { "id": 8, "questionText": "...", "optionA": "...", "optionB": "...", "optionC": "...", "optionD": "...", "imageUrl": null }
  ]
}
```

- `409 Conflict` if the question bank is empty.
- The round is answered and finished exactly like a subject round: `/answers`
  saves and checks each answer (attributed to that question's subject in the
  statistics), `/finish` returns the totals.

### `POST /api/practice/attempts/weak`

No request body. Starts a round with the student's **weak questions**: the
questions whose latest counted answer is wrong (the opposite of mastered on
the Statistics page, with the same rule for which answers count). Questions
the student has never answered are not weak. The server picks up to **20**
of them at random, from all subjects, so a subject with many weak questions
gets more of the round.

Response has the same shape as `/api/practice/attempts/random`
(`subjectName` is `null`).

- `409 Conflict` if the student has no weak questions (no results yet, or
  every answered question mastered).
- The round is answered and finished exactly like a subject round.

### `POST /api/practice/attempts/{id}/answers`

```json
{ "questionId": 8, "chosenOption": "A" }
```

Response:

```json
{ "correct": false, "correctOption": "B", "explanation": "..." }
```

- `chosenOption` must be `A`, `B`, `C` or `D` (otherwise `400`). `explanation` may be `null`.
- `403` if the round belongs to another user, `409` if the round is finished or the question was already answered, `400` if the question isn't part of the round.

### `POST /api/practice/attempts/{id}/finish`

No request body. Response:

```json
{ "correctAnswers": 5, "answeredQuestions": 6, "totalQuestions": 7 }
```

- `totalQuestions` is all questions in the round, `answeredQuestions` how many were answered (skipped questions are not counted, nothing is subtracted).
- A round that was answered at least once is also saved for the statistics, counting only the answered questions (e.g. 5 of 6, not 5 of 7).
- `409` if the round is already finished, `403` if it belongs to another user.

## Feedback: request and response

`POST /api/feedback` (any logged-in user) accepts:

```json
{ "type": "QUESTION", "text": "Fel svar markerat som rätt", "questionId": 12 }
```

- `type` is `QUESTION`, `APP` or `OTHER` (required). `text` is required, at
  most 2000 characters; spaces around it are removed.
- `questionId` is optional and only allowed with `type` `QUESTION`; another
  type gives `400`, an unknown question `404`.
- Answers `201` with no body. One user can send at most 20 items in 24 hours;
  after that the answer is `429`.

`GET /api/admin/feedback` returns items newest first. Optional filters:
`type` (`QUESTION`, `APP`, `OTHER`) and `handled` (`true`/`false`); an unknown
value gives `400`.

```json
[{ "id": 3, "type": "QUESTION", "text": "Fel svar markerat som rätt",
   "createdAt": "2026-11-06T10:15:00", "handled": false,
   "questionId": 12, "questionText": "Vilket djur ..." }]
```

- The sender is stored but never returned, so admins can't see who sent it.
- `questionText` is the question's text when it was reported. `questionId` is
  `null` if the question has been deleted since.

`PATCH /api/admin/feedback/{id}/handled` accepts `{ "handled": true }` (or
`false` to undo) and returns the updated item; unknown id `404`.

`GET /api/admin/stats` also returns `unhandledFeedbackCount`.

**Authentication notes:**

- `401 Unauthorized` — the JWT is missing, expired, or invalid.
- `401 Unauthorized` with a body — the JWT is valid, but its account has been deleted (see "Account Deletion" below).
- `403 Forbidden` — the user is logged in but not authorized for this endpoint.
- `401` from `/api/auth/login` means wrong credentials, not session expiry.
- **Sliding session:** a JWT is valid for 14 days. Any authenticated
  response may include an `X-Refreshed-Token` header containing a fresh JWT,
  valid for 14 days from that request. It is sent when the current token is
  more than about 5.6 hours old (1/60 of the token lifetime). Clients should
  replace their stored token with it. Users are therefore logged out
  **about 14 days** after their last request. The backend exposes this
  header via CORS (`Access-Control-Expose-Headers`) so the browser can read
  it.


## Account Deletion (GDPR): request and response

Both endpoints take the password of the logged-in user as re-authentication:

```json
{ "password": "current_password_here" }
```

Error bodies have the shape `{ "code": "...", "message": "..." }`. `code` is
there only for the cases listed below; clients should check `code`, not
`message`. Other errors have only `message`.

| `code`           | Status | Meaning |
|------------------|--------|---------|
| `WRONG_PASSWORD` | 400    | The password is wrong, or the account has no password login (e.g. Google login only), so it can't be confirmed. |
| `LAST_ADMIN`     | 409    | The caller is the only administrator and can't delete their own account. |
| `ACCOUNT_DELETED`| 401    | The token is valid, but its account has been deleted. |

### `DELETE /api/users/me`
Deletes the logged-in user's account and all personal data (attempts and
answers). Feedback is kept but de-linked from the user.

- **204 No Content**: Success.
- **400 Bad Request**: `code: "WRONG_PASSWORD"`; or, without `code`, the body
  is missing, not valid JSON, or `password` is blank.
- **401 Unauthorized**: No (valid) token, or `code: "ACCOUNT_DELETED"`.
- **409 Conflict**: `code: "LAST_ADMIN"`. Checked under a lock, so two
  administrators deleting their accounts at the same time cannot leave the
  system without an administrator.

### `DELETE /api/admin/users/{id}`
Admin-only endpoint to delete a student account. The password is the acting
administrator's own. Admin accounts cannot be deleted via this endpoint.

- **204 No Content**: Success.
- **400 Bad Request**: `code: "WRONG_PASSWORD"`; or, without `code`, the body
  is missing, not valid JSON, or `password` is blank.
- **401 Unauthorized**: No (valid) token, or `code: "ACCOUNT_DELETED"`.
- **403 Forbidden**: The caller is not an administrator, or the target is an admin.
- **404 Not Found**: The user doesn't exist.

### Requests after deletion
The token of a deleted account stops working on the next request. Every
authenticated endpoint then answers `401` with:

```json
{ "code": "ACCOUNT_DELETED", "message": "This account has been deleted." }
```

An ordinary `401` (token missing, expired or invalid) has no body.

_Used by the participant detail page (Admin → Deltagare → name). The confirmation naming
the participant and the danger-zone styling are frontend-only._

## Role changes (promote / demote / step down): request and response

### `PUT /api/admin/users/{id}/role`
Admin-only endpoint that changes a user's role.

Request body:
```json
{ "role": "ADMIN" }
```
`role` must be `"ADMIN"` or `"STUDENT"`; anything else (including a missing
body field) is `400 Bad Request`.

**Stepping down:** an administrator can make themselves a participant, as long
as another administrator remains. Because they lose admin access right away,
they confirm with their own password:
```json
{ "role": "STUDENT", "password": "current_password_here" }
```
`password` is only checked when the target is the caller; other changes don't
need it.

- **200 OK**: Success, returns the updated summary.
  ```json
  { "userId": 7, "fullName": "Anna Andersson", "role": "ADMIN" }
  ```
- **400 Bad Request**: The body is missing or the role is not `ADMIN`/`STUDENT`;
  or, when stepping down, `code: "WRONG_PASSWORD"` (the password is wrong or
  missing, or the account has no password login).
- **401 Unauthorized**: No (valid) token.
- **403 Forbidden**: The caller is not an administrator.
- **404 Not Found**: The id doesn't exist.
- **409 Conflict**: The change is refused by a business rule —
  - the **last administrator** would be demoted, also by stepping down
    (checked under a lock, so concurrent demotions cannot leave the system
    without an admin); this answer has `code: "LAST_ADMIN"`,
  - the user already has the requested role.

The acting administrator is taken from the token, never from the request body.

**Immediate effect:** a JWT only identifies the user (the email as subject, plus
issue and expiry times) and holds no role, so the authority on every
request is read from the database (`UserExistsJwtAuthenticationConverter`). A
demoted administrator loses `/api/admin/**` access with their very next request
— no re-login or token expiry needed — while the same token keeps working for
regular endpoints (`GET /api/admin/...` answers `403`, `GET /api/users/me`
still answers `200`). Promotions work the same way in reverse with a fresh
request.

_Used by the role section on the participant detail page (Admin → Deltagare →
name): a confirmation dialog naming the participant; on your own page, a
step-down dialog that asks for your password and then leaves the admin views.
The list page re-reads roles (admins first) the next time it is opened._

## Password reset request: rate limit

### `POST /api/auth/forgot-password`
Always answers `200` with the same message, whether or not the address has an
account and whether or not a limit was hit. A reset email is only sent within
these limits: per address at least 60 seconds between requests and at most 3
requests in 24 hours (addresses trimmed and lower-cased), and at most 10 reset
emails per hour for the whole app. A limited request creates no token and sends
no email; an email that fails to send doesn't count, so the user can retry at once.
The email is sent in the background after the answer, so the answer takes about the
same time whether or not an email goes out.

## Password reset: invalid links

### `POST /api/auth/reset-password/check`
Checks a reset token before the user types a new password. The token is not
used up. It goes in the body, not the URL, so it stays out of access logs.

Request body:
```json
{ "token": "the 43-character token from the link" }
```

- **204 No Content**: The token works.
- **400 Bad Request**: `code: "INVALID_RESET_TOKEN"` when the token is unknown,
  expired or already used; without a code when the body or token is missing.

`POST /api/auth/reset-password` answers an unknown, expired or used token the
same way (400 with `code: "INVALID_RESET_TOKEN"`), so the reset page can tell it
apart from other 400s such as a too short password.

_Used by the reset password page: it checks the link when the page opens and
shows the "invalid link" message at once instead of the form._

## Password reset link from an administrator: request and response

### `POST /api/admin/users/{id}/password-reset-link`
Admin-only endpoint for when the password reset email does not reach the user.
It creates the same kind of one-time reset link as "Glömt lösenord?", but
returns it to the administrator instead of emailing it. No request body.

- **200 OK**: Success, returns the link and when it expires.
  ```json
  {
    "link": "https://example.com/reset-password#token=...",
    "expiresAt": "2026-12-08T13:00:00Z"
  }
  ```
- **400 Bad Request**: The account has no password login.
- **401 Unauthorized**: No (valid) token.
- **403 Forbidden**: The caller is not an administrator.
- **404 Not Found**: The id doesn't exist.

The link works for 30 minutes and only once, and it replaces any earlier reset
link the user has (also an emailed one). The user opens it and chooses their
own new password on the normal reset page (`POST /api/auth/reset-password`),
so the administrator never sets or sees the password. Only a hash of the
token is stored.

_Used by the "Hjälp att logga in" section on the participant detail page
(Admin → Deltagare → name): a confirmation dialog, then the link with its
expiry time, a copy button and a button that opens the administrator's own
mail program with the link filled in._

## Roles

Users have a role: `STUDENT` (default for new registrations) or `ADMIN`. Endpoints under `/api/admin/**` require `ADMIN`.
