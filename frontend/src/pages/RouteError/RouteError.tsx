import {Link, useRouteError} from "react-router-dom";
import {useTranslation} from "react-i18next";
import {useEffect} from "react";
import {getTokenStatus} from "../../utils/authToken";
import "../../styles/notfound.css";

/**
 * Shown by the router when a page can't be shown, e.g. when a page that is
 * loaded separately (Statistik) can't be downloaded: offline before the first
 * visit, or an old tab after a new version was deployed. Reloading fetches the
 * current files, so "Försök igen" reloads the whole page.
 */
const RouteError = () => {
    const {t} = useTranslation();
    const error = useRouteError();
    const isLoggedIn = getTokenStatus() === "valid";

    // The details are for developers: in the console, not on the page.
    useEffect(() => {
        console.error("Page could not be shown:", error);
    }, [error]);

    return (
        <div className="not-found" role="alert">
            <h1>{t("routeError.title")}</h1>
            <p>{t("routeError.message")}</p>
            <button type="button" className="btn btn-primary" onClick={() => window.location.reload()}>
                {t("routeError.retryButton")}
            </button>
            <Link to={isLoggedIn ? "/dashboard" : "/login"} className="btn btn-secondary">
                {isLoggedIn ? t("notFound.dashboardButton") : t("notFound.loginButton")}
            </Link>
        </div>
    );
};

export default RouteError;
