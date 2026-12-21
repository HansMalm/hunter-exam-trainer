import "../../styles/admin.css";
import { useEffect, useRef } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { NavLink, useLocation } from "react-router-dom";
import { useTranslation } from "react-i18next";
import { ADMIN_PAGES } from "./adminPages";
import { useAdminFeedbackCount } from "../../hooks/useAdminFeedbackCount";
import { useScrollHints } from "../../hooks/useScrollHints";

// The row of tabs on every admin page. Pinned under the header while the page
// scrolls (admin.css); the current page is marked by NavLink ("active" class
// and aria-current="page"), also on pages below it, e.g. a participant's page.
// Tabs that don't fit are reached by scrolling the row sideways; a thin arrow
// shows on each side that has more (only a hint, not a button).
const AdminTabs = () => {
    const { t } = useTranslation();
    const { count } = useAdminFeedbackCount();
    const { pathname } = useLocation();
    const stripRef = useRef<HTMLDivElement>(null);
    const more = useScrollHints(stripRef);

    // The current page's tab is always in view: centred where there is room.
    // Only the row scrolls, never the page (scrollIntoView could move both).
    useEffect(() => {
        const strip = stripRef.current;
        const tab = strip?.querySelector<HTMLElement>("[aria-current='page']");
        if (!strip || !tab) return;
        strip.scrollLeft = tab.offsetLeft - (strip.clientWidth - tab.offsetWidth) / 2;
    }, [pathname]);

    return (
        <nav className="admin-tabs" aria-label={t("layout.navAdmin")}>
            <div className="admin-tabs-strip" ref={stripRef}>
                {ADMIN_PAGES.map(({ path, labelKey, icon: Icon }) => (
                    <NavLink key={path} to={path} className="admin-tab">
                        <Icon size={18} aria-hidden="true" />
                        {t(labelKey)}
                        {path === "/admin/feedback" && count !== null && count > 0 && (
                            <span className="admin-tab-count"
                                  aria-label={t("feedback.admin.unhandledCount", { count })}>
                                {count}
                            </span>
                        )}
                    </NavLink>
                ))}
            </div>
            {more.before && (
                <span className="admin-tabs-more admin-tabs-more--before" aria-hidden="true">
                    <ChevronLeft size={18} strokeWidth={1.5} />
                </span>
            )}
            {more.after && (
                <span className="admin-tabs-more admin-tabs-more--after" aria-hidden="true">
                    <ChevronRight size={18} strokeWidth={1.5} />
                </span>
            )}
        </nav>
    );
};

export default AdminTabs;
