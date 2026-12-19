import {Navigate, Outlet, useOutletContext} from "react-router-dom";
import {useTranslation} from "react-i18next";
import {UserRole, type CurrentUserContext} from "../../types/user";
import {AdminFeedbackCountProvider} from "../admin/AdminFeedbackCount";
import AdminTabs from "../admin/AdminTabs";

const AdminRoute = () => {
    const { t } = useTranslation();
    const currentUser = useOutletContext<CurrentUserContext>();
    const {user, isLoading, error} = currentUser;

    if (isLoading) return <p role="status">{t("common.loadingUserDetails")}</p>;
    if (error) return <p role="alert">{error}</p>;
    if (user?.role !== UserRole.ADMIN) return <Navigate to="/dashboard" replace />;

    // Forward Layout's whole context to admin sub-pages (LearnerDetailPage needs
    // the user to detect your own page, and setUser after stepping down);
    // react-router's Outlet does not chain contexts.
    // The tabs sit above every admin page, in the same place on each.
    // The unhandled feedback number is shared by all admin pages (the Feedback tab).
    return (
        <AdminFeedbackCountProvider>
            <AdminTabs />
            <Outlet context={currentUser} />
        </AdminFeedbackCountProvider>
    );
};

export default AdminRoute;
