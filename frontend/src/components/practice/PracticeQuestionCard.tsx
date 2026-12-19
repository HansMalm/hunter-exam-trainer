import { type Ref, useEffect, useRef, useState } from "react";
import { useTranslation } from "react-i18next";
import "../../styles/practice.css";
import type { PracticeQuestion } from "../../types/practiceQuestions";
import type { PracticeAnswerResponse } from "../../types/practiceAttempt";
import QuestionImage from "../common/QuestionImage";
import FeedbackDialog from "../feedback/FeedbackDialog";

interface PracticeQuestionProps {
    question: PracticeQuestion;
    selectedAnswer: string | null;
    // The server's check of the answer; null until the answer is checked.
    feedback: PracticeAnswerResponse | null;
    // True while the answer is on its way to the server.
    isChecking?: boolean;
    // Called when an option is picked; picking also checks the answer.
    onAnswerSelect: (answerId: string) => void;
    // The answer options, for the page's scrolling (see useQuestionScroll).
    answersRef?: Ref<HTMLDivElement>;
    // The whole card (options, feedback, report link), for the scrolling after
    // an answer is checked (see useFeedbackScroll).
    cardRef?: Ref<HTMLDivElement>;
}

const PracticeQuestionCard = ({
                                  question,
                                  selectedAnswer,
                                  feedback,
                                  isChecking = false,
                                  onAnswerSelect,
                                  answersRef,
                                  cardRef
                              }: PracticeQuestionProps) => {

    const { t } = useTranslation();

    // A handle to the feedback box on the page, so we can move focus to it.
    const feedbackRef = useRef<HTMLDivElement>(null);
    const showFeedback = feedback !== null;
    // The first pick is final: once an option is picked (and while it is being
    // checked), no option can be picked again.
    const isLocked = selectedAnswer !== null || isChecking || showFeedback;
    // True while the "report a problem" dialog is open.
    const [isReporting, setIsReporting] = useState(false);

    // When the feedback appears, move focus to it. The options are disabled at
    // that moment, so without this, focus falls back to the whole page and screen
    // readers announce the page title instead of the feedback.
    useEffect(() => {
        if (showFeedback) {
            // preventScroll: the page scrolls itself (useFeedbackScroll), so the
            // feedback ends above the bottom bar instead of under it.
            feedbackRef.current?.focus({ preventScroll: true });
        }
    }, [showFeedback]);

    // Which option the server says is correct (option ids are the letters A-D).
    const isCorrectOption = (optionId: string) => feedback?.correctOption === optionId;

    return (
        <section className="practice-question">

            <div className="practice-question-card" ref={cardRef}>
                <QuestionImage imageUrl={question.imageUrl} questionText={question.question} />
                <h2>{question.question}</h2>

                <div className="practice-answer-options" ref={answersRef}>
                    {question.options.map((option) => (

                        // Buttons, not radio buttons: arrow keys move the choice in a
                        // radio group, which would send an answer while just moving
                        // through the options. Tab moves, Enter or Space picks.
                        <button
                            type="button"
                            key={option.id}
                            className={`practice-answer ${
                                selectedAnswer === option.id
                                    ? showFeedback
                                        ? feedback.correct
                                            ? "correct"
                                            : "incorrect"
                                        : "selected"
                                    : isCorrectOption(option.id)
                                        ? "correct"
                                        : ""
                            }`}
                            aria-pressed={selectedAnswer === option.id}
                            disabled={isLocked}
                            onClick={() => onAnswerSelect(option.id)}
                        >
                            {option.answer}
                        </button>

                    ))}
                </div>

                {feedback && (
                    <div
                        ref={feedbackRef}
                        tabIndex={-1}
                        className={
                            feedback.correct
                                ? "answer-feedback correct"
                                : "answer-feedback incorrect"
                        }
                    >
                        {
                            feedback.correct ?
                                (<p>{t("practice.correct")}</p>):
                                (<p>{t("practice.incorrect")}{" "}
                                    <strong>
                                        {
                                            question.options.find(
                                                (option) => isCorrectOption(option.id)
                                            )?.answer
                                        }
                                    </strong>
                                </p>)
                        }
                    </div>
                )}

                <button type="button" className="practice-report-button" onClick={() => setIsReporting(true)}>
                    {t("feedback.reportQuestion")}
                </button>

            </div>

            {isReporting && (
                <FeedbackDialog
                    initialType="QUESTION"
                    // The question's id comes as text ("12") on the practice pages.
                    questionId={Number(question.id)}
                    onClose={() => setIsReporting(false)}
                />
            )}

        </section>
    );
};

export default PracticeQuestionCard;
