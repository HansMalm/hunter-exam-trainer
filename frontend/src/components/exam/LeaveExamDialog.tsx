import { useTranslation } from "react-i18next";

interface LeaveExamDialogProps {
    onConfirm: () => void;
    onCancel: () => void;
    // True while the exam is being ended on the server.
    isLeaving?: boolean;
    // Set when ending the exam failed; shown so the student can retry or stay.
    error?: string | null;
    // After a failed try: the confirm button becomes "Leave anyway".
    leaveAnyway?: boolean;
    hasUnsaved?: boolean;
}

// Asks before leaving a running mock exam through the menu or the back
// button. Confirming ends the exam on the server without scoring it.
const LeaveExamDialog = ({ onConfirm, onCancel, isLeaving = false, error, leaveAnyway = false, hasUnsaved = false }: LeaveExamDialogProps) => {
    const { t } = useTranslation();

    return (
        <div className="confirm-backdrop">
            <div className="confirm-dialog" role="dialog"
                 aria-modal="true" aria-labelledby="leave-exam-title">
                <h2 id="leave-exam-title">{t("exam.leave.title")}</h2>
                <p>{t("exam.leave.text")}</p>
                {hasUnsaved && <p role="alert">{t("exam.unsavedLeave")}</p>}
                {error && <p role="alert" className="confirm-error">{error}</p>}
                <div className="confirm-actions">
                    <button
                        type="button"
                        className="btn btn-secondary"
                        onClick={onConfirm}
                        disabled={isLeaving}
                    >
                        {leaveAnyway ? t("exam.leave.confirmAnyway") : t("exam.leave.confirm")}
                    </button>
                    <button
                        type="button"
                        className="btn btn-primary"
                        onClick={onCancel}
                        disabled={isLeaving}
                    >
                        {t("exam.leave.stay")}
                    </button>
                </div>
            </div>
        </div>
    );
};

export default LeaveExamDialog;
