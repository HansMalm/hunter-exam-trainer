import {useTranslation} from "react-i18next";
import PassMark from "./PassMark.tsx";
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
            <PassMark passed={activity.passed} />
        </div>
    );
};

export default RecentResults;
