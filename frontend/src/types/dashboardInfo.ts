export interface DashboardInfo {

    mockExams: number;
    // The best mock exam: correct answers out of its questions.
    bestCorrectAnswers: number;
    bestTotalQuestions: number;
    bestPassed: boolean;
}

export interface RecentActivity {

    id: number;
    correctAnswers: number;
    totalQuestions: number;
    score: number;
    // Pass/fail, decided by the server's exam rules.
    passed: boolean;
    completedAt: string;
}