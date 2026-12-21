# hunter-exam-trainer
A Progressive Web App (PWA) for practicing the Swedish Hunter Exam theory test (Jägarexamen).

## Contents

- [Project Overview](#project-overview)
- [Project Objectives](#project-objectives)
- [Technology Stack](#technology-stack)
- [Prerequisites](#prerequisites)
- [First-Time Setup](#first-time-setup)
  - [Optional: Google Login](#optional-google-login)
  - [Password recovery email (SMTP)](#password-recovery-email-smtp)
  - [Running the Backend Tests](#running-the-backend-tests)
  - [Running the Frontend Tests](#running-the-frontend-tests)
- [Troubleshooting](#troubleshooting)
- [Project Structure](#project-structure)
- [Authentication](#authentication)
- [Main API Endpoints](#main-api-endpoints)
- [Current Features](#current-features)
- [Test Data](#test-data)
- [Development Notes](#development-notes)
- [Deploying a Test Version](#deploying-a-test-version)
  - [Environment Variables](#environment-variables)
  - [Known Limitations](#known-limitations)
  - [Before a Real Launch](#before-a-real-launch)
- [Current Project Status](#current-project-status)
- [Future Work](#future-work)
- [Git Workflow](#git-workflow)

---

## Project Overview

JägarQuizzen is a web and mobile-friendly application designed to help users prepare for the Swedish Hunter Theory Examination (Jägarexamen).

See [Current Features](#current-features) for what the app can do.

The project is built as a Progressive Web App (PWA), allowing it to run on desktop, tablet, and mobile devices.

---

## Project Objectives

The project's objectives, scope and deliverables are described in the project plan, `docs/Project/Project Plan.md`.

---

## Technology Stack

### Frontend

- React
- TypeScript
- Vite
- React Router
- CSS
- Lucide React (icons)
- i18next / react-i18next (all texts in translation files)
- Progressive Web App (PWA) with vite-plugin-pwa
- Vitest and React Testing Library (tests)

### Backend

- Java
- Spring Boot
- Spring Web
- Spring Data JPA
- Spring Security
- JWT Authentication
- Bean Validation
- Maven
- JUnit (tests)
- Docker (backend image for deployment)

### Database

- PostgreSQL

### Development Tools

- IntelliJ IDEA
- Git
- GitHub
- Postman

---

## Prerequisites

Before running the project, make sure the following are installed:

- JDK 25 (required for the backend)
- Maven: no install needed, the repo includes the Maven wrapper (`backend/mvnw`),
  which downloads the right Maven version itself
- Node.js 22.12 or newer (the current LTS is recommended); the frontend's tools
  (Vite, Vitest, ESLint) do not run on older versions
- npm (comes with Node.js)
- Docker (recommended, to run PostgreSQL), or a locally installed PostgreSQL
- Git
- IntelliJ IDEA (recommended)
- Postman (optional, for API testing)

You can verify the installations using:

```bash
java -version
cd backend && ./mvnw -version && cd ..
node -v
npm -v
docker --version     # with the Docker option
psql --version       # only with a locally installed PostgreSQL
git --version
```

Both `java -version` and `./mvnw -version` must report Java 25 (on Windows
PowerShell/cmd, use `mvnw.cmd -version`). Set `JAVA_HOME`
to your JDK 25 installation and put its `bin` directory on `PATH`, then reopen
your terminal. The Maven build requires JDK 25 or newer, and the Spring Boot parent derives
the compiler release from `java.version` in `backend/pom.xml`.

**On Linux** (tested on Linux Mint 22.3 / Ubuntu 24.04):

- **JDK 25:** install with [SDKMAN](https://sdkman.io/)
  (`sdk install java 25.x.x-tem`, Temurin). SDKMAN also sets `JAVA_HOME` and
  `PATH`; open a new terminal afterwards.
- **Node.js:** install with [nvm](https://github.com/nvm-sh/nvm)
  (`nvm install --lts`), which also installs npm.
- **Docker:** install Docker Engine from Docker's own apt repository (see
  Docker's "Install Docker Engine on Ubuntu" guide; on Linux Mint the Ubuntu
  packages work). Then run `sudo usermod -aG docker $USER` and restart the
  computer, so `docker` works without `sudo`.

In IntelliJ, import `backend/pom.xml` as a Maven project and set:

- Project SDK and backend module SDK: JDK 25; language level: SDK default (25).
- Maven importer JDK and Maven runner JRE: JDK 25 (or Project SDK).
- Spring Boot and test run configurations: JDK 25 (or Project SDK).

The **Spring Boot** run configuration type is only in IntelliJ's paid
subscription. In the free IntelliJ (2025.3 and later), create an
**Application** run configuration instead: module `backend`, main class
`com.hunterexam.backend.BackendApplication`. It has the same
**Environment variables** field.

Reload the Maven project after changing these settings. When switching JDKs,
run `./mvnw clean test` from `backend` to remove stale compiled classes. If IntelliJ
has built classes into its own output directory, use **Build → Rebuild Project**
as well. The Docker build and runtime also use Java 25. Personal IDE settings
should not be committed.

---

## First-Time Setup

Follow these steps when setting up the project on a new computer:

**Local environment variables at a glance.** The backend reads these from its IntelliJ
Run/Debug configuration (Spring Boot does not read `.env` files). The steps below explain each one.

Without IntelliJ: in a terminal, set the variables in the same shell and start the backend
from `backend` with `./mvnw spring-boot:run` (bash: `export DB_USERNAME=...`; PowerShell:
`$env:DB_USERNAME="..."`). In VS Code with the Java extensions, put them in the `env` block of
the backend's launch configuration (`.vscode/launch.json`, which git ignores, so it stays on
your own computer).

| Variable | Required? | Example | Details |
|----------|-----------|---------|---------|
| `DB_URL` | No, defaults to `jdbc:postgresql://localhost:5432/hunter_exam` | | [Step 3](#3-configure-database-credentials) |
| `DB_USERNAME` | Yes | `postgres` | [Step 3](#3-configure-database-credentials) |
| `DB_PASSWORD` | Yes | Your PostgreSQL password | [Step 3](#3-configure-database-credentials) |
| `JWT_SECRET` | Yes, at least 32 characters | Output of `openssl rand -base64 32` | [Step 4](#4-configure-jwt-secret) |
| `ADMIN_EMAIL` | Recommended: without it, no admin account is created | `admin@example.com` | [Step 4](#4-configure-jwt-secret) |
| `ADMIN_PASSWORD` | Recommended, together with `ADMIN_EMAIL` | A password you choose | [Step 4](#4-configure-jwt-secret) |
| `GOOGLE_LOGIN_ENABLED`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | No, Google login is off by default | | [Optional: Google Login](#optional-google-login) |
| `MAIL_*` | No, local defaults work | | [Password recovery email](#password-recovery-email-smtp) |

### 1. Clone the repository

Clone the repository and open the project in IntelliJ IDEA.
```bash
git clone <repository-url> 
cd hunter-exam-trainer
````

### 2. Create the PostgreSQL database

**Option A: Docker (recommended).** This starts PostgreSQL in a container and creates the `hunter_exam` database automatically:

```bash
docker run -d --name hunter-exam-postgres --restart unless-stopped -e POSTGRES_USER=<user> -e POSTGRES_PASSWORD=<password> -e POSTGRES_DB=hunter_exam -p 5432:5432 postgres:16
```

Replace `<user>` and `<password>` including the `< >` (in bash, `<` means
"read from a file", so the command fails if they are left in). Put the
password in single quotes if it contains special characters, e.g.
`POSTGRES_PASSWORD='my$ecret'`. `--restart unless-stopped` starts the
container again after a reboot; without it, run `docker start hunter-exam-postgres`
after each restart.

If port 5432 is already in use on your computer, map another host port (e.g. `-p 5433:5432`) and set `DB_URL=jdbc:postgresql://localhost:5433/hunter_exam` (see Environment Variables below).

**Option B: Local PostgreSQL installation.** Create the database used by the backend:

```sql
CREATE DATABASE hunter_exam;
```

The database name must match the configuration in:

```
backend/src/main/resources/application.properties
```

The current configuration uses:

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/hunter_exam}
```

This means: use the `DB_URL` environment variable if it is set, otherwise connect to local PostgreSQL on port 5432.

### 3. Configure Database Credentials

The application does not store the PostgreSQL username and password directly in `application.properties`.
The following environment variables must be configured:

```
DB_USERNAME
DB_PASSWORD
```

For example, when running the backend from IntelliJ IDEA, these can be added under:

**Run → Edit Configurations → Environment Variables**

The values should match the PostgreSQL account used on the local computer (or the `POSTGRES_USER`/`POSTGRES_PASSWORD` given to the Docker container).

### 4. Configure JWT Secret

The application also requires the following environment variable:

```
JWT_SECRET
```
The application uses a JWT secret for creating and validating authentication tokens.

The secret must be at least 32 characters (256 bits) long, otherwise the backend will fail to start with a `WeakKeyException`.

Each developer should create their **own local JWT secret**. The secret should not be committed to GitHub or shared in the repository.

Add the following environment variable to the backend Run/Debug configuration in IntelliJ IDEA:

```
JWT_SECRET=<your-generated-secret>
```

A Base64-encoded secret can be generated using the terminal:

```
openssl rand -base64 32
```

Copy the generated value and use it as the value of `JWT_SECRET`.

For example:
```
JWT_SECRET=generated-value-goes-here
```

In IntelliJ IDEA:

1. Open Run → Edit Configurations.
2. Select the backend run configuration (Spring Boot, or Application in the free IntelliJ).
3. Find Environment variables.
4. Add JWT_SECRET, ADMIN_EMAIL, and ADMIN_PASSWORD.
5. For `JWT_SECRET`, paste the value generated above. For `ADMIN_EMAIL` and
   `ADMIN_PASSWORD`, choose your own: they are the login for your local admin account.
6. Apply the changes and restart the backend.

On startup, the backend creates an admin account with `ADMIN_EMAIL` and `ADMIN_PASSWORD`
only if the database has no admin yet. If an admin already exists, changing `ADMIN_EMAIL` or
`ADMIN_PASSWORD` later has no effect: change the password in the app (Profil, or "Glömt
lösenord" on the login page); an existing admin's email can only be changed in the database.
If the variables are missing, the backend still starts and logs a warning, but no admin is
created.

The JWT secret is used only by the local backend and should not be added to `application.properties` or committed to GitHub.

**Do not commit the JWT secret to GitHub.**

### Optional: Google Login

Google login is **off by default**, and the backend starts without any Google keys. To turn it on, add these environment variables to the backend Run/Debug configuration:

```
GOOGLE_LOGIN_ENABLED=true
GOOGLE_CLIENT_ID=<client-id-from-google-cloud-console>
GOOGLE_CLIENT_SECRET=<client-secret-from-google-cloud-console>
```

The client ID and secret come from registering the app in Google Cloud Console. When Google login is off, the "Continue with Google" button shows a "not configured yet" message.

**Google login doesn't complete yet.** After signing in with Google, the backend redirects to
`/oauth2/redirect?code=...`, but the frontend page reads a `token` parameter and never calls
`POST /api/auth/oauth2/exchange`, so the user ends up back on the login page. Setting the
variables above is not enough until the frontend exchanges the code for a token.

**Do not commit the Google client secret to GitHub.**

### Password recovery email (SMTP)

The backend uses Spring Boot Mail and SMTP. Set these variables in the backend's
IntelliJ Run Configuration or hosting environment, never in frontend `VITE_*`
variables or committed files.

| Variable | Purpose | Local default / safe production example |
|----------|---------|-----------------------------------------|
| `MAIL_HOST` | SMTP server | `localhost` / `smtp.example.com` |
| `MAIL_PORT` | SMTP port | `1025` / `587` (STARTTLS) |
| `MAIL_USERNAME` | SMTP login | Empty / `<smtp-username>` |
| `MAIL_PASSWORD` | SMTP password or provider app password | Empty / `<smtp-app-password>` |
| `MAIL_FROM` | Authorized sender address | `no-reply@hunterexam.local` / `no-reply@example.com` |
| `MAIL_SMTP_AUTH` | Enable SMTP authentication | `false` / `true` |
| `MAIL_STARTTLS_ENABLED` | Enable and require STARTTLS | `false` / `true` |
| `FRONTEND_URL` | Trusted frontend base URL for reset links | `http://localhost:5173` / `https://app.example.com` |
| `PASSWORD_RESET_MAX_EMAILS_PER_HOUR` | App-wide cap on reset emails per hour; keep it below the mail plan's quota | `10` / `10` (Brevo free plan: 300 per day) |

For local development, run Mailpit to capture email without external delivery:

```bash
docker run --rm --name hunter-exam-mailpit -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit
```

Start the backend with the local defaults, request a link using Forgot Password,
and open the email at `http://localhost:8025`. Follow the link, enter and confirm
a new password, then log in. Restart the backend after changing its environment.
Production needs an SMTP provider, authorized sender and any required domain
verification, authentication, STARTTLS, and an HTTPS `FRONTEND_URL`. The test
deployment setup uses Brevo: see [Password Reset Email (Brevo)](#password-reset-email-brevo). Configure
`APP_CORS_ALLOWED_ORIGINS` and `VITE_API_BASE_URL` as usual. The frontend host must
serve its SPA at `/reset-password` (rewrite unknown paths to `index.html`; the test
deployment does this with `frontend/vercel.json`).

Both endpoints are public and accept JSON:

- `POST /api/auth/forgot-password`: `{"email":"student@example.com"}`.
  All valid addresses receive HTTP 200 with
  `{"message":"If an eligible account exists for that email, a password reset link has been sent."}`.
  This includes unknown addresses, Google-only accounts and mail delivery failures.
- `POST /api/auth/reset-password`: `{"token":"<token-from-email>","newPassword":"<new-password>"}`.
  HTTP 200: `{"message":"Password reset successfully. You can now log in."}`.
  Invalid, expired or consumed links return HTTP 400 with
  `{"message":"Reset link is invalid, expired, or already used. Please request a new reset link."}`.
  Input validation also returns HTTP 400 with `{"message":"..."}`. Passwords must
  have at least eight characters, matching registration, and at most 72 UTF-8
  bytes (BCrypt's input limit).

Tokens contain 256 random bits, expire after 30 minutes, and are stored only as
SHA-256 hashes. A new request replaces the previous link. Password update and
token consumption share a locked database transaction. Links use a URL fragment
to keep tokens out of HTTP access logs and referrers; the reset page removes the
fragment from the address bar. Do not enable SMTP message debugging or Hibernate
bind-parameter logging in production. The email is sent in the background after
the request has been answered, so a delivery failure never reaches the client: it
logs only a generic warning, and the unsent link is cancelled. Use SMTP provider
monitoring to investigate delivery issues.

The existing Hibernate `ddl-auto=update` adds three columns to `users`:
`password_login_enabled` (default true), `password_reset_token_hash` (nullable,
unique, 64 characters), and `password_reset_expires_at` (nullable timestamp).
No new migration framework or token table is needed.

**Classify existing Google-only accounts before exposing password recovery.**
The previous implementation stored random BCrypt passwords for Google users
without recording their account type, so their origin cannot be inferred from
the hash. Existing users default to password-enabled to preserve normal accounts.
Identify known Google-only accounts from your account records and mark them:

```sql
UPDATE users SET password_login_enabled = false,
    password_reset_token_hash = NULL, password_reset_expires_at = NULL
WHERE email IN ('<known-google-only-email>');
```

New Google-only accounts are marked automatically. Google sign-in for an existing
password account preserves recovery eligibility. A password reset does not end
existing logins: their JWTs stay valid until they expire, about 14 days after
their last request. SMTP is synchronous, so response times can vary; deployments should
rate-limit recovery requests at their ingress. Response statuses and bodies never
disclose account existence.

Backend tests use H2 and mocked email boundaries; they need no external database
or mail server. With Java 25, run `cd backend` then `./mvnw test` (PowerShell/cmd:
`mvnw.cmd test`; in Git Bash on Windows, use `./mvnw test`); see [Running the Backend Tests](#running-the-backend-tests). For the frontend run `npm ci` and `npm run build` from `frontend`,
then run the frontend tests as described under [Running the Frontend Tests](#running-the-frontend-tests).

### 5. Start the Backend

Open the `backend` project/module in IntelliJ IDEA and run the Spring Boot application.

The backend runs on:

```
http://localhost:8080
```

On the first successful startup, the application automatically creates/updates the required database tables through JPA.


### 6. Initial Data

The project contains initial subject and question data in:

```
backend/src/main/resources/data/subjects.json
backend/src/main/resources/data/questions.json
```

`DataInitializer` loads this data automatically when the corresponding database table is empty.

- The subjects are loaded from `subjects.json`.
- Questions are loaded from `questions.json` and linked to subjects using the subject name.

For example, if a question contains:

```json
{
  "subject": "Jaktetik"
}
```

the initializer looks for the subject named `Jaktetik` in the database.

If the subject cannot be found, the backend will report:

```
Subject not found: <subject name>
```

> **Important:** The seed data is only inserted when the corresponding table is empty. If the database already contains subjects or questions, starting the application will not reload or replace the existing data.

### 7. Start the Frontend

Navigate to the frontend directory:

```bash
cd frontend
```

Install the dependencies:

```bash
npm install
```

Start the development server:

```bash
npm run dev
```

The frontend normally runs on:

```
http://localhost:5173
```

Open the address in a browser.

### Running the Backend Tests

The backend tests use JUnit 5, Mockito and Spring Boot Test. They run on an
in-memory H2 database with test-only settings, so no PostgreSQL, environment
variables or mail server are needed. From the `backend` directory:

```bash
./mvnw test                                   # all backend tests
./mvnw test -Dtest=ExamServiceTests            # one test class
./mvnw test -Dtest=ExamServiceTests#methodName # one test method
```

In PowerShell or cmd, use `mvnw.cmd` instead of `./mvnw`, and in PowerShell quote the
option: `-D"test=ExamServiceTests"`. In Git Bash, `./mvnw` works as shown, even on Windows. In IntelliJ, click
the green run arrow next to a test class or method.

Tests live in `backend/src/test/java/`, in the same packages as the classes they
test (`ExamService` → `ExamServiceTests`). Shared test settings are in
`backend/src/test/resources/application-test.properties`; tests that start
Spring activate them with `@ActiveProfiles("test")`. See
`docs/Testing/00-Test-Plan.md` for how testing is organised.

### Running the Frontend Tests

The frontend tests use Vitest and React Testing Library. They mock the backend,
so no server or database needs to be running. From the `frontend` directory
(after `npm install`):

```bash
npx vitest run
```

`npm test` does the same but keeps watching for changes and re-runs the tests.
Tests live in `frontend/src/__tests__/`, mirroring the folders under `src/`, and
are named `*.test.tsx`. See `docs/Testing/00-Test-Plan.md` for how testing is
organised.

## Troubleshooting

### Quick checks

- Make sure the backend starts successfully.
- Make sure the frontend starts successfully.
- Verify that PostgreSQL is running.
- Check that the required environment variables are configured.
- Test login before testing protected functionality.
- If using a new database, allow `DataInitializer` to load the initial subjects and questions.
- Keep the JSON question data and subject names consistent.

### Backend does not start

Check:

- Java version
- `./mvnw -version` reports Java 25
- PostgreSQL is running (`docker ps` shows the container as `Up`)
- PostgreSQL database `hunter_exam` exists
- `DB_USERNAME` is configured
- `DB_PASSWORD` is configured
- `JWT_SECRET` is configured

**`Illegal base64 character: '\'`** (bean `jwtSecretKey` in `SecurityConfig`):
the `JWT_SECRET` value contains a backslash. This can happen when environment
variables are copied from one IntelliJ run configuration to another (IntelliJ
may add `\` before `=`). Remove the backslash, or generate a new secret with
`openssl rand -base64 32`.

**Normal startup messages:** `No JTA platform available` is an INFO message
from Hibernate, not an error. Look for `Started BackendApplication` near the
end of the log; if it is missing, the real cause is in the last `Caused by:`
line.

### Database connection error

Check the configuration:

```
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/hunter_exam}
spring.datasource.username=${DB_USERNAME}
spring.datasource.password=${DB_PASSWORD}
```

Make sure the PostgreSQL server is running, the port matches (`DB_URL` if not 5432) and the credentials are correct.

**`Connection to localhost:<port> refused`:** often a `DB_URL` copied from
another computer that used a different port. If your container uses the
README's `-p 5432:5432`, remove `DB_URL` from the run configuration; the
default already points to port 5432.

### Questions or subjects are not loaded

Check that these files exist:

```
backend/src/main/resources/data/subjects.json
backend/src/main/resources/data/questions.json
```

Remember that `DataInitializer` only loads data when the corresponding table is empty.

Also make sure that every subject referenced by `questions.json` exists in `subjects.json`.

### Frontend cannot connect to backend

Make sure both applications are running:

```
Frontend: http://localhost:5173
Backend:  http://localhost:8080
```

Also check the browser console and backend logs for errors.

## Project Structure

The project is divided into frontend and backend modules.

```
hunter-exam-trainer/
│
├── backend/
│   └── src/
│       └── main/
│           ├── java/
│           │   └── com/hunterexam/backend/
│           │       ├── config/
│           │       ├── controller/
│           │       ├── dto/
│           │       ├── entity/
│           │       ├── repository/
│           │       ├── security/
│           │       └── service/
│           │
│           └── resources/
│               ├── data/
│               │   ├── subjects.json
│               │   └── questions.json
│               └── application.properties
│
├── frontend/
│   └── src/
│       ├── api/
│       ├── components/
│       ├── hooks/
│       ├── i18n/
│       ├── pages/
│       ├── routes/
│       ├── services/
│       ├── styles/
│       ├── types/
│       └── utils/
│
├── docs/
├── question-bank/
├── README.md
└── ...
```

## Authentication

The application uses JWT-based authentication.

### Registration

Users can register with:

- Full name
- Email
- Password

Passwords are stored using BCrypt hashing.

### Login

After successful login, the backend returns a JWT token.

The frontend stores the token in local storage and sends it with authenticated API requests using:

​```
Authorization: Bearer <token>
​```

### Protected Routes

Authenticated pages are protected using the frontend `ProtectedRoute`.

Unauthenticated users are redirected to the login page.

### Logout

Logging out removes the JWT token from local storage and redirects the user to the login page.

### Session expiry

A login token is valid for 14 days (see `JwtService`). While the student is active, the backend sends a new token in the `X-Refreshed-Token` response header once the current one is a few hours old, and the frontend stores it. A student is therefore logged out only after about 14 days without using the app.

When a token has expired:

- The next authenticated API call returns `401`
- The frontend clears the token from `localStorage`
- The user is redirected to `/login?expired=1` and shown a message that the session has expired (or to `/login?deleted=1` if the account has been deleted)

**Note:** a `401` from `/api/auth/login` is **not** treated as session expiry; it just means wrong credentials. A `403` (forbidden) also does not log the user out.

## Main API Endpoints

The canonical endpoint list (paths, methods and required roles) is
[docs/APIs/API-Specification.md](docs/APIs/API-Specification.md). Add new
endpoints there instead of duplicating endpoint tables in this README.

### Error responses

Errors return a JSON body `{"message": "..."}`. The status code depends on the
kind of error, never on the message text (`GlobalExceptionHandler`). Some errors
also carry a `code` (e.g. `WRONG_PASSWORD`, `LAST_ADMIN`) for cases that share a
status. The message is English and meant for developers and logs: the frontend
shows its own translated texts, chosen by status and `code`.

| Status | When | Thrown as |
|--------|------|-----------|
| 400 | Invalid input or request body | `IllegalArgumentException`, `@Valid` failures |
| 401 | Not logged in, or wrong email/password | `BadCredentialsException` |
| 403 | Logged in but not allowed (e.g. a student calling an admin endpoint) | `AccessDeniedException` |
| 404 | The user, subject, question or mock exam does not exist | `NotFoundException` |
| 409 | Clashes with existing data (e.g. email already registered, too few questions for a mock exam), or the database refused the change (e.g. duplicate subject name, deleting a subject in use) | `ConflictException`, `DataIntegrityViolationException` |
| 429 | Too many requests in a short time (e.g. more than 20 feedback items in 24 hours) | `TooManyRequestsException` |
| 500 | Unexpected error | anything else |

A 500 response never contains internal details. It carries a short generated
code (e.g. `7F3A2C`), both in the message and in its own `reference` field, that
is also written to the backend log with the full error, so a reported code can be
looked up there. The frontend shows the code in its translated error text.

## Current Features

**Students**

- Registration, login (stays valid for 14 days after the last visit), logout, password change and password reset by email
- Staying logged in while active; clear notice when the session has expired or the server cannot be reached
- Profile with account deletion
- Home page with recommendations on what to practise next
- Practice by subject or mixed practice, with the answer checked as soon as an option is picked
- Bookmarking questions and reporting a problem with a question
- Mock exam following the real exam's rules (by default 70 questions with a 60-minute timer, set on the server), overview of all questions, automatic submission when time runs out, and pass/fail result
- Mock exam answers kept safe if the connection drops
- Statistics per subject, progress over time and mastery of each question
- Choosing whether to share results with course leaders
- Question images
- Swedish texts throughout, terms of use and privacy policy

**Course leaders and admins**

- Admin area with tabs for students, feedback (students' reports about questions), questions (with images) and subjects
- Adding, editing and categorising questions and subjects
- Following students who share their results, including mock exams
- Managing admin roles and deleting student accounts (with password confirmation)

**General**

- Responsive layout for computer and phone, installable as a PWA with an install hint and update handling
- The app's own design ("tin box" theme) and its own error messages

## Test Data

For local development, a new user can be registered through the application.

The initial subjects and questions are loaded automatically from the JSON seed files when the database tables are empty.

When testing with a fresh database:

1. Create the `hunter_exam` database.
2. Start the backend.
3. `DataInitializer` loads the subjects.
4. `DataInitializer` loads the questions.
5. Start the frontend.
6. Register a user.
7. Log in.
8. Test the Practice and Mock Exam features.


## Development Notes

### Database

The project currently uses:

```
spring.jpa.hibernate.ddl-auto=update
```

This allows the Hibernate/JPA to update the database schema based on the entity definitions during development.

This configuration is intended for the current development setup and should be reviewed before production deployment.

Results are stored per answer: each practice round or mock exam is a row in `attempts`, with one row per question in `attempt_questions` (the chosen answer and whether it was correct). See the [ER diagram](docs/Database/ER-Diagram.md).

SQL logging is currently enabled:

```
spring.jpa.show-sql=true
```

This is useful during development and debugging.

## Deploying a Test Version

During development the app was tested live on free hosting, which also makes it possible to install the PWA on real phones (mobile browsers require HTTPS, which `localhost` cannot provide). This section describes that setup so a test version can be deployed again.

This is **not the real deployment.** The project owner decides where and how the app is hosted. Moving to other hosting changes only settings, not the code.

### Services Used

| Part | Service |
|---|---|
| Backend | Render (Docker, root directory `backend`, free plan) |
| Frontend | Vercel (Vite, free plan) |
| Database | Neon (PostgreSQL, free plan), used only by the deployment |
| Email | Brevo (SMTP relay, free plan) |

Choose an EU region (e.g. Frankfurt) for the backend and database.

### How It Works

- **Release routine:** both services deploy from `main`. After a release test on `develop` (see `docs/Testing/`), merge `develop` into `main` through a release PR; the services then deploy by themselves.
- Configuration is via environment variables on each platform. No secrets are committed to the repo.
- Local development uses its own database (Docker, see [First-Time Setup](#first-time-setup)); never point a local backend at the deployed database.

### Environment Variables

**On Render (backend):**

| Variable                   | Value / Notes                                                                                                                               |
|----------------------------|---------------------------------------------------------------------------------------------------------------------------------------------|
| `DB_URL`                   | Connection string of the deployment's Neon database                                                                                         |
| `DB_USERNAME`              | Neon username                                                                                                                               |
| `DB_PASSWORD`              | Neon password                                                                                                                               |
| `JWT_SECRET`               | Same Base64 secret used locally                                                                                                             |
| `ADMIN_EMAIL`              | Email of the first admin account, created at startup only when the database has no admin yet. Needed on a new database: without it, nobody can log in as admin |
| `ADMIN_PASSWORD`           | Password of that first admin account; change it in Profil after the first login. Has no effect once an admin exists |
| `APP_CORS_ALLOWED_ORIGINS` | Comma-separated; must include `<frontend URL>`                                                                              |
| `FRONTEND_URL`             | `<frontend URL>`: used in password reset links and after Google login (locally `http://localhost:5173`)                     |
| `EXAM_TOTAL_QUESTIONS`, `EXAM_PASS_CORRECT_ANSWERS`, `EXAM_TIME_LIMIT_MINUTES` | Optional: the mock exam rules (defaults 70, 60 and 60). See "Before a Real Launch" |

**On Vercel (frontend):**

| Variable | Value |
|---|---|
| `VITE_API_BASE_URL` | `<backend URL>` |

⚠️ **Vite env vars are baked in at build time.** Changing `VITE_API_BASE_URL` on Vercel has no effect until the frontend is redeployed with the cache disabled.

⚠️ **Set Vercel env vars for all environments** (Production, Preview, Development) — otherwise preview deployments fall back to `localhost:8080`.

### Password Reset Email (Brevo)

The deployed backend can send password reset emails through [Brevo](https://www.brevo.com)'s
SMTP relay (free plan: 300 emails per day; EU-based company). The development team
has a Brevo account for testing. The project owner can take it over, or use their own provider, for the real
deployment: only the settings below change, not the code.

Add these on Render (backend), next to the variables above. The SMTP key is a
secret: only in Render's settings, never in the repo, an issue or a chat.

| Variable | Value |
|---|---|
| `MAIL_HOST` | `smtp-relay.brevo.com` |
| `MAIL_PORT` | `2525` (see below) |
| `MAIL_USERNAME` | The SMTP login from Brevo, **Settings → SMTP & API** (`...@smtp-brevo.com`) |
| `MAIL_PASSWORD` | An SMTP key from the same page (shown only once; generate a new one if lost) |
| `MAIL_SMTP_AUTH` | `true` |
| `MAIL_STARTTLS_ENABLED` | `true` |
| `MAIL_FROM` | Sender name and a verified sender address, e.g. `JägarQuizzen <address@gmail.com>` |
| `FRONTEND_URL` | The deployed frontend address, so the link in the email opens the reset page |

Things to know:

- **Port 2525, not 587.** Render's free plan blocks outgoing traffic on the usual
  mail ports 25, 465 and 587. Brevo also accepts port 2525, which Render doesn't block.
- **The sender address must be verified** in Brevo under **Settings → Senders,
  domains & dedicated IPs**. The sender name in `MAIL_FROM` is what users see;
  renaming the app only changes this setting.
- **Free address (Gmail) as sender:** Brevo sends such emails from its own domain
  (`<address>@<number>.brevosend.com`) so they pass spam checks. Some emails may
  still land in the spam folder. For the real deployment, authenticate the
  owner's own domain in Brevo instead.
- **The SMTP key expires** (the current one in May 2027). Generate a new key in
  Brevo and update `MAIL_PASSWORD` on Render before then.
- **Checking delivery:** Brevo's **Transactional → Logs** shows each email and
  what happened to it. The backend only logs a generic warning when sending fails.

To test locally against Brevo instead of Mailpit, put the same values in the
backend's IntelliJ Run Configuration with `FRONTEND_URL=http://localhost:5173`.
Real emails are sent, so use an address you can read.

### Known Limitations

- **No automatic test gate.** Whatever is merged into `main` is deployed, so run the release test on `develop` before merging it into `main`.
- **CORS origins must match exactly** — including `https://` vs `http://` and no trailing slash.

### Before a Real Launch

The app is set up for a test period. Before real users rely on it, the owner should know:

- **The legal texts are temporary.** The Terms of Use and Privacy Policy
  (`frontend/src/i18n/locales/legal/`) are test-period texts and need replacing.
- **There is no support address.** Users reach the people running the app only through the
  in-app feedback button, which needs a login; there is nothing on the login or registration
  pages. The legal texts point to that button, also for requests to see, correct or delete
  personal data.
- **Feedback can't be deleted or redacted.** Admins can mark an item as handled, but not
  remove it or remove personal details written in its text.
- **The first admin account comes from environment variables.** Before the first start on
  an empty database, set `ADMIN_EMAIL` and `ADMIN_PASSWORD` on the backend's host; the
  backend creates that admin at startup. Log in with it and change the password in Profil
  right away. Course leaders register as participants, and an admin promotes them under
  Deltagare. Once an admin exists, the two variables have no effect, and `ADMIN_PASSWORD`
  can be removed from the host. The last admin can't step down or be demoted, so the app
  always keeps one; an admin who loses access uses "Glömt lösenord".
- **The server-start message and time limits assume a host that sleeps.** The test
  deployment's free backend sleeps when idle and took about 2½–3 minutes to start, so the
  frontend waits up to 5 minutes for an answer (`REQUEST_TIMEOUT_MS` in `api/apiClient.ts`,
  `GIVE_UP_AFTER_MS` in `components/common/ServerStatusBanner.tsx`) and the banner says
  "Servern startar. Det kan ta upp till tre minuter…" (`serverStatus.starting` in
  `sv.json` / `en.json`). On a host that is always on, change the text to something like
  "Servern svarar långsamt just nu…" and lower both limits to about 30–60 seconds.
- **The mock exam rules are settings.** The number of questions, the correct answers
  needed to pass and the time limit follow today's real exam (70, 60 and 60 minutes). If
  the real exam changes, set `EXAM_TOTAL_QUESTIONS`, `EXAM_PASS_CORRECT_ANSWERS` and
  `EXAM_TIME_LIMIT_MINUTES` on the backend's host and restart it; no code change is needed.
  Exams already taken keep the result and deadline they had. The question bank needs at
  least as many questions (in subjects that are part of the mock exam) as one exam uses.
- **Email addresses are not confirmed.** Registration accepts any well-formed address, so a
  typo or someone else's address works, and password reset then goes to that address.

### Testing on Mobile (PWA Install)

- **iOS Safari:** open the frontend URL → tap Share → **Add to Home Screen**
- **Android Chrome:** open the frontend URL → tap ⋮ menu → **Install app**

Once installed, the app launches full-screen and behaves like a native app.

### Frontend API Configuration

The frontend reads the API base URL from `VITE_API_BASE_URL`:

- **Local dev:** defaults to `http://localhost:8080` when the env var is not set.
- **Deployed:** set on Vercel to the test deployment backend URL (see "Deploying a Test Version").

The frontend development server runs on:

```
http://localhost:5173
```


The backend CORS configuration allows requests from the frontend development server and from the deployed frontend's URL (configured via `APP_CORS_ALLOWED_ORIGINS`).

## Current Project Status

The project's status and plan per week are kept in `docs/ProjectManagement/Timeline.md`. What the app can do is listed under [Current Features](#current-features).

## Future Work

Planned and possible work is tracked as GitHub issues in this repository.

## Git Workflow

The workflow (branches and pull requests), code style, Definition of Done and where things are documented are described in [CONTRIBUTING.md](CONTRIBUTING.md). Read it before starting work.
