import {lazy, Suspense} from "react";
import {useTranslation} from "react-i18next";

// The statistics page (with its chart library) is loaded only when first opened.
const Statistics = lazy(() => import("./Statistics"));

const LazyStatistics = () => {
    const { t } = useTranslation();
    return (
        <Suspense fallback={<p role="status">{t("common.loading")}</p>}>
            <Statistics />
        </Suspense>
    );
};

export default LazyStatistics;
