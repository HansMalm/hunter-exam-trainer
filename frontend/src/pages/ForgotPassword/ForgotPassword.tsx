import {useState} from "react";
import {Link} from "react-router-dom";
import {useTranslation} from "react-i18next";
import {Mail} from "lucide-react";
import TinLidLayout from "../../components/auth/TinLidLayout";
import {forgotPassword} from "../../services/authService.ts";
import {isValidEmail} from "../../utils/email";
import {isServerUnreachable, serverUnreachableText} from "../../services/apiErrors";

const ForgotPassword = () => {
    const {t} = useTranslation();

    const [email, setEmail] = useState("");
    const [message, setMessage] = useState("");
    const [error, setError] = useState("");
    const [waitNotice, setWaitNotice] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setWaitNotice("");

        if (!email) {
            setError(t("forgotPassword.emptyEmailAlert"));
            return;
        }
        if (!isValidEmail(email)) {
            setError(t("errors.INVALID_EMAIL"));
            return;
        }

        try {
            setIsLoading(true);
            setError("");
            setMessage("");

            await forgotPassword(email);

            setMessage(t("forgotPassword.sent"));  // Swedish text from sv.json, not the backend's English message

        } catch (error) {
            // No answer from the server: while it may still be starting, a calm
            // "press again" notice instead of an error, as on the login page.
            if (isServerUnreachable(error)) {
                const {key, isError} = serverUnreachableText();
                if (isError) setError(t(key));
                else setWaitNotice(t(key));
                return;
            }
            setError(t("forgotPassword.defaultError"));
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <TinLidLayout showEmblem={false}>
            <div className="auth-form-container">

                <div className="auth-form-header">
                    <h2>{t("forgotPassword.title")}</h2>
                    <p>
                        {t("forgotPassword.subtitle")}
                    </p>
                </div>

                <form onSubmit={handleSubmit} noValidate>
                    <div className="form-field">
                        <label htmlFor="email">
                            {t("forgotPassword.emailLabel")}
                        </label>

                        <div className="input-wrapper">
                            <Mail size={18} />
                            <input
                                id="email"
                                type="email"
                                required
                                autoComplete="email"
                                placeholder={t("forgotPassword.emailPlaceholder")}
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                            />
                        </div>
                    </div>

                    {/* Short error after pressing the button: light red text above it */}
                    {error && <p role="alert" className="auth-message auth-message-error">{error}</p>}
                    {waitNotice && <p role="status" className="auth-message auth-message-wait">{waitNotice}</p>}

                    <button
                        type="submit"
                        className="btn btn-primary auth-primary-button"
                        disabled={isLoading}
                    >
                        {isLoading ? t("forgotPassword.submittingButton") : t("forgotPassword.submitButton")}
                    </button>
                </form>

                {message && (
                    <div className="forgot-message" role="status">
                        <p>{message}</p>
                    </div>
                )}

                <nav className="tin-links">
                    <Link to="/login">{t("forgotPassword.backToLogin")}</Link>
                </nav>
            </div>
        </TinLidLayout>
    );
};

export default ForgotPassword;
