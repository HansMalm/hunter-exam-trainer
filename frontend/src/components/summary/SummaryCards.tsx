import Card from "../common/Card.tsx";
import "../../styles/summary-cards.css";
import "../../styles/statistics.css";
import {type ReactNode, useEffect, useState} from "react";
import {useTranslation} from "react-i18next";
import {Check, X} from "lucide-react";
import apiClient from "../../api/apiClient.ts";
import type {DashboardInfo, RecentActivity} from "../../types/dashboardInfo.ts";
import {dateLocale, shortDate} from "../../utils/chartDates.ts";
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
    /** The value on its own line under the label, for values that can be long. */
    stacked?: boolean;
    /** The value; a row without one is a label only. */
    children?: ReactNode;
}

/** One line of a card: a label and its value. */
const Row = ({label, stacked = false, children}: RowProps) => (
    <div className={stacked ? "card-row card-row--stacked" : "card-row"}>
        <span>{label}</span>
        {children !== undefined && <span>{children}</span>}
    </div>
);

const SummaryCards = ({subjects, latestExam}: SummaryCardsProps) => {
    const {t, i18n} = useTranslation();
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
            {/* Knowledge: every value under its label (subject names vary in length). */}
            <Card title={t("summary.cardKnowledge")}>
                <Row label={t("summary.masteredQuestions")} stacked>
                    {percentage === null ? "–" : `${percentage}%`}
                </Row>
                {summary === null ? (
                    <p className="card-empty">{t("statistics.noSubjectPerformance")}</p>
                ) : (
                    <>
                        <Row label={t("statistics.strongestSubject")} stacked>
                            {summary.strongest.subjectName}
                        </Row>
                        {summary.weakest && (
                            <Row label={t("statistics.weakestSubject")} stacked>
                                {summary.weakest.subjectName}
                            </Row>
                        )}
                    </>
                )}
            </Card>
            <Card title={t("summary.cardMockExams")}>
                {data.mockExams === 0 ? (
                    <p className="card-empty">{t("summary.noMockExams")}</p>
                ) : (
                    <>
                        <Row label={t("summary.mockExamCount")}>{data.mockExams}</Row>
                        <Row label={t("summary.mockExamBest")}>
                            {correctOfTotal(data.bestCorrectAnswers, data.bestTotalQuestions)}
                        </Row>
                        {latestExam && (
                            <>
                                <Row label={t("summary.mockExamLatest")} />
                                <p className="card-row-detail detail-text">
                                    <span className="card-row-date">
                                        {shortDate(latestExam.completedAt, dateLocale(i18n.language))}
                                    </span>
                                    {correctOfTotal(latestExam.correctAnswers, latestExam.totalQuestions)}
                                    <span
                                        className={`pass-mark ${latestExam.passed ? "pass-mark--passed" : "pass-mark--failed"}`}
                                        role="img"
                                        aria-label={latestExam.passed ? t("result.passed") : t("result.failed")}
                                    >
                                        {latestExam.passed
                                            ? <Check size={14} strokeWidth={3} aria-hidden="true" />
                                            : <X size={14} strokeWidth={3} aria-hidden="true" />}
                                    </span>
                                </p>
                            </>
                        )}
                    </>
                )}
            </Card>
        </div>
    );
};

export default SummaryCards;
