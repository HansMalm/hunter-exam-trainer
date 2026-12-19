import { useEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import { updateUserRole } from "../../services/adminLearnerService";
import { backendCode, errorStatus } from "../../services/apiErrors";
import "../../styles/admin.css";
import "../../styles/feedback.css";

type Role = "STUDENT" | "ADMIN";

// Our own text for a refused role change, so the message follows the app
// language: by the backend's code first, then by HTTP status.
const roleChangeErrorKey = (failure: unknown): string => {
    const code = backendCode(failure);
    if (code === "WRONG_PASSWORD") return "errors.WRONG_PASSWORD";
    if (code === "LAST_ADMIN") return "learnerProgress.detail.roleChangeLastAdmin";
    const status = errorStatus(failure);
    if (status === 404) return "learnerProgress.detail.roleChangeNotFound";
    // The other 409: the user already has the requested role (changed elsewhere).
    if (status === 409) return "learnerProgress.detail.roleChangeAlreadyDone";
    return "learnerProgress.detail.roleChangeFailed";
};

interface RoleChangeSectionProps {
    userId: number;
    userName: string;
    role: Role;
    /** True when the signed-in administrator is looking at their own account. */
    isSelf: boolean;
    onRoleChanged: (role: Role) => void;
}

/**
 * "Make admin" / "Make student" on the participant detail page.
 * <p>
 * The action always asks for confirmation first (the dialog explains that
 * administrators can see participants' information and results), and the
 * request is only sent from that dialog. While the request is pending both
 * buttons are disabled, so a double click cannot send it twice.
 * <p>
 * On their own page an administrator can step down. That dialog warns that
 * access is lost right away and asks for their password; the backend refuses
 * it for the last administrator (409).
 */
const RoleChangeSection = ({
    userId,
    userName,
    role,
    isSelf,
    onRoleChanged,
}: RoleChangeSectionProps) => {
    const { t } = useTranslation();
    const promoting = role === "STUDENT";
    const steppingDown = isSelf && !promoting;

    const [isConfirming, setIsConfirming] = useState(false);
    const [isSaving, setIsSaving] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);
    const [password, setPassword] = useState("");

    // Focus moves into the dialog when it opens (autoFocus below) and back to
    // the button that opened it when it closes, so keyboard and screen reader
    // users don't get lost on the page behind. The button is disabled while
    // saving, so the return waits until saving is done.
    const openButtonRef = useRef<HTMLButtonElement>(null);
    const wasConfirming = useRef(false);
    useEffect(() => {
        if (isSaving) return;
        if (wasConfirming.current && !isConfirming) openButtonRef.current?.focus();
        wasConfirming.current = isConfirming;
    }, [isConfirming, isSaving]);

    const closeDialog = () => {
        setIsConfirming(false);
        setError(null);
        setPassword("");
    };

    // Escape closes the confirmation (matches FeedbackDialog / DeleteStudentSection).
    useEffect(() => {
        if (!isConfirming) return;
        const onKeyDown = (event: KeyboardEvent) => {
            if (event.key === "Escape" && !isSaving) closeDialog();
        };
        window.addEventListener("keydown", onKeyDown);
        return () => window.removeEventListener("keydown", onKeyDown);
    }, [isConfirming, isSaving]);

    const handleConfirm = async () => {
        if (isSaving || (steppingDown && !password.trim())) return;
        setError(null);
        setIsSaving(true);
        try {
            const nextRole: Role = promoting ? "ADMIN" : "STUDENT";
            await updateUserRole(userId, nextRole, steppingDown ? password : undefined);
            setPassword("");
            if (!steppingDown) setSuccess(t(
                promoting
                    ? "learnerProgress.detail.promoteSuccess"
                    : "learnerProgress.detail.demoteSuccess",
                { name: userName }
            ));
            setIsConfirming(false);
            // The page shows the new role right away; the list re-reads its
            // roles (admins first) the next time it is opened.
            onRoleChanged(nextRole);
        } catch (failure) {
            setError(t(roleChangeErrorKey(failure)));
        } finally {
            setIsSaving(false);
        }
    };

    return (
        <section className="role-change">
            <h2>{t("learnerProgress.detail.roleChangeTitle")}</h2>

            {success && <p className="success-banner" role="status">{success}</p>}

            <button
                ref={openButtonRef}
                type="button"
                className="btn btn-primary"
                onClick={() => { setError(null); setIsConfirming(true); }}
                disabled={isSaving}
            >
                {t(promoting
                    ? "learnerProgress.detail.promoteButton"
                    : steppingDown
                        ? "learnerProgress.detail.stepDownButton"
                        : "learnerProgress.detail.demoteButton")}
            </button>

            {isConfirming && (
                <div className="feedback-backdrop">
                    <div
                        className="feedback-dialog"
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="role-change-title"
                    >
                        <h2 id="role-change-title">
                            {t(
                                promoting
                                    ? "learnerProgress.detail.promoteConfirmTitle"
                                    : steppingDown
                                        ? "learnerProgress.detail.stepDownConfirmTitle"
                                        : "learnerProgress.detail.demoteConfirmTitle",
                                { name: userName }
                            )}
                        </h2>
                        <p>
                            {t(
                                promoting
                                    ? "learnerProgress.detail.promoteConfirmText"
                                    : steppingDown
                                        ? "learnerProgress.detail.stepDownConfirmText"
                                        : "learnerProgress.detail.demoteConfirmText",
                                { name: userName }
                            )}
                        </p>
                        {steppingDown && (
                            <div className="role-change-password">
                                <label htmlFor="step-down-password">
                                    {t("learnerProgress.detail.stepDownPasswordLabel")}
                                </label>
                                <input
                                    id="step-down-password"
                                    type="password"
                                    autoComplete="current-password"
                                    autoFocus
                                    value={password}
                                    onChange={event => setPassword(event.target.value)}
                                    onKeyDown={event => { if (event.key === "Enter") void handleConfirm(); }}
                                    disabled={isSaving}
                                />
                            </div>
                        )}
                        {error && <p className="feedback-error" role="alert">{error}</p>}
                        <div className="feedback-actions">
                            <button
                                type="button"
                                className="btn btn-secondary"
                                // The safe choice gets focus; stepping down focuses the password instead.
                                autoFocus={!steppingDown}
                                onClick={closeDialog}
                                disabled={isSaving}
                            >
                                {t("learnerProgress.detail.roleConfirmCancel")}
                            </button>
                            <button
                                type="button"
                                className="btn btn-primary"
                                onClick={handleConfirm}
                                disabled={isSaving || (steppingDown && !password.trim())}
                            >
                                {isSaving
                                    ? t("learnerProgress.detail.roleSaving")
                                    : t(
                                        promoting
                                            ? "learnerProgress.detail.promoteConfirmButton"
                                            : steppingDown
                                                ? "learnerProgress.detail.stepDownConfirmButton"
                                                : "learnerProgress.detail.demoteConfirmButton"
                                    )}
                            </button>
                        </div>
                    </div>
                </div>
            )}
        </section>
    );
};

export default RoleChangeSection;
