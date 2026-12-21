import {useTranslation} from "react-i18next";
import {Check, X} from "lucide-react";
import "../../styles/statistics.css";

/**
 * Pass/fail of a mock exam as a check or a cross in a circle. The icon is
 * hidden from screen readers; the label says it in words.
 */
const PassMark = ({passed}: {passed: boolean}) => {
    const {t} = useTranslation();

    return (
        <span
            className={`pass-mark ${passed ? "pass-mark--passed" : "pass-mark--failed"}`}
            role="img"
            aria-label={passed ? t("result.passed") : t("result.failed")}
        >
            {passed
                ? <Check size={14} strokeWidth={3} aria-hidden="true" />
                : <X size={14} strokeWidth={3} aria-hidden="true" />}
        </span>
    );
};

export default PassMark;
