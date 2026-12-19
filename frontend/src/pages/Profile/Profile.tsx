import { useOutletContext } from "react-router-dom";
import { useTranslation } from "react-i18next";
import PageTitle from "../../components/common/PageTitle";
import "../../styles/profile.css";
import UserInformation from "../../components/profile/UserInformation";
import AccountSettings from "../../components/profile/AccountSettings";
import ResultSharingSettings from "../../components/profile/ResultSharingSettings";
import DangerZone from "../../components/profile/DangerZone";
import LegalLinks from "../../components/legal/LegalLinks";
import { UserRole, type CurrentUserContext } from "../../types/user";

const Profile = () => {
    const { t } = useTranslation();
    const { user } = useOutletContext<CurrentUserContext>();

    return (
        <div className="profile">
            <PageTitle
                title={t("profile.title")}
                subtitle={t("profile.subtitle")}
            />
            <UserInformation />
            <AccountSettings />
            {/* Sharing results with course leaders only concerns students. */}
            {user?.role === UserRole.STUDENT && <ResultSharingSettings />}
            <DangerZone />
            <LegalLinks />
        </div>
    );
};

export default Profile;
