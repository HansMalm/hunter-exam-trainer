import "../../styles/exam.css";
import { List } from "lucide-react";
import { useTranslation } from "react-i18next";

interface ExamNavigationProps {
    onPrevious: () => void;
    onNext: () => void;
    onSubmit: () => void;
    isFirstQuestion: boolean;
    isLastQuestion: boolean;
    // A hand-in is on its way.
    isSubmitting?: boolean;
    // Opens the question overview (phones only; on desktop it is always shown).
    onToggleOverview: () => void;
    overviewOpen: boolean;
}

const ExamNavigation = (
    { onPrevious, onNext, onSubmit, isFirstQuestion, isLastQuestion, isSubmitting = false, onToggleOverview, overviewOpen }: ExamNavigationProps
) => {
    const { t } = useTranslation();

    return (
        <section className="exam-navigation">
            <button
                className="btn btn-secondary"
                onClick={onPrevious}
                disabled={isFirstQuestion}
            >
                {t("exam.navigation.previous")}
            </button>

            <button
                type="button"
                className="exam-overview-toggle"
                onClick={onToggleOverview}
                aria-expanded={overviewOpen}
                aria-label={t("exam.toggleOverview")}
                title={t("exam.toggleOverview")}
            >
                <List size={20} />
            </button>

            {/* Submit lives below the question (rarely used, easy to hit by
                mistake here). Only on the last question, where Next has
                nowhere to go, does it take Next's place (#188). */}
            {isLastQuestion ? (
                // Short visible label so it fits beside the other two buttons on a
                // phone; the accessible name stays the full "Lämna in provet".
                <button className="btn btn-primary" onClick={onSubmit} disabled={isSubmitting}
                        aria-label={isSubmitting ? undefined : t("exam.navigation.submit")}>
                    {isSubmitting ? t("exam.navigation.submitting") : t("exam.navigation.submitShort")}
                </button>
            ) : (
                <button className="btn btn-primary" onClick={onNext}>
                    {t("exam.navigation.next")}
                </button>
            )}
        </section>
    );
};

export default ExamNavigation;
