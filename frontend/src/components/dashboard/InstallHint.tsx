import {useState} from "react";
import {useTranslation} from "react-i18next";
import {X} from "lucide-react";

/** localStorage key: set once the user has closed the hint on this device. */
export const INSTALL_HINT_CLOSED_KEY = "installHintClosed";

type Platform = "android" | "ios" | "other";

// The install text per platform, written in full so every key can be found by
// searching (no "other": the hint isn't shown there).
const PLATFORM_TEXT_KEYS = {
    android: "dashboard.installHint.android",
    ios: "dashboard.installHint.ios",
} as const satisfies Record<Exclude<Platform, "other">, string>;

function detectPlatform(): Platform {
    const ua = navigator.userAgent;
    // iPads report themselves as a Mac, but a Mac has no touch screen.
    if (/iPhone|iPad|iPod/.test(ua) || (/Macintosh/.test(ua) && navigator.maxTouchPoints > 1)) {
        return "ios";
    }
    return /Android/.test(ua) ? "android" : "other";
}

/** True when the app runs from its home-screen icon instead of in a browser tab. */
function runsInstalled(): boolean {
    const iosStandalone = (navigator as Navigator & {standalone?: boolean}).standalone === true;
    return iosStandalone || window.matchMedia?.("(display-mode: standalone)").matches === true;
}

/** A card on Hem telling phone users how to install the app; closed for good once dismissed. */
const InstallHint = () => {
    const {t} = useTranslation();
    const [closed, setClosed] = useState(() => localStorage.getItem(INSTALL_HINT_CLOSED_KEY) === "true");
    const platform = detectPlatform();

    if (closed || platform === "other" || runsInstalled()) {
        return null;
    }

    const close = () => {
        localStorage.setItem(INSTALL_HINT_CLOSED_KEY, "true");
        setClosed(true);
    };

    return (
        <section className="install-hint" aria-labelledby="install-hint-title">
            <div className="install-hint-body">
                <h2 id="install-hint-title" className="install-hint-title">{t("dashboard.installHint.title")}</h2>
                <p className="install-hint-text">{t(PLATFORM_TEXT_KEYS[platform])}</p>
            </div>
            <button type="button" className="install-hint-close" onClick={close}
                    aria-label={t("dashboard.installHint.close")}>
                <X size={20} aria-hidden="true" />
            </button>
        </section>
    );
};

export default InstallHint;
