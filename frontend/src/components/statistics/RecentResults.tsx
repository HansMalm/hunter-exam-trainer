import {useTranslation} from "react-i18next";
import {Check, X} from "lucide-react";
import "../../styles/statistics.css"
import type { RecentActivity } from "../../types/dashboardInfo.ts";
import { dateLocale, shortDate } from "../../utils/chartDates.ts";

interface RecentResultsProps {
    activity: RecentActivity;
}

/** One mock exam in the latest results: date, correct answers, pass/fail. */
const RecentResults = (
    { activity }: RecentResultsProps) => {
    const { t, i18n } = useTranslation();

    return (
        <div className="recent-results">
            <span className="recent-result-date">
                {shortDate(activity.completedAt, dateLocale(i18n.language))}
            </span>
            <span className="detail-text">
                {t("statistics.correctOfTotal", {
                    correct: activity.correctAnswers,
                    total: activity.totalQuestions,
                })}
            </span>
            {/* The icon is hidden from screen readers; the label says it in words. */}
            <span
                className={`pass-mark ${activity.passed ? "pass-mark--passed" : "pass-mark--failed"}`}
                role="img"
                aria-label={activity.passed ? t("result.passed") : t("result.failed")}
            >
                {activity.passed
                    ? <Check size={14} strokeWidth={3} aria-hidden="true" />
                    : <X size={14} strokeWidth={3} aria-hidden="true" />}
            </span>
        </div>
    );
};

export default RecentResults;
