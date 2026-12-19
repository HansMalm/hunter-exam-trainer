import {useEffect, useState} from "react";
import {Link} from "react-router-dom";
import {useTranslation} from "react-i18next";
import {Lock} from "lucide-react";
import TinLidLayout from "../../components/auth/TinLidLayout";
import {checkResetToken, resetPassword} from "../../services/authService";
import {backendCode, isServerUnreachable, serverUnreachableText} from "../../services/apiErrors";
import {PASSWORD_ERROR_KEYS, passwordProblem} from "../../utils/password";

const ResetPassword = () => {
    const {t} = useTranslation();
    const [token] = useState(() => new URLSearchParams(window.location.hash.slice(1)).get("token") ?? "");
    const [password, setPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [error, setError] = useState("");
    const [waitNotice, setWaitNotice] = useState("");
    const [message, setMessage] = useState("");
    const [isLoading, setIsLoading] = useState(false);
    // "checking" until the backend has answered; a token that doesn't even look
    // right is invalid at once, without asking.
    const [linkStatus, setLinkStatus] = useState<"checking" | "valid" | "invalid">(
        () => /^[A-Za-z0-9_-]{43}$/.test(token) ? "checking" : "invalid");

    useEffect(() => {
        // Keep the bearer reset token out of the address bar and browser history.
        window.history.replaceState(window.history.state, "", window.location.pathname);
    }, []);

    // Ask the backend whether the link still works, so a used or expired link
    // is shown as invalid before the user types a password.
    useEffect(() => {
        if (linkStatus !== "checking") return;
        let active = true;
        checkResetToken(token)
            .then(() => { if (active) setLinkStatus("valid"); })
            .catch((err) => {
                if (!active) return;
                // Any other failure (e.g. the server is starting): show the form;
                // submitting checks the link again anyway.
                setLinkStatus(backendCode(err) === "INVALID_RESET_TOKEN" ? "invalid" : "valid");
            });
        return () => { active = false; };
    }, [linkStatus, token]);

    const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setError("");
        setWaitNotice("");
        if (password !== confirmPassword) {
            setError(t("resetPassword.passwordMismatch"));
            return;
        }
        const problem = passwordProblem(password);
        if (problem) {
            setError(t(PASSWORD_ERROR_KEYS[problem]));
            return;
        }
        setIsLoading(true);
        try {
            await resetPassword(token, password);
            setMessage(t("resetPassword.success"));  // Swedish text from sv.json, not the backend's English message
            setPassword("");
            setConfirmPassword("");
        } catch (err) {
            if (isServerUnreachable(err)) {
                // No answer from the server: while it may still be starting, a calm
                // "press again" notice instead of an error, as on the login page.
                const {key, isError} = serverUnreachableText();
                if (isError) setError(t(key));
                else setWaitNotice(t(key));
            }
            // The link stopped working after the page opened (used or expired meanwhile).
            else if (backendCode(err) === "INVALID_RESET_TOKEN") setLinkStatus("invalid");
            else setError(t("resetPassword.defaultError"));
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <TinLidLayout showEmblem={false}>
            <div className="auth-form-container">
                <div className="auth-form-header">
                    <h2>{t("resetPassword.title")}</h2>
                    <p>{t("resetPassword.subtitle")}</p>
                </div>
                {/* A notice that stands on its own: wine box */}
                {linkStatus === "invalid" && <p role="alert" className="auth-notice">{t("resetPassword.invalidToken")}</p>}
                {linkStatus === "valid" && !message && (
                    <form onSubmit={handleSubmit} noValidate>
                        <div className="form-field">
                            <label htmlFor="password">{t("resetPassword.passwordLabel")}</label>
                            <div className="input-wrapper">
                                <Lock size={18} />
                                <input id="password" type="password" autoComplete="new-password"
                                       required minLength={8} value={password}
                                       onChange={(e) => setPassword(e.target.value)} />
                            </div>
                        </div>
                        <div className="form-field">
                            <label htmlFor="confirmPassword">{t("resetPassword.confirmPasswordLabel")}</label>
                            <div className="input-wrapper">
                                <Lock size={18} />
                                <input id="confirmPassword" type="password" autoComplete="new-password"
                                       required minLength={8} value={confirmPassword}
                                       onChange={(e) => setConfirmPassword(e.target.value)} />
                            </div>
                        </div>
                        {error && <p role="alert" className="auth-message auth-message-error">{error}</p>}
                        {waitNotice && <p role="status" className="auth-message auth-message-wait">{waitNotice}</p>}
                        <button type="submit" className="btn btn-primary auth-primary-button" disabled={isLoading}>
                            {isLoading ? t("resetPassword.submittingButton") : t("resetPassword.submitButton")}
                        </button>
                    </form>
                )}
                {message && <div className="forgot-message" role="status">{message}</div>}
                <nav className="tin-links">
                    {!message && <Link to="/forgot-password">{t("resetPassword.requestNewLink")}</Link>}
                    <Link to="/login">{t("resetPassword.backToLogin")}</Link>
                </nav>
            </div>
        </TinLidLayout>
    );
};

export default ResetPassword;
