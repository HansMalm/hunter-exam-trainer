import { useBlocker, useNavigate, useParams } from "react-router-dom";
import PageTitle from "../../components/common/PageTitle";
import PracticeQuestionCard from "../../components/practice/PracticeQuestionCard";
import PracticeNavigation from "../../components/practice/PracticeNavigation";
import QuitRoundDialog from "../../components/practice/QuitRoundDialog";
import PracticeRoundResult from "../../components/practice/PracticeRoundResult";
import PracticeErrorMessage from "../../components/practice/PracticeErrorMessage";
import { errorStatus, isServerUnreachable, serverUnreachableText } from "../../services/apiErrors";
import type { PracticeQuestion } from "../../types/practiceQuestions";
import {useEffect, useRef, useState} from "react";
import { useFeedbackScroll, useQuestionScroll } from "../../hooks/useQuestionScroll";
import { useTranslation } from "react-i18next";
import type {
    OptionLetter,
    PracticeAnswerResponse,
    PracticeFinishResponse,
    PracticeStartResponse
} from "../../types/practiceAttempt";
import {
    answerPracticeQuestion,
    finishPracticeRound,
    startPracticeRound,
    startRandomPracticeRound,
    startWeakPracticeRound
} from "../../services/practiceAttemptService";

interface PracticeQuestionsProps {
    // Which round to start: "subject" (default) takes the subject from the URL,
    // "random" asks the server for questions from all subjects, and "weak" for
    // the questions the student last answered wrong.
    mode?: "subject" | "random" | "weak";
}

// The texts of the rounds that mix subjects: the page title, and the message
// when the server has no questions for the round.
const mixedRoundTexts = {
    random: { title: "practice.randomTitle", noQuestions: "practice.randomNoQuestions" },
    weak: { title: "practice.weakTitle", noQuestions: "practice.weakNoQuestions" },
};

