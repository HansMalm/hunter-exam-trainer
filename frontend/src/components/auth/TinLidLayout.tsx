import type { ReactNode } from "react";
import { useTranslation } from "react-i18next";
import cornerLarge from "../../assets/images/tin-box/corner-large.svg";
import cornerSmall from "../../assets/images/tin-box/corner-small.svg";
import emblemRing from "../../assets/images/tin-box/emblem-ring-laurel.svg";
import stag from "../../assets/images/tin-box/stag-brass.png";
import "../../styles/auth.css";

interface TinLidLayoutProps {
    children: ReactNode;
    // The stag emblem and slogan. Shown on login; the follow-up pages
    // (register, forgot and reset password) leave them out to stay short.
    showEmblem?: boolean;
}

/*
 * Shared frame for the login, registration and password pages:
 * the tin lid with brass corners, the app name, the stag emblem and the
 * slogan. Each page puts its own form and links inside as children.
 * The images are decoration only (alt=""), so the page reads the same
 * if they fail to load.
 */
const TinLidLayout = ({ children, showEmblem = true }: TinLidLayoutProps) => {
    const { t } = useTranslation();

    return (
        <div className="tin-page">
            <main className="tin-lid">
                <img className="tin-corner tin-corner-top-left" src={cornerLarge} alt="" width={100} height={100} />
                <img className="tin-corner tin-corner-top-right" src={cornerLarge} alt="" width={100} height={100} />
                <img className="tin-corner tin-corner-bottom-left" src={cornerSmall} alt="" width={80} height={80} />
                <img className="tin-corner tin-corner-bottom-right" src={cornerSmall} alt="" width={80} height={80} />

                <header className="tin-header">
                    <h1 className="tin-title">{t("brand.title")}</h1>
                    {showEmblem && (
                        <>
                            <div className="tin-emblem" aria-hidden="true">
                                <img className="tin-emblem-ring" src={emblemRing} alt="" width={270} height={270} />
                                <img className="tin-emblem-stag" src={stag} alt="" width={214} height={214} />
                            </div>
                            <p className="tin-slogan">{t("auth.slogan")}</p>
                        </>
                    )}
                </header>

                <div className="tin-content">{children}</div>
            </main>
        </div>
    );
};

export default TinLidLayout;
