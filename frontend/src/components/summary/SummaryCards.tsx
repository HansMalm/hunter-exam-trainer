import Card from "../common/Card.tsx";
import "../../styles/summary-cards.css";
import "../../styles/statistics.css";
import {useEffect, useState} from "react";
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

const SummaryCards = ({subjects, latestExam}: SummaryCardsProps) => {
    const {t, i18n} = useTranslation();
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
            <Card title={t("summary.cardKnowledge")}>
                <div className="card-row">
                    <span>{t("summary.masteredQuestions")}</span>
                    <span>{percentage === null ? "–" : `${percentage}%`}</span>
                </div>
                {summary === null ? (
                    <p className="card-empty">{t("statistics.noSubjectPerformance")}</p>
                ) : (
                    <>
                        <div className="card-row">
                            <span>{t("statistics.strongestSubject")}</span>
                            <span>{summary.strongest.subjectName}</span>
                        </div>
                        {summary.weakest && (
                            <div className="card-row">
                                <span>{t("statistics.needsImprovement")}</span>
                                <span>{summary.weakest.subjectName}</span>
                            </div>
                        )}
                    </>
                )}
            </Card>
            <Card title={t("summary.cardMockExams")}>
                {data.mockExams === 0 ? (
                    <p className="card-empty">{t("summary.noMockExams")}</p>
                ) : (
                    <>
                        <div className="card-row">
                            <span>{t("summary.mockExamCount")}</span>
                            <span>{data.mockExams}</span>
                        </div>
                        <div className="card-row">
                            <span>{t("summary.mockExamBest")}</span>
                            <span>
                                {t("statistics.correctOfTotal", {
                                    correct: data.bestCorrectAnswers,
                                    total: data.bestTotalQuestions,
                                })}
                            </span>
                        </div>
                        {latestExam && (
                            <>
                                <div className="card-row">
                                    <span>{t("summary.mockExamLatest")}</span>
                                </div>
                                <p className="card-row-detail detail-text">
                                    <span className="card-row-date">
                                        {shortDate(latestExam.completedAt, dateLocale(i18n.language), false)}
                                    </span>
                                    {t("statistics.correctOfTotal", {
                                        correct: latestExam.correctAnswers,
                                        total: latestExam.totalQuestions,
                                    })}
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