const PracticeQuestions = ({ mode = "subject" }: PracticeQuestionsProps) => {

    const navigate = useNavigate();
    const { t } = useTranslation();
    const { subject } = useParams();

    // Random and weak rounds mix subjects: no subject in the URL, no subject name.
    const mixedTexts = mode === "subject" ? null : mixedRoundTexts[mode];
    const isMixed = mixedTexts !== null;
    const noQuestionsKey = mixedTexts?.noQuestions ?? "practice.noQuestionsYet";
    // Where "back" goes after a round: the subject list, or the mode cards.
    const backPath = isMixed ? "/practice" : "/practice/subjects";
    const backLabelKey = isMixed ? "practice.backToModes" : "practice.backToSubjects";

    const [attemptId, setAttemptId] = useState<number | null>(null);
    const [subjectName, setSubjectName] = useState("");
    const [questions, setQuestions] = useState<PracticeQuestion[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    // A translation key (e.g. "practice.loadFailed"), translated when drawn, so the
    // effect below doesn't depend on t().
    const [error, setError] = useState("");

    const [currentQuestionIndex, setCurrentQuestionIndex] = useState(0);
    // The option picked on the current question, while it is being checked (and
    // kept if the check fails, so "Försök igen" can send it again).
    const [selectedAnswer, setSelectedAnswer] = useState<OptionLetter | null>(null);
    // The server's replies, by question index, so Previous can show them again.
    const [answers, setAnswers] = useState<Record<number, { chosen: OptionLetter; check: PracticeAnswerResponse }>>({});
    // True while an answer is on its way to the server (blocks a second click).
    const [isChecking, setIsChecking] = useState(false);
    // The server's totals once the round is finished; the page then shows the result.
    const [result, setResult] = useState<PracticeFinishResponse | null>(null);
    // True while the "Quit this round?" box is shown.
    const [isConfirmingQuit, setIsConfirmingQuit] = useState(false);
    const [isQuitting, setIsQuitting] = useState(false);
    // What failed last (saving an answer, finishing, quitting), and whether the
    // server said the round is already closed (409); null when nothing failed.
    // messageKey / isNotice: set when the server didn't answer (see actionErrorFor).
    const [actionError, setActionError] = useState<{
        action: "answer" | "finish" | "quit";
        roundClosed: boolean;
        messageKey?: string;
        isNotice?: boolean;
    } | null>(null);

    // What to show after a failed action. No answer from the server: while it
    // may still be starting, a calm "press again" notice, as on the login page.
    const actionErrorFor = (action: "answer" | "finish" | "quit", error: unknown) => {
        if (isServerUnreachable(error)) {
            const {key, isError} = serverUnreachableText();
            // The wait notice in the page's own words ("svar"; the shared text says "uppgifter")
            return isError
                ? { action, roundClosed: false, messageKey: key }
                : { action, roundClosed: false, messageKey: "practice.stillStarting", isNotice: true };
        }
        return { action, roundClosed: errorStatus(error) === 409 };
    };

    // The start request for this page visit. Starting a round changes data on the
    // server (it closes the student's other open round), so it must be sent only
    // once. React's StrictMode runs the effect below twice in development; the
    // second run reuses this request instead of starting a second round.
    // A new visit (leaving and coming back) is a new component, so a new round.
    const startRequest = useRef<{ key: string; promise: Promise<PracticeStartResponse> } | null>(null);

    // True while a round is running (started, not finished). A ref, not state, so
    // the blocker below sees the change at once, e.g. when quitting navigates
    // right after finishing.
    const isRoundOpen = useRef(false);

    // Leaving the page while a round is running (menu, back button, any link)
    // asks first, with the same box as the quit button.
    const blocker = useBlocker(({ currentLocation, nextLocation }) =>
        isRoundOpen.current && currentLocation.pathname !== nextLocation.pathname);

    useEffect(() => {

        // If the round changes or the page closes before the server answers,
        // the old answer must not overwrite the new state.
        let active = true;

        const startRound = async () => {

            // One start per page visit: the mixed round's mode, or the subject in the URL.
            const startKey = isMixed ? mode : subject;
            if (!startKey) {
                setError("practice.subjectNotFound");
                setIsLoading(false);
                return;
            }

            try {

                setIsLoading(true);
                setError("");

                if (startRequest.current?.key !== startKey) {
                    startRequest.current = {
                        key: startKey,
                        promise: mode === "random" ? startRandomPracticeRound()
                            : mode === "weak" ? startWeakPracticeRound()
                            : startPracticeRound(Number(startKey))
                    };
                }
                const round = await startRequest.current.promise;
                if (!active) {
                    return;
                }

                // Option ids are the letters A-D, the same letters the server checks.
                const mappedQuestions: PracticeQuestion[] = round.questions.map((question) => ({
                    id: question.id.toString(),
                    // A mixed round has no one subject name.
                    subjectArea: round.subjectName ?? "",
                    question: question.questionText,
                    imageUrl: question.imageUrl,
                    options: [
                        { id: "A", answer: question.optionA },
                        { id: "B", answer: question.optionB },
                        { id: "C", answer: question.optionC },
                        { id: "D", answer: question.optionD }
                    ]
                }));

                setAttemptId(round.attemptId);
                isRoundOpen.current = true;
                setSubjectName(round.subjectName ?? "");
                setQuestions(mappedQuestions);

                // Start from the first question whenever a round is loaded
                setCurrentQuestionIndex(0);
                setSelectedAnswer(null);
                setAnswers({});
                setResult(null);
                setIsConfirmingQuit(false);
            }
            catch (error: unknown) {
                if (!active) {
                    return;
                }
                console.error("Failed to start practice round: ", error);
                const errorObj = error as { status?: number; message?: string };
                if (errorObj?.status === 409) {
                    // 409 means the server has no questions for this round.
                    setError(noQuestionsKey);
                } else {
                    setError("practice.loadFailed");
                }
            }
            finally {
                if (active) {
                    setIsLoading(false);
                }
            }
        };
        startRound();

        return () => {
            active = false;
        };

    }, [isMixed, mode, noQuestionsKey, subject]);

    const currentQuestion = questions[currentQuestionIndex];
    const currentAnswer = answers[currentQuestionIndex];

    // Keeps the question in view above the bottom bar on a phone.
    const questionTopRef = useRef<HTMLDivElement>(null);
    const answersRef = useRef<HTMLDivElement>(null);
    const bottomBarRef = useRef<HTMLDivElement>(null);
    useQuestionScroll(currentQuestion?.id, questionTopRef, answersRef, bottomBarRef);
    // After an answer is checked: the feedback and the report link above the bar.
    const cardRef = useRef<HTMLDivElement>(null);
    useFeedbackScroll(currentQuestion?.id, Boolean(currentAnswer?.check), questionTopRef, cardRef, bottomBarRef);

    // A 409 means the server already closed the round, so leaving shouldn't ask.
    const markRoundClosedIfConflict = (error: unknown) => {
        if (errorStatus(error) === 409) {
            isRoundOpen.current = false;
        }
    };

    // Picking an option checks it right away. The first pick is final: the server
    // keeps the first answer, and the options stay locked after it.
    const handleAnswerSelect = (answerId: string) => {
        if (currentAnswer || selectedAnswer || isChecking) {
            return;
        }
        const answer = answerId as OptionLetter;
        setSelectedAnswer(answer);
        // Pass the letter on: selectedAnswer still holds the old value until the
        // next render.
        checkAnswer(answer);
    };

    // Sends the answer to the server and keeps its reply.
    const checkAnswer = async (answer: OptionLetter) => {
        if (attemptId === null || isChecking) {
            return;
        }

        setIsChecking(true);
        setActionError(null);
        try {
            const check = await answerPracticeQuestion(attemptId, Number(currentQuestion.id), answer);
            setAnswers((previous) => ({
                ...previous,
                [currentQuestionIndex]: { chosen: answer, check }
            }));
        } catch (error) {
            console.error("Failed to save answer:", error);
            // 409: the round was closed meanwhile (e.g. a new round in another tab).
            markRoundClosedIfConflict(error);
            setActionError(actionErrorFor("answer", error));
        } finally {
            setIsChecking(false);
        }
    };

    const goToQuestion = (index: number) => {
        setCurrentQuestionIndex(index);
        setSelectedAnswer(null);
        setActionError(null);
    };

    // "Försök igen" repeats what failed.
    const retryFailedAction = () => {
        if (actionError?.action === "answer" && selectedAnswer) {
            checkAnswer(selectedAnswer);
        } else if (actionError?.action === "finish") {
            finishRound("finish");
        } else if (actionError?.action === "quit") {
            handleQuitConfirmed();
        }
    };

    const errorMessageKey = actionError?.messageKey ?? (actionError?.roundClosed
        ? "practice.roundClosed"
        : actionError?.action === "answer" ? "practice.answerFailed" : "practice.finishFailed");

    // Finishes the round on the server and shows its result. Returns the totals,
    // or null if it failed.
    const finishRound = async (action: "finish" | "quit"): Promise<PracticeFinishResponse | null> => {
        if (attemptId === null) {
            return null;
        }
        setActionError(null);
        try {
            const totals = await finishPracticeRound(attemptId);
            isRoundOpen.current = false;
            setResult(totals);
            return totals;
        } catch (error) {
            console.error("Failed to finish practice round:", error);
            markRoundClosedIfConflict(error);
            setActionError(actionErrorFor(action, error));
            return null;
        }
    };

    // Where "back" leads after the round: the subject list, or the mode cards.
    const goBack = () => navigate(backPath);

    // The page heading: the round's subject, or the fixed title of a mixed round.
    const pageTitle = mixedTexts ? t(mixedTexts.title) : (subjectName || t("practice.title"));

    const handleNext = async () => {

        if (currentQuestionIndex < questions.length - 1) {

            goToQuestion(currentQuestionIndex + 1);

        } else {

            await finishRound("finish");
        }
    };

    const handleQuitConfirmed = async () => {
        setIsQuitting(true);
        const totals = await finishRound("quit");
        setIsQuitting(false);
        setIsConfirmingQuit(false);
        // Nothing answered: no result to show, back to where the round started.
        if (totals && totals.answeredQuestions === 0) {
            goBack();
        }
    };

    // Confirmed in the box shown when leaving through the menu or back button:
    // finish the round, then go where the user was going. The answers are already
    // saved, so the user leaves even if finishing fails (the next start closes it).
    const handleLeaveConfirmed = async () => {
        setIsQuitting(true);
        await finishRound("quit");
        isRoundOpen.current = false;
        setIsQuitting(false);
        blocker.proceed?.();
    };

    const isLeaveBlocked = blocker.state === "blocked";

    const handlePrevious = () => {

        if (currentQuestionIndex > 0) {

            goToQuestion(currentQuestionIndex - 1);
        }
    };

    if (isLoading) {
        return (
            <div>
                <PageTitle
                    title={pageTitle}
                    subtitle={t("practice.loadingQuestions")}
                />
            </div>
        );
    }

    // No round to show (an error, or no questions): the message, and a way back.
    if (error || (!currentQuestion && !result)) {
        return (
            <div>
                <PageTitle
                    title={pageTitle}
                    subtitle={t(error || noQuestionsKey)}
                />
                <button className="btn btn-primary" onClick={goBack}>
                    {t(backLabelKey)}
                </button>
            </div>
        );
    }

    if (result) {
        return (
            <div className="practice-questions">
                <PageTitle title={pageTitle} subtitle={t("practice.subtitle")} />
                <PracticeRoundResult result={result} onBack={goBack} backLabelKey={backLabelKey} />
            </div>
        );
    }


    return (
        <div className="practice-questions practice-questions--with-bar">
            <PageTitle
                title={pageTitle}
                subtitle={t("practice.subtitle")}
            />

            <div className="practice-quit-row">
                <button className="btn btn-secondary" onClick={() => setIsConfirmingQuit(true)}
                        disabled={isConfirmingQuit}>
                    {t("practice.quitRound")}
                </button>
            </div>

            {/* One box for both ways out: the quit button and leaving through
                the menu or the back button. */}
            {(isConfirmingQuit || isLeaveBlocked) && (
                <QuitRoundDialog
                    onConfirm={isLeaveBlocked ? handleLeaveConfirmed : handleQuitConfirmed}
                    onCancel={() => {
                        setIsConfirmingQuit(false);
                        if (isLeaveBlocked) blocker.reset?.();
                    }}
                    isQuitting={isQuitting}
                />
            )}

            <div className="question-top" ref={questionTopRef}>
                <div className="practice-progress">
                    {t("practice.progress", { current: currentQuestionIndex + 1, total: questions.length })}
                </div>

                <PracticeQuestionCard
                    question={currentQuestion}
                    selectedAnswer={currentAnswer?.chosen ?? selectedAnswer}
                    feedback={currentAnswer?.check ?? null}
                    isChecking={isChecking}
                    onAnswerSelect={handleAnswerSelect}
                    answersRef={answersRef}
                    cardRef={cardRef}
                />
            </div>

            <div className="question-bottom-bar practice-bottom-bar" ref={bottomBarRef}>
                {actionError && (
                    <PracticeErrorMessage
                        message={t(errorMessageKey)}
                        // Trying again can't help once the round is closed.
                        onRetry={actionError.roundClosed ? undefined : retryFailedAction}
                        onBack={actionError.roundClosed ? goBack : undefined}
                        backLabelKey={backLabelKey}
                        isNotice={actionError.isNotice}
                    />
                )}

                <PracticeNavigation
                    onPrevious={handlePrevious}
                    onNext={handleNext}
                    isFirstQuestion={currentQuestionIndex === 0}
                    isLastQuestion={currentQuestionIndex === questions.length - 1}
                    canGoNext={currentAnswer !== undefined}
                />
            </div>
        </div>
    );
};

export default PracticeQuestions;
