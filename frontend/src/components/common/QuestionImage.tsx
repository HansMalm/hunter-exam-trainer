import {useState} from "react";
import "../../styles/question-image.css";
import {isQuestionImageUrl} from "../../utils/questionImageUrl";
import {useTranslation} from "react-i18next";

function LoadableImage({url, questionText}: {url: string; questionText: string}) {
    const {t} = useTranslation();
    const [failed, setFailed] = useState(false);
    if (failed) return <p className="question-image-unavailable" role="status">{t("questionImage.unavailable")}</p>;
    return (
        <div className="question-image-frame">
            <img className="question-image" src={url} alt={t("questionImage.alt", {questionText})}
                 onError={() => setFailed(true)} />
        </div>
    );
}

export default function QuestionImage({imageUrl, questionText}: {
    imageUrl?: string | null; questionText: string;
}) {
    const url = imageUrl?.trim();
    if (!url || !isQuestionImageUrl(url)) return null;
    return <LoadableImage key={url} url={url} questionText={questionText} />;
}
