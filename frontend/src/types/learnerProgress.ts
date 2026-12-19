export interface MockExamSummary {
    count: number;
    latestScore: number | null;
    latestAt: string | null;
    bestScore: number | null;
    latestPassed: boolean | null;
}

// One row from GET /api/admin/learners/{userId}.
// Sharing: subjectPerformances and mockExams are null when the student
// has not shared that category (never an empty stand-in), and lastActivityAt
// only covers shared categories.
export interface LearnerProgress {
    userId: number;
    fullName: string;
    email: string;
    role: "STUDENT" | "ADMIN";
    createdAt: string;
    lastActivityAt: string | null;
    subjectPerformances: {
        subjectId: number;
        subjectName: string;
        mastered: number;
        total: number;
        answered: number;
        percentage: number;
    }[] | null;
    mockExams: MockExamSummary | null;
}

// One row from GET /api/admin/learners: admins first, then students, each by name.
export interface LearnerSummary {
    userId: number;
    fullName: string;
    role: "ADMIN" | "STUDENT";
}

// A one-time password reset link an admin passes on to a user.
// expiresAt is an ISO date-time string (the link works for 30 minutes).
export interface PasswordResetLink {
    link: string;
    expiresAt: string;
}
