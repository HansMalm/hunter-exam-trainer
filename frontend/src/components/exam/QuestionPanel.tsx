import "../../styles/exam.css";
import type { Ref } from "react";
import { useTranslation } from "react-i18next";
import type { ExamQuestion } from "../../types/examQuestion.ts";
import type { AnswerSyncStatus } from "../../hooks/useExamAnswerSync";
import QuestionImage from "../common/QuestionImage";

interface QuestionPanelProps {
    question: ExamQuestion;
    selectedAnswer?: string;
    onAnswerChange: (answerId: string) => void;
    disabled?: boolean;
    answerStatus?: AnswerSyncStatus;
    // The answer options, for the page's scrolling (see useQuestionScroll).
    answersRef?: Ref<HTMLDivElement>;
}

const QuestionPanel = ({
                           question,
                           selectedAnswer,
                           onAnswerChange,
                           disabled = false,
                           answerStatus = "saved",
                           answersRef,
                       }: QuestionPanelProps) => {

    const { t } = useTranslation();

    const options = [
        { id: "A", text: question.optionA },
        { id: "B", text: question.optionB },
        { id: "C", text: question.optionC },
        { id: "D", text: question.optionD }
    ];

    return (
        <section className="question-panel">

            <div className="question-card">
                <QuestionImage imageUrl={question.imageUrl} questionText={question.questionText} />
                <h3>{question.questionText}</h3>
            </div>

            <div className="answer-options" ref={answersRef}>
                {/* Show the alert ONLY if the save actually failed or was rejected */}
                {answerStatus === "unsaved" && (
                    <p role="status" className="exam-unsaved-status">
                        {t("exam.unsavedAnswer")}
                    </p>
                )}
                {answerStatus === "blocked" && (
                    <p role="alert" className="exam-blocked-status">
                        {t("exam.blockedAnswer")}
                    </p>
                )}

                {options.map((option) => (

                    <label
                        key={option.id}
                        className={`answer-option ${
                            selectedAnswer === option.id ? "selected" : ""
                        }`}
                    >
                        <input
                            type="radio"
                            name={`question-${question.id}`}
                            value={option.id}
                            checked={selectedAnswer === option.id}
                            disabled={disabled}
                            onChange={() => onAnswerChange(option.id)}
                        />

                        <span>{option.text}</span>

                    </label>
                ))}

            </div>

        </section>
    );
};

export default QuestionPanel;
