import { useTranslation } from "react-i18next";

interface PracticeErrorMessageProps {
    message: string;
    // Shown as "Försök igen" when trying again can help.
    onRetry?: () => void;
    // Shown as "Tillbaka till ämnen" when it can't (e.g. the round is closed).
    onBack?: () => void;
    // Translation key for the back button: the subject list by default, or
    // the practice mode cards after a random round.
    backLabelKey?: string;
    // A calm wait notice instead of an error (e.g. while the server is starting).
    isNotice?: boolean;
}

// A visible error with what the user can do next. role="alert" makes screen
// readers read it out as soon as it appears; a notice uses the calmer
// role="status", which is read out when the reader is free.
const PracticeErrorMessage = ({ message, onRetry, onBack, backLabelKey = "practice.backToSubjects", isNotice = false }: PracticeErrorMessageProps) => {
    const { t } = useTranslation();

    return (
        <div className={isNotice ? "answer-feedback" : "answer-feedback incorrect"} role={isNotice ? "status" : "alert"}>
            <p>{message}</p>
            <div className="practice-dialog-actions">
                {onRetry && (
                    <button className="btn btn-primary" onClick={onRetry}>{t("practice.tryAgain")}</button>
                )}
                {onBack && (
                    <button className="btn btn-secondary" onClick={onBack}>{t(backLabelKey)}</button>
                )}
            </div>
        </div>
    );
};

export default PracticeErrorMessage;
