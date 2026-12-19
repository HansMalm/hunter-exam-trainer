import Header from "./Header";
import Sidebar from "./Sidebar";
import { sectionForPath } from "./pageSections";
import "../../styles/layout.css";
import { Outlet, useLocation } from "react-router-dom";
import { useEffect, useState } from "react";
import { useTranslation } from "react-i18next";
import apiClient from "../../api/apiClient";
import type { CurrentUserContext, CurrentUserState, User } from "../../types/user";

const Layout = () => {
    const { t } = useTranslation();
    const [currentUser, setCurrentUser] = useState<CurrentUserState>({
        user: null, isLoading: true, error: "",
    });

    const location = useLocation();

    const outletContext: CurrentUserContext = {
        ...currentUser,
        setUser: (user) => setCurrentUser({ user, isLoading: false, error: "" }),
    };

    // The page the mobile nav was opened on, or null when it is closed. The
    // nav is open only while that page is shown, so changing page closes it.
    const [navOpenOnPath, setNavOpenOnPath] = useState<string | null>(null);
    const isMobileNavOpen = navOpenOnPath === location.pathname;
    const closeMobileNav = () => setNavOpenOnPath(null);

    useEffect(() => {
        let active = true;
        apiClient<User>("/api/users/me").then((user) => {
            if (active) setCurrentUser({ user, isLoading: false, error: "" });
        }).catch(() => {
            if (active) setCurrentUser({
                user: null,
                isLoading: false,
                error: t("layout.userLoadError"),
            });
        });
        return () => { active = false; };
    }, [t]);

    return (
        <div className="layout">
            <Header
                onMenuToggle={() => setNavOpenOnPath(isMobileNavOpen ? null : location.pathname)}
            />

            <div className="layout-body">
                <Sidebar
                    user={currentUser.user}
                    isOpen={isMobileNavOpen}
                    onClose={closeMobileNav}
                />

                {isMobileNavOpen && (
                    <div
                        className="sidebar-backdrop"
                        onClick={closeMobileNav}
                        aria-hidden="true"
                    />
                )}

                <main className="main-content" data-section={sectionForPath(location.pathname)}>
                    <Outlet context={outletContext} />
                </main>
            </div>
        </div>
    );
};

export default Layout;
