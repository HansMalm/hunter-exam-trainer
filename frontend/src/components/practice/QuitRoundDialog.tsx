import { useTranslation } from "react-i18next";

interface QuitRoundDialogProps {
    onConfirm: () => void;
    onCancel: () => void;
    // True while the round is being finished on the server.
    isQuitting?: boolean;
}

// Asks before leaving a practice round, over a dimmed page. Used by the page's
// quit button and when the user leaves through the menu or the back button.
const QuitRoundDialog = ({ onConfirm, onCancel, isQuitting = false }: QuitRoundDialogProps) => {
    const { t } = useTranslation();

    return (
        <div className="confirm-backdrop">
            <div className="confirm-dialog" role="dialog"
                 aria-modal="true" aria-labelledby="quit-round-title">
                <h2 id="quit-round-title">{t("practice.quitTitle")}</h2>
                <p>{t("practice.quitText")}</p>
                <div className="confirm-actions">
                    <button className="btn btn-secondary" onClick={onConfirm} disabled={isQuitting}>
                        {t("practice.quitConfirm")}
                    </button>
                    <button className="btn btn-primary" onClick={onCancel} disabled={isQuitting}>
                        {t("practice.quitCancel")}
                    </button>
                </div>
            </div>
        </div>
    );
};

export default QuitRoundDialog;
