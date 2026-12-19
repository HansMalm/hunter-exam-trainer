import apiClient from "../../api/apiClient";
import "../../styles/auth.css";
import {useState} from "react";
import { Link, useNavigate } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { Eye, EyeOff } from "lucide-react";
import LegalDialog from "../legal/LegalDialog";
import TermsContent from "../legal/TermsContent";
import PrivacyContent from "../legal/PrivacyContent";
import { errorStatus, isServerUnreachable, serverUnreachableText } from "../../services/apiErrors";
import { isValidEmail } from "../../utils/email";
import { PASSWORD_ERROR_KEYS, passwordProblem } from "../../utils/password";

const RegisterForm = () => {

    const { t } = useTranslation();
    const { t: tLegal } = useTranslation("legal");
    const navigate = useNavigate();

    const [showPassword, setShowPassword] = useState(false);
    const [showConfirmPassword, setShowConfirmPassword] = useState(false);

    const [fullName, setFullName] = useState("");
    const [email, setEmail] = useState("");
    const [password, setPassword] = useState("");
    const [confirmPassword, setConfirmPassword] = useState("");
    const [acceptedTerms, setAcceptedTerms] = useState(false);
    // Which legal text is open in a pop-up, if any.
    const [openLegal, setOpenLegal] = useState<"terms" | "privacy" | null>(null);

    const [error, setError] = useState("");
    // A calm notice instead of an error while the server is still starting.
    const [waitNotice, setWaitNotice] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    // Handles form submission for new user registration
    const handleRegister = async (e: React.FormEvent<HTMLFormElement>) => {
        e.preventDefault();
        setWaitNotice("");
    // Validates that all form fields are populated
        if (!fullName || !email || !password || !confirmPassword) {
            setError(t("errors.MISSING_FIELDS"));
            return;
        }
    // Validates the email format (the form has noValidate, so the browser doesn't)
        if (!isValidEmail(email)) {
            setError(t("errors.INVALID_EMAIL"));
            return;
        }
    // Validates that password matches confirm password
        if (password !== confirmPassword) {
            setError(t("errors.PASSWORD_MISMATCH"));
            return;
        }
    // Validates the password rule (same rule as the backend)
        const problem = passwordProblem(password);
        if (problem) {
            setError(t(PASSWORD_ERROR_KEYS[problem]));
            return;
        }
    // Validates that the user accepted terms and conditions
        if (!acceptedTerms) {
            setError(t("errors.TERMS_REQUIRED"));
            return;
        }
    // Sets loading state to true during API request
        setIsLoading(true);
        setError("");
        setWaitNotice("");

        try {
            await apiClient("/api/auth/register", {
                method: "POST",
                body: JSON.stringify({
                    fullName,
                    email,
                    password,
                }),
            });
    // Redirects user to login page after successful registration
            navigate("/login", { state: { accountCreated: true } });
        } catch (err: unknown) {
            if (isServerUnreachable(err)) {
                const {key, isError} = serverUnreachableText();
                if (isError) setError(t(key));
                else setWaitNotice(t(key));
            } else if (errorStatus(err) === 409) {
                setError(t("errors.EMAIL_TAKEN"));
            } else {
                setError(t("auth.registerFailed"));
            }
        } finally {
            setIsLoading(false);
        }
    };

    return (
        <div className="auth-form-container">

            <div className="auth-form-header">
                <h2>{t("auth.registerTitle")}</h2>
            </div>

            <form onSubmit={handleRegister} noValidate>
                <div className="register-fields">
                    {/* Full Name */}
                    <div className="form-field">
                        <label htmlFor="fullName">
                            {t("auth.fullNameLabel")}
                        </label>
                        <div className="input-wrapper">
                            <input
                                id="fullName"
                                type="text"
                                placeholder={t("auth.fullNamePlaceHolder")}
                                value={fullName}
                                onChange={(e) => setFullName(e.target.value)}
                            />
                        </div>
                    </div>

                    {/* Email */}
                    <div className="form-field">
                        <label htmlFor="email">
                            {t("auth.emailLabel")}
                        </label>
                        <div className="input-wrapper">
                            <input
                                id="email"
                                type="email"
                                placeholder={t("auth.emailPlaceholder")}
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                            />
                        </div>
                    </div>

                    {/* Password */}
                    <div className="form-field">
                        <label htmlFor="password">
                            {t("auth.passwordLabel")}
                        </label>
                        <div className="input-wrapper">
                            <input
                                id="password"
                                type={showPassword ? "text" : "password"}
                                placeholder={t("auth.createPasswordPlaceholder")}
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

                    {/* Confirm Password */}
                    <div className="form-field">
                        <label htmlFor="confirmPassword">
                            {t("auth.confirmPasswordLabel")}
                        </label>
                        <div className="input-wrapper">
                            <input
                                id="confirmPassword"
                                type={showConfirmPassword ? "text" : "password"}
                                placeholder={t("auth.confirmPasswordPlaceholder")}
                                value={confirmPassword}
                                onChange={(e) => setConfirmPassword(e.target.value)}
                            />
                            <button
                                type="button"
                                className="password-toggle"
                                onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                                aria-label={showConfirmPassword ? t("auth.hidePassword") : t("auth.showPassword")}
                            >
                                {showConfirmPassword ? <EyeOff size={18} /> : <Eye size={18} /> }
                            </button>
                        </div>
                    </div>
                </div>

                {/* Terms */}
                <div className="terms-field">
                    <label className="choice-row">
                        <input
                            type="checkbox"
                            name="terms"
                            checked={acceptedTerms}
                            onChange={(e) => setAcceptedTerms(e.target.checked)}
                        />
                        <span>
                            {t("auth.termsAgreement")}{" "}
                            <button type="button" className="terms-link" onClick={() => setOpenLegal("terms")}>
                                {t("auth.termsOfUse")}
                            </button>{" "}
                            {t("auth.and")}{" "}
                            <button type="button" className="terms-link" onClick={() => setOpenLegal("privacy")}>
                                {t("auth.privacyPolicy")}
                            </button>
                        </span>
                    </label>
                </div>

                {openLegal === "terms" && (
                    <LegalDialog title={tLegal("terms.title")} onClose={() => setOpenLegal(null)}>
                        <TermsContent />
                    </LegalDialog>
                )}
                {openLegal === "privacy" && (
                    <LegalDialog title={tLegal("privacy.title")} onClose={() => setOpenLegal(null)}>
                        <PrivacyContent />
                    </LegalDialog>
                )}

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

                {/* Submit */}
                <button
                    type="submit"
                    className="btn btn-primary auth-primary-button"
                    disabled={isLoading}
                >
                    {isLoading ? t("auth.creatingAccount") : t("auth.registerButton")}
                </button>
            </form>

            {/* At the bottom of the lid, like the links on the login page */}
            <nav className="tin-links">
                <Link to="/login">{t("auth.backToLogin")}</Link>
            </nav>
        </div>
    );
};

RegisterForm.displayName = "RegisterForm";

export default RegisterForm;
