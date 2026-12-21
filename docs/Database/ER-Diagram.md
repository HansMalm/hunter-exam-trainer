# Entity Relationship Diagram

```mermaid
erDiagram

    SUBJECT ||--o{ QUESTION : contains 
    USERS ||--o{ ATTEMPTS : starts
    ATTEMPTS ||--o{ ATTEMPT_QUESTIONS : contains
    QUESTION ||--o{ ATTEMPT_QUESTIONS : asked_in
    USERS |o--o{ FEEDBACK : sends
    QUESTION |o--o{ FEEDBACK : reported_in

    USERS {
        bigint id PK 
        varchar full_name 
        varchar email UK 
        varchar password 
        boolean password_login_enabled "false for Google-only accounts"
        varchar password_reset_token_hash UK "hash of the latest reset link's token, null if none"
        datetime password_reset_expires_at "when that reset link stops working"
        varchar role "STUDENT or ADMIN" 
        boolean share_subject_statistics "student's sharing choice, false = hidden from course leaders"
        boolean share_mock_exam_results "student's sharing choice, false = hidden from course leaders"
        datetime created_at
    }

    SUBJECT {
        bigint id PK 
        varchar name UK 
        varchar description
        boolean included_in_mock_exam "part of the mock exam, default true"
    }

    QUESTION {
        bigint id PK 
        varchar question_text 
        varchar optiona 
        varchar optionb 
        varchar optionc 
        varchar optiond 
        varchar correct_answer "A, B, C or D"
        varchar explanation 
        varchar image_url "optional, max 1000 characters"
        bigint subject_id FK
    }

    ATTEMPTS {
        bigint id PK
        bigint user_id FK
        varchar type "SUBJECT_PRACTICE, RANDOM_PRACTICE, WEAK_PRACTICE or MOCK_EXAM"
        datetime started_at
        datetime finished_at "null while running"
        boolean scored "mock exam submitted in time"
        boolean passed "mock exam's pass/fail, saved when scored"
        datetime answer_deadline "mock exam: start + time limit + grace"
    }

    ATTEMPT_QUESTIONS {
        bigint id PK
        bigint attempt_id FK
        bigint question_id FK
        int position
        varchar chosen_option "A-D, null until answered"
        boolean correct "null until answered"
        datetime answered_at "null until answered"
    }

    FEEDBACK {
        bigint id PK
        varchar type "QUESTION, APP or OTHER"
        varchar text "max 2000 characters"
        datetime created_at
        boolean handled
        bigint sender_id FK "null if the user is deleted; never shown to admins"
        bigint question_id FK "null if not a question report, or the question is deleted"
        varchar question_text_snapshot "question text when reported"
    }
```