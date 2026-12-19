import { useEffect, useRef, useState, useSyncExternalStore } from "react";
import { useTranslation } from "react-i18next";
import { getServerStatus, setServerStatus, subscribeServerStatus } from "../../api/serverStatus";
import { API_BASE_URL, SERVER_UNAVAILABLE_STATUSES } from "../../api/apiClient";
import "../../styles/server-status.css";

// How often the banner checks in the background, and how long "starting"
// may last before it turns red. Render has been measured to take about
// 2½–3 minutes to wake; 5 minutes leaves room for a slow start.
const CHECK_INTERVAL_MS = 3_000;
const GIVE_UP_AFTER_MS = 300_000;

// One shared message for the whole app when the backend is slow to answer
// or can't be reached. The pages keep their own "Loading…" and
// "Failed to load …" messages; this explains why.
const ServerStatusBanner = () => {
    const { t } = useTranslation();
    // Re-renders this component whenever the server status changes.
    const status = useSyncExternalStore(subscribeServerStatus, getServerStatus);
    const [isChecking, setIsChecking] = useState(false);
    const [stillDown, setStillDown] = useState(false);
    const checkInFlight = useRef(false);
    const [previousStatus, setPreviousStatus] = useState(status);

    // Forget "still down" when the server answers again. Done while rendering
    // instead of in an effect, so there is no extra render with stale state.
    if (status !== previousStatus) {
        setPreviousStatus(status);
        if (status === "ok") setStillDown(false);
    }

    useEffect(() => {
        if (status === "ok") return undefined;

        let cancelled = false;
        const check = async () => {
            if (checkInFlight.current) return;
            checkInFlight.current = true;
            try {
                const response = await fetch(API_BASE_URL, { cache: "no-store" });
                // 502/503/504 is the host's error page, not our backend.
                if (!cancelled && !SERVER_UNAVAILABLE_STATUSES.includes(response.status)) {
                    setServerStatus("ok");
                }
            } catch {
                // Still down: the next tick tries again.
            } finally {
                checkInFlight.current = false;
            }
        };
        const intervalId = setInterval(check, CHECK_INTERVAL_MS);

        // Only "starting" can turn red here; "unreachable" is already red.
        const giveUpId =
            status === "starting"
                ? setTimeout(() => setServerStatus("unreachable"), GIVE_UP_AFTER_MS)
                : undefined;

        return () => {
            cancelled = true;
            clearInterval(intervalId);
            clearTimeout(giveUpId);
        };
    }, [status]);

    // "Try again" first checks that the backend answers, then reloads.
    // Same rule as the background check: the request must succeed and the
    // status must not be 502/503/504 (the host's error page).
    const handleTryAgain = async () => {
        setIsChecking(true);
        setStillDown(false);
        try {
            const response = await fetch(API_BASE_URL, { cache: "no-store" });
            if (SERVER_UNAVAILABLE_STATUSES.includes(response.status)) {
                throw new Error("Host error page");
            }
        } catch {
            setStillDown(true);
            setIsChecking(false);
            return;
        }
        setIsChecking(false);

        // A reload would end a running mock exam (a new start closes it), so
        // on the exam page only hide the banner; the exam just continues.
        if (window.location.pathname === "/exam") {
            setServerStatus("ok");
            return;
        }
        // Other pages fetch their data again.
        window.location.reload();
    };

    if (status === "ok") return null;

    if (status === "starting") {
        return (
            <div className="server-status-banner server-status-banner--starting" role="status">
                {t("serverStatus.starting")}
            </div>
        );
    }


    return (
        <div className="server-status-banner" role="alert">
            <span>
                {t("serverStatus.error")}
                {stillDown && <> {t("serverStatus.stillDown")}</>}
            </span>
            <button type="button" onClick={handleTryAgain} disabled={isChecking}>
                {t("serverStatus.tryAgain")}
            </button>
        </div>
    );
};

export default ServerStatusBanner;
