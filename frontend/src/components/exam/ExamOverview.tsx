import "../../styles/exam.css";
import { X } from "lucide-react";
import { useTranslation } from "react-i18next";
import type { ExamQuestion } from "../../types/examQuestion";
import type { AnswerSyncStatus } from "../../hooks/useExamAnswerSync";

interface ExamOverviewProps {
    questions: ExamQuestion[];
    answers: Record<string, string>;
    answerStatusByQuestion?: Record<string, AnswerSyncStatus>;
    bookmarks: Set<number>;
    currentIndex: number;
    onJumpToQuestion: (index: number) => void;
    // Phones only, where the overview lies over the question; on a computer it
    // is always shown and the close button is hidden (exam.css).
    onClose: () => void;
}

const ExamOverview = ({
                          questions,
                          answers,
                          answerStatusByQuestion = {},
                          bookmarks,
                          currentIndex,
                          onJumpToQuestion,
                          onClose,
                      }: ExamOverviewProps) => {

    const { t } = useTranslation();

    const answeredCount = Object.keys(answers).length;

    return (
        <nav
            className="exam-overview"
            aria-label={t("exam.overview.title", { answered: answeredCount, total: questions.length })}
        >
            <div className="exam-overview-header">
                <h2 className="exam-overview-title">
                    {t("exam.overview.title", { answered: answeredCount, total: questions.length })}
                </h2>
                <button
                    type="button"
                    className="exam-overview-close"
                    onClick={onClose}
                    aria-label={t("exam.overview.close")}
                    title={t("exam.overview.close")}
                >
                    <X size={20} />
                </button>
            </div>

            <ol className="exam-overview-grid">
                {questions.map((question, index) => {
                    const isCurrent = index === currentIndex;
                    const isAnswered = answers[String(question.id)] !== undefined;
                    const status = answerStatusByQuestion[String(question.id)];
                    const isUnsaved = status === "unsaved";
                    const isBlocked = status === "blocked";
                    const isBookmarked = bookmarks.has(question.id);

                    const classNames = ["exam-overview-cell"];
                    if (isCurrent) classNames.push("is-current");
                    if (isAnswered) classNames.push("is-answered");
                    if (isUnsaved || isBlocked) classNames.push("is-unsaved");
                    if (isBlocked) classNames.push("is-blocked");
                    if (isBookmarked) classNames.push("is-bookmarked");

                    const stateLabel = (isCurrent
                            ? t("exam.overview.stateCurrent")
                            : isBlocked
                                ? t("exam.overview.stateBlocked")
                                : isUnsaved
                                    ? t("exam.overview.stateUnsaved")
                                    : isAnswered
                                        ? t("exam.overview.stateAnswered")
                                        : t("exam.overview.stateUnanswered"))
                        + (isCurrent && isBlocked ? ", " + t("exam.overview.stateBlocked")
                            : isCurrent && isUnsaved ? ", " + t("exam.overview.stateUnsaved") : "");

                    return (
                        <li key={question.id}>
                            <button
                                type="button"
                                className={classNames.join(" ")}
                                onClick={() => onJumpToQuestion(index)}
                                aria-current={isCurrent ? "true" : undefined}
                                aria-label={
                                    t("exam.overview.ariaLabel", { number: index + 1 })
                                    + ", " + stateLabel
                                    + (isBookmarked ? ", " + t("exam.overview.stateBookmarked") : "")
                                }
                            >
                                <span className="exam-overview-number">{index + 1}</span>
                                {isAnswered && !isBlocked && <span className="exam-overview-check" aria-hidden="true">✓</span>}
                                {isBlocked && <span className="exam-overview-check" aria-hidden="true">!</span>}
                                {isBookmarked && <span className="exam-overview-bookmark" aria-hidden="true">🔖</span>}
                            </button>
                        </li>
                    );
                })}
            </ol>
        </nav>
    );
};

export default ExamOverview;
