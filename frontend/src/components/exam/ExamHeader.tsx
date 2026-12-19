import { Bookmark, Clock } from "lucide-react";
import { useTranslation } from "react-i18next";
import "../../styles/exam.css";

interface ExamHeaderProps {
    currentQuestion: number;
    totalQuestions: number;
    answeredCount: number;
    timeLeft: number;
    isBookmarked: boolean;
    onToggleBookmark: () => void;
}

const ExamHeader = (
    { currentQuestion, totalQuestions, answeredCount, timeLeft, isBookmarked, onToggleBookmark } : ExamHeaderProps) => {

    const { t } = useTranslation();

    // The bar shows how much is done (answered), not where the student is:
    // jumping between questions doesn't move it.
    const progress = totalQuestions > 0 ? (answeredCount / totalQuestions) * 100 : 0;
    const minutes = Math.floor(timeLeft / 60);
    const seconds = timeLeft % 60;
    const formattedTime = `${String(minutes).padStart(2, "0")}:${String(seconds).padStart(2, "0")}`;

    return (
        <section className="exam-header">
            <div className="exam-header-top">
                {/* The bookmark sits next to the number of the question it marks */}
                <div className="exam-header-title">
                    <h2>
                        {t("exam.questionOf", { current: currentQuestion, total: totalQuestions })}
                    </h2>
                    <button
                        type="button"
                        className={`question-bookmark-toggle ${isBookmarked ? "is-bookmarked" : ""}`}
                        onClick={onToggleBookmark}
                        aria-pressed={isBookmarked}
                        aria-label={isBookmarked
                            ? t("exam.bookmark.ariaLabelRemove")
                            : t("exam.bookmark.ariaLabelAdd")}
                        title={isBookmarked
                            ? t("exam.bookmark.ariaLabelRemove")
                            : t("exam.bookmark.ariaLabelAdd")}
                    >
                        <Bookmark size={18} fill={isBookmarked ? "currentColor" : "none"} />
                    </button>
                </div>
            </div>

            <div className="exam-header-status">
                <span className="exam-answered-count">
                    {t("exam.answeredProgress", { answered: answeredCount, total: totalQuestions })}
                </span>
                <span className="timer">
                    <Clock size={16} />
                    {formattedTime}
                </span>
            </div>

            <div className="exam-progress">
                <div
                    className="progress-fill"
                    style={{ width: `${progress}%` }}
                />
            </div>
        </section>
    );
};

export default ExamHeader;
