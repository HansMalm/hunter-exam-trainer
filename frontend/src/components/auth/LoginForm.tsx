import {useEffect, useState} from "react";
import { Link, useNavigate, useLocation } from "react-router-dom";
import {Eye, EyeOff, Lock, Mail} from "lucide-react";
import "../../styles/auth.css";
import {
    checkGoogleLoginEnabled,
    loginUser
} from "../../services/authService";
import { API_BASE_URL } from "../../api/apiClient";
import { errorStatus, isServerUnreachable, serverUnreachableText } from "../../services/apiErrors";
import { isValidEmail } from "../../utils/email";
import { useTranslation } from "react-i18next";

interface LoginFormProps {
    // A message from before the form was shown, e.g. "your session has
    // expired" (from the page address). Shown at the top of the form.
    notice?: string | null;
}

const LoginForm = ({ notice }: LoginFormProps) => {

    const { t } = useTranslation();
    const navigate = useNavigate();
    const location = useLocation();
    const [successMessage] = useState(
        (location.state as { accountCreated?: boolean })?.accountCreated
        ? t("auth.accountCreatedSuccess")
            : ""
    );

    const [showPassword, setShowPassword] = useState(false);

    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [isLoading, setIsLoading] = useState(false);
    const [googleEnabled, setGoogleEnabled] = useState(false);
    const [error, setError] = useState("");
    // A calm notice instead of an error while the server is still starting.
    const [waitNotice, setWaitNotice] = useState("");

    useEffect(() => {
        checkGoogleLoginEnabled().then(setGoogleEnabled);
    }, []);

    // Show the message once: clear the router state so a refresh or the
    // back button no longer has it
    useEffect(() => {
        if ((location.state as { accountCreated?: boolean } | null)?.accountCreated) {
            navigate(location.pathname, { replace: true, state: null });
        }
    }, [location.pathname, location.state, navigate]);

    const handleLogin = async (e: React.FormEvent) => {
        e.preventDefault();
        setWaitNotice("");
        setError(""); // clear the message from the previous attempt

        if(!email || !password) {
            setError(t("auth.enterEmailAndPassword"));
            return;
        }
        if (!isValidEmail(email)) {
            setError(t("errors.INVALID_EMAIL"));
            return;
        }

        try {
            setIsLoading(true);
            setError("");
            setWaitNotice("");

            const response = await loginUser({
                email,
                password,
            });

            localStorage.setItem("token", response.token);

            navigate("/dashboard");

        } catch (error) {
            console.error("Login/API error:", error);
            if (isServerUnreachable(error)) {
                const {key, isError} = serverUnreachableText();
                if (isError) setError(t(key));
                else setWaitNotice(t(key));
            } else if ((errorStatus(error) ?? 0) >= 500) {
                setError(t("errors.UNKNOWN_ERROR"));
            } else {
                setError(t("errors.INVALID_CREDENTIALS"));
            }
        } finally {
            setIsLoading(false);
        }

    };

    const handleGoogleLogin = () => {
        window.location.href = `${API_BASE_URL}/oauth2/authorization/google`;
    };

    return (
        <div className="auth-form-container">

            {notice && (
                <p role="alert" className="auth-notice">{notice}</p>
            )}

            {successMessage && (
                <p role="status" className="auth-message auth-message-success">
                    {successMessage}
                </p>
            )}

            <form onSubmit={handleLogin} noValidate>
                <div className="form-field">
                    <label htmlFor="email">{t("auth.emailLabel")}</label>

                    <div className="input-wrapper">

                        <Mail size={18} />
                        <input
                            id="email"
                            type="email"
                            placeholder={t("auth.emailPlaceholder")}
                            value={email}
                            onChange={(e) => setEmail(e.target.value)}
                        />

                    </div>
                </div>

                <div className="form-field">
                    <label htmlFor="password">{t("auth.passwordLabel")}</label>

                    <div className="input-wrapper">

                        <Lock size={18} />
                        <input
                            id="password"
                            type={showPassword ? "text" : "password"}
                            placeholder={t("auth.passwordPlaceholder")}
                            value={password}
                            onChange={(e) => setPassword(e.target.value)}
                        />

                        <button
                            type="button"
                            className="password-toggle"
                            onClick={() => setShowPassword(!showPassword)}
                            aria-label={showPassword ? t("auth.hidePassword") : t("auth.showPassword")}
                        >
                            {showPassword ? <EyeOff size={18} /> : <Eye size={18} /> }
                        </button>

                    </div>

                </div>

                {error && (
                    <p role="alert" className="auth-message auth-message-error">
                        {error}
                    </p>
                )}

                {waitNotice && (
                    <p role="status" className="auth-message auth-message-wait">
                        {waitNotice}
                    </p>
                )}

                <button
                    type="submit"
                    className="btn btn-primary auth-primary-button"
                    disabled={isLoading}
                >
                    {isLoading ? t("auth.loggingIn") : t("auth.loginButton")}
                </button>
            </form>

            {/* Google login is only shown when the backend has it configured. */}
            {googleEnabled && (
                <>
                    <div className="auth-divider">
                        <span>{t("common.or")}</span>
                    </div>

                    <div className="auth-secondary-actions">
                        <button
                            type="button"
                            className="btn btn-secondary auth-secondary-button"
                            onClick={handleGoogleLogin}
                        >
                            {t("auth.continueWithGoogle")}
                        </button>
                    </div>
                </>
            )}

            {/* The two links at the bottom of the lid (mockup) */}
            <nav className="tin-links">
                <Link to="/forgot-password">{t("auth.forgotPassword")}</Link>
                <Link to="/register">{t("auth.createAccountLink")}</Link>
            </nav>
        </div>
    );
};

export default LoginForm;
