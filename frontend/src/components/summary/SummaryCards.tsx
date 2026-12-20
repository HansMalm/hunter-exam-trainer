import Card from "../common/Card.tsx";
import "../../styles/summary-cards.css";
import "../../styles/statistics.css";
import {type ReactNode, useEffect, useState} from "react";
import {useTranslation} from "react-i18next";
import {Check, X} from "lucide-react";
import apiClient from "../../api/apiClient.ts";
import type {DashboardInfo, RecentActivity} from "../../types/dashboardInfo.ts";
import type {SubjectPerformance} from "../../types/subjectPerformance.ts";
import {summarizeSubjects} from "../../utils/subjectSummary.ts";

interface SummaryCardsProps {
    /** The page's subject list; null while it loads or when it failed. */
    subjects: SubjectPerformance[] | null;
    /** The newest scored mock exam, if any. */
    latestExam: RecentActivity | null;
}

/** Share of the whole question bank mastered, rounded; null when the bank is empty. */
const masteredPercentage = (subjects: SubjectPerformance[]): number | null => {
    const mastered = subjects.reduce((sum, subject) => sum + subject.mastered, 0);
    const total = subjects.reduce((sum, subject) => sum + subject.total, 0);
    return total === 0 ? null : Math.round((mastered / total) * 100);
};

interface RowProps {
    label: string;
    /** The value; a row without one is a label only. */
    children?: ReactNode;
}

/** One row of a card: a label, and its value on the line under it. */
const Row = ({label, children}: RowProps) => (
    <div className="card-row">
        <span>{label}</span>
        {children !== undefined && <span>{children}</span>}
    </div>
);

/** Pass/fail as a check or a cross; the label says it in words for screen readers. */
const PassMark = ({passed}: {passed: boolean}) => {
    const {t} = useTranslation();
    return (
        <span
            className={`pass-mark ${passed ? "pass-mark--passed" : "pass-mark--failed"}`}
            role="img"
            aria-label={passed ? t("result.passed") : t("result.failed")}
        >
            {passed
                ? <Check size={14} strokeWidth={3} aria-hidden="true" />
                : <X size={14} strokeWidth={3} aria-hidden="true" />}
        </span>
    );
};

const SummaryCards = ({subjects, latestExam}: SummaryCardsProps) => {
    const {t} = useTranslation();
    const correctOfTotal = (correct: number, total: number) =>
        t("statistics.correctOfTotal", {correct, total});
    const [data, setData] = useState<DashboardInfo | null>(null);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        const fetchDashboardInfo = async () => {
            try {
                setIsLoading(true);
                setError("");

                const dashboardData: DashboardInfo = await apiClient("/api/dashboard");
                setData(dashboardData);
            }
            catch (error) {
                console.error("Failed to load dashboard details:", error);
                setError(t("summary.detailsError"));
            }
            finally {
                setIsLoading(false);
            }
        };
        void fetchDashboardInfo();
    }, [t]);

    if (isLoading) {
        return <p>{t("summary.loadingDetails")}</p>;
    }

    if (error) {
        return <p role="alert">{error}</p>;
    }

    if (!data) {
        return <p>{t("summary.noDetails")}</p>;
    }

    const percentage = subjects === null ? null : masteredPercentage(subjects);
    const summary = subjects === null ? null : summarizeSubjects(subjects);

    return (
        <div className="summary-cards">
            <Card
                title={t("summary.cardKnowledge")}
                value={percentage === null ? undefined : `${percentage}%`}
            >
                {summary === null ? (
                    <p className="card-empty">{t("statistics.noSubjectPerformance")}</p>
                ) : (
                    <>
                        <Row label={t("statistics.strongestSubject")}>
                            {summary.strongest.subjectName}
                        </Row>
                        {summary.weakest && (
                            <Row label={t("statistics.weakestSubject")}>
                                {summary.weakest.subjectName}
                            </Row>
                        )}
                    </>
                )}
            </Card>
            <Card
                title={t("summary.cardMockExams")}
                value={data.mockExams === 0 ? undefined : t("summary.mockExamCount", {count: data.mockExams})}
            >
                {data.mockExams === 0 ? (
                    <p className="card-empty">{t("summary.noMockExams")}</p>
                ) : (
                    <>
                        <Row label={t("summary.mockExamBest")}>
                            {correctOfTotal(data.bestCorrectAnswers, data.bestTotalQuestions)}
                            <PassMark passed={data.bestPassed} />
                        </Row>
                        {latestExam && (
                            <>
                                <Row label={t("summary.mockExamLatest")}>
                                    {correctOfTotal(latestExam.correctAnswers, latestExam.totalQuestions)}
                                    <PassMark passed={latestExam.passed} />
                                </Row>
                            </>
                        )}
                    </>
                )}
            </Card>
        </div>
    );
};

export default SummaryCards;
