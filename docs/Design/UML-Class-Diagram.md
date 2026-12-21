# UML Class Diagram

```mermaid
classDiagram

class User {
    +Long id 
    +String fullName 
    +String email 
    +String password 
    +Role role 
    +LocalDateTime createdAt
}

class Role {
    <<enumeration>>
    STUDENT
    ADMIN
}

class Subject { 
    +Long id 
    +String name 
    +String description 
    +boolean includedInMockExam
}

class Question {
    +Long id
    +String questionText
    +String optionA
    +String optionB
    +String optionC
    +String optionD
    +String correctAnswer
    +String explanation
}

class Attempt {
    +Long id
    +AttemptType type
    +LocalDateTime startedAt
    +LocalDateTime finishedAt
    +boolean scored
    +Boolean passed
    +LocalDateTime answerDeadline
    +isFinished() boolean
    +answerDeadlineOrLegacy() LocalDateTime
}

class AttemptType {
    <<enumeration>>
    SUBJECT_PRACTICE
    RANDOM_PRACTICE
    WEAK_PRACTICE
    MOCK_EXAM
}

class AttemptQuestion {
    +Long id
    +int position
    +String chosenOption
    +Boolean correct
    +LocalDateTime answeredAt
    +isAnswered() boolean
    +recordAnswer(chosenOption, correct, answeredAt)
}

class Feedback {
    +Long id
    +FeedbackType type
    +String text
    +LocalDateTime createdAt
    +boolean handled
    +String questionTextSnapshot
}

class FeedbackType {
    <<enumeration>>
    QUESTION
    APP
    OTHER
}

    User --> Role : has 
    User "1" --> "*" Attempt : starts
    Attempt --> AttemptType : has
    Attempt "1" --> "*" AttemptQuestion : contains
    AttemptQuestion "*" --> "1" Question : asks
    Subject "1" --> "*" Question : contains 
    Question "*" --> "1" Subject : belongs to
    Feedback --> FeedbackType : has
    Feedback "*" --> "0..1" User : sent by
    Feedback "*" --> "0..1" Question : reports
```