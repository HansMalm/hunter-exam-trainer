import "../../styles/exam.css";
import ExamHeader from "../../components/exam/ExamHeader";
import QuestionPanel from "../../components/exam/QuestionPanel";
import ExamNavigation from "../../components/exam/ExamNavigation";
import ExamOverview from "../../components/exam/ExamOverview";
import LeaveExamDialog from "../../components/exam/LeaveExamDialog";
import ExamEnded, { type ExamEndReason } from "../../components/exam/ExamEnded";
import { useExamBookmarks } from "../../hooks/useExamBookmarks";
import { useQuestionScroll } from "../../hooks/useQuestionScroll";
import { useExamAnswerSync, type WaitForAllSavedResult } from "../../hooks/useExamAnswerSync";
import type { ExamQuestion } from "../../types/examQuestion.ts";
import type { ExamResult } from "../../types/examResult.ts";
import { useCallback, useEffect, useRef, useState } from "react";
import { useBlocker, useNavigate } from "react-router-dom";
import apiClient, { ApiError } from "../../api/apiClient.ts";
import { backendCode, errorStatus } from "../../services/apiErrors.ts";
import { useTranslation } from "react-i18next";

interface ExamStartResponse {
    attemptId: string;
    questions: ExamQuestion[];
    // The exam's time limit, from the server's exam rules.
    timeLimitMinutes: number;
}

// How long a hand-in waits for unsaved answers to be saved.
// Clicking Submit: a short wait, then the student is told and can try again.
const SUBMIT_WAIT_MS = 2_000;
// Time running out: the exam is handed in anyway after this wait, and any
// answer still unsaved counts as unanswered. Shorter than the server's
// 2-minute grace after the time limit, so the hand-in still arrives in time.
const AUTO_SUBMIT_WAIT_MS = 90_000;

// The server's codes for an exam that is over, so handing in again can't work.
const END_REASONS: Record<string, ExamEndReason> = {
    EXAM_TIME_EXPIRED: "late",
    EXAM_ALREADY_SUBMITTED: "submitted",
    EXAM_ALREADY_ENDED: "noResult",
};

const Exam = () => {

    const navigate = useNavigate();

    const [attemptId, setAttemptId] = useState<string | null>(null);
    const [questions, setQuestions] = useState<ExamQuestion[]>([]);
    const [isLoading, setIsLoading] = useState(true);
    const [error, setError] = useState("");
    const [currentQuestionIndex, setCurrentQuestionIndex] = useState(0);
    // Replaced by the server's time limit when the exam has started.
    const [timeLeft, setTimeLeft] = useState(60 * 60);
    const { t } = useTranslation();

    const [showConfirmModal, setShowConfirmModal] = useState(false);
    // Shown on the page when submitting fails, so the student can read it
    // and try again.
    const [submitError, setSubmitError] = useState<string | null>(null);
    // Set when the server says the exam is over: the page then shows why,
    // instead of the questions.
    const [endReason, setEndReason] = useState<ExamEndReason | null>(null);
    // Shown when a submit is blocked because answers could not be saved in time.
    const [answerSaveError, setAnswerSaveError] = useState<string | null>(null);

    // True while a hand-in is on its way: the Submit buttons say "Submitting…"
    // and are disabled, so a retry is visible and can't be sent twice.
    const [isSubmitting, setIsSubmitting] = useState(false);
    const submitRequest = useRef(false);
    const [overviewOpen, setOverviewOpen] = useState(false);
    const { bookmarks, toggleBookmark, isBookmarked } = useExamBookmarks(attemptId);

    // Saving answers to the server, including keeping them while it can't
    // be reached and retrying.
    const {
        answers,
        statuses,
        recordAnswer,
        waitForAllSaved,
        pendingCount,
        blockedCount,
    } = useExamAnswerSync(attemptId);

    // The start request, shared by every run of the load effect. React's
    // StrictMode (development only) runs effects twice; without this, the page
    // would start two exams, and since a student has one open exam at a time,
    // the second start would close the first while the page might still be
    // using it. A ref keeps its value between the runs and, unlike state,
    // changing it doesn't redraw the page.
    const startRequest = useRef<Promise<ExamStartResponse> | null>(null);

    // True while the exam runs: from a successful start until it is submitted
    // or abandoned. A ref, not state, so blockers below see a change in the
    // same tick — submitting navigates right away, before React re-renders
    // with new state.
    const examActiveRef = useRef(false);

    // Leaving the page while an exam runs (sidebar menu, browser Back, any
    // link) asks first, with "Stay" and "Leave exam".
    const blocker = useBlocker(({ currentLocation, nextLocation }) =>
        examActiveRef.current && currentLocation.pathname !== nextLocation.pathname
    );

    const [isLeaving, setIsLeaving] = useState(false);
    const [leaveError, setLeaveError] = useState<string | null>(null);
    // Set after ending the exam failed once: the dialog then offers "Leave
    // anyway", which leaves even if the server still can't end it.
    // The exam stays open on the server and is closed by the next start.
    const [leaveFailed, setLeaveFailed] = useState(false);
    // One abandon request at a time: a double click must not send two.
    const leaveRequest = useRef(false);

    // Ends the exam on the server without scoring it, then lets the blocked
    // navigation continue. If that fails, stay on the exam and say why.
    const handleLeaveConfirmed = async () => {
        if (leaveRequest.current || !attemptId) {
            return;
        }
        leaveRequest.current = true;
        setIsLeaving(true);
        setLeaveError(null);

        try {
            await apiClient(`/api/exam/${attemptId}/abandon`, { method: "POST" });
            examActiveRef.current = false;
            blocker.proceed?.();
        }
        catch (err) {
            console.error("Failed to abandon exam: ", err);
            const status = errorStatus(err);

            if (status === 409) {
                // Already ended elsewhere (e.g. submitted in another tab):
                // the exam is over, so the navigation is safe.
                examActiveRef.current = false;
                blocker.proceed?.();
                return;
            }

            if (status === 401) {
                // Session expired: apiClient is already redirecting to the
                // login page; no leave prompt during that redirect.
                examActiveRef.current = false;
                return;
            }

            if (leaveFailed) {
                // "Leave anyway": the student has seen the error and chose to go.
                examActiveRef.current = false;
                blocker.proceed?.();
                return;
            }

            setLeaveError(t("exam.leave.failed"));
            setLeaveFailed(true);
        }
        finally {
            leaveRequest.current = false;
            setIsLeaving(false);
        }
    };

    const handleLeaveCancelled = () => {
        setLeaveError(null);
        setLeaveFailed(false);
        blocker.reset?.();
    };

    const submitExam = useCallback(async (timeRanOut = false) => {
        if (submitRequest.current) {
            return;
        }
        submitRequest.current = true;
        setIsSubmitting(true);
        setSubmitError(null);
        setAnswerSaveError(null);

        // Read in catch too: the error text depends on whether answers are unsaved.
        let outcome: WaitForAllSavedResult = "saved";
        try {
            outcome = await waitForAllSaved(timeRanOut ? AUTO_SUBMIT_WAIT_MS : SUBMIT_WAIT_MS);
            if (outcome === "timeout" && !timeRanOut) {
                setAnswerSaveError(t("exam.unsavedSubmit"));
                return;
            }

            const result = await apiClient<ExamResult>("/api/exam/submit", {
                method: "POST",
                // Only which exam: the answers are already saved on the server.
                body: JSON.stringify({ attemptId })
            });

            console.log("Exam result: ", result);
            // The exam is over: no leave prompts for the navigation to the
            // result page (the ref is read before React re-renders).
            examActiveRef.current = false;
            navigate("/result", {
                state: {
                    ...result,
                    // The bookmarked questions, so the result page can list them.
                    bookmarkedQuestions: questions.filter(q => bookmarks.has(q.id))
                }
            });
        }
        catch (err) {
            console.error("Failed to submit exam: ", err);

            if (err instanceof ApiError && err.status === 401) {
                // Session expired: apiClient is already redirecting to login.
                // The exam stays open on the server and is closed by the next
                // start, so only suppress the leave prompt here.
                examActiveRef.current = false;
                return;
            }

            const reason = END_REASONS[backendCode(err) ?? ""];
            if (reason) {
                // Nothing left to lose: no leave prompts from here on.
                examActiveRef.current = false;
                setEndReason(reason);
                return;
            }

            setSubmitError(t(outcome === "timeout" ? "exam.submitFailedUnsaved" : "exam.submitFailed"));
        }
        finally {
            submitRequest.current = false;
            setIsSubmitting(false);
        }
    }, [attemptId, navigate, t, questions, bookmarks, waitForAllSaved]);


    //Load exam questions
    useEffect(() => {
        const fetchExamQuestions = async () => {
            try {
                setIsLoading(true);
                setError("");

                if (!startRequest.current) {
                    startRequest.current = apiClient("/api/exam/start", {
                        method: "POST"
                    });
                }
                const data = await startRequest.current;
                setAttemptId(data.attemptId);
                setQuestions(data.questions);
                setTimeLeft(data.timeLimitMinutes * 60);
                // The exam is running: leaving the page now asks first.
                examActiveRef.current = true;
            }
            catch (err: unknown) {
                console.error("Failed to load exam questions.", err);
                // The status decides the text, not the backend's (English) message.
                if (err instanceof ApiError && err.status === 409) {
                    setError(t("exam.startNotEnough"));
                } else {
                    setError(t("exam.startError"));
                }
            }
            finally {
                setIsLoading(false);
            }
        };

        void fetchExamQuestions();
    }, [t]);

    // The browser's own prompt (reload, tab close, address bar) while an exam
    // is running. The listener attaches with the page itself, and the
    // handler gates on examActiveRef: only a running exam prompts — not while
    // the exam is still starting, and never after submit or abandon. Attaching
    // here instead of in an effect keyed on attemptId matters: that effect
    // could run only after the exam is already visible, and the browser would
    // then close the tab without asking.
    useEffect(() => {
        const handleBeforeUnload = (event: BeforeUnloadEvent) => {
            if (!examActiveRef.current) {
                return; // No exam running: nothing to lose.
            }
            event.preventDefault();
            // Some browsers only show the prompt when returnValue is set.
            event.returnValue = "";
        };

        window.addEventListener("beforeunload", handleBeforeUnload);
        return () => window.removeEventListener("beforeunload", handleBeforeUnload);
    }, []);

    // Timer. Stops when the exam is over, so it can't reach 0 and hand in again.
    useEffect(() => {
        if (timeLeft <= 0 || endReason) {
            return;
        }

        const timer = setInterval(() => {
            setTimeLeft((previousTime) => Math.max(0, previousTime - 1));
        }, 1000);

        return () => clearInterval(timer);
    }, [timeLeft, endReason]);

    // Hand in once when time runs out. A ref, not the effect's own run, keeps
    // it to one hand-in: the effect runs again whenever submitExam changes.
    const autoSubmitStarted = useRef(false);
    useEffect(() => {
        if (timeLeft > 0 || questions.length === 0 || autoSubmitStarted.current) return;
        autoSubmitStarted.current = true;
        void submitExam(true);
    }, [timeLeft, questions.length, submitExam]);

    const handleSubmit = () => {
        setShowConfirmModal(true);
    }

    const handleConfirmSubmit = () => {
        setShowConfirmModal(false);
        void submitExam();
    };

    const handleCancelSubmit = () => {
        setShowConfirmModal(false);
    }

    // The "Submit Exam?" pop-up: move focus into it when it opens, so keyboard
    // and screen reader users land in it, and let Escape close it.
    const confirmDialogRef = useRef<HTMLDivElement>(null);
    useEffect(() => {
        if (!showConfirmModal) return;
        confirmDialogRef.current?.focus();
        const closeOnEscape = (e: KeyboardEvent) => {
            if (e.key === "Escape") setShowConfirmModal(false);
        };
        window.addEventListener("keydown", closeOnEscape);
        return () => window.removeEventListener("keydown", closeOnEscape);
    }, [showConfirmModal]);

    const currentQuestion = questions[currentQuestionIndex];

    // Keeps the question in view above the bottom bar on a phone.
    const questionTopRef = useRef<HTMLDivElement>(null);
    const answersRef = useRef<HTMLDivElement>(null);
    const bottomBarRef = useRef<HTMLDivElement>(null);
    useQuestionScroll(currentQuestion?.id, questionTopRef, answersRef, bottomBarRef);

    const handleAnswerChange = (answerId: string) => {
        // Skip if the student re-clicked the same option.
        if (answers[String(currentQuestion.id)] === answerId) return;
        recordAnswer(currentQuestion.id, answerId);
        setAnswerSaveError(null);
    };

    const handleJumpToQuestion = (index: number) => {
        setCurrentQuestionIndex(index);
        setOverviewOpen(false);
    };

    const handleToggleBookmark = () => {
        if (!currentQuestion) return;
        toggleBookmark(currentQuestion.id);
    };

    const handleNext = () => {
        if (currentQuestionIndex < questions.length - 1) {
            setCurrentQuestionIndex(currentQuestionIndex + 1);
        }
    };

    const handlePrevious = () => {
        if (currentQuestionIndex > 0) {
            setCurrentQuestionIndex(currentQuestionIndex - 1);
        }
    };

    if (isLoading) {
        return (
            <div className="exam">
                <p>{t("exam.loading")}</p>
            </div>
        );
    }

    if (error) {
        return (
            <div className="exam">
                <p role="alert">{error}</p>
            </div>
        );
    }

    if (endReason) {
        return <ExamEnded reason={endReason} />;
    }

    if (questions.length === 0) {
        return (
            <div className="exam">
                <p>{t("exam.noQuestionsAvailable")}</p>
            </div>
        );
    }

    const answeredCount = Object.keys(answers).length;
    const totalQuestions = questions.length;
    const unansweredCount = totalQuestions - answeredCount;

    return (
        <div className="exam exam-running">
            <ExamHeader
                currentQuestion={currentQuestionIndex + 1}
                totalQuestions={questions.length}
                answeredCount={answeredCount}
                timeLeft={timeLeft}
                isBookmarked={isBookmarked(currentQuestion.id)}
                onToggleBookmark={handleToggleBookmark}
            />

            <div className="exam-with-overview">
                <div className="exam-main question-top" ref={questionTopRef}>
                    <QuestionPanel
                        question={currentQuestion}
                        selectedAnswer={answers[currentQuestion.id]}
                        onAnswerChange={handleAnswerChange}
                        disabled={isSubmitting}
                        answerStatus={statuses[String(currentQuestion.id)]}
                        answersRef={answersRef}
                    />

                    {/* Handing in early: below the answers. The last question has Submit in the bottom bar instead. */}
                    {currentQuestionIndex < questions.length - 1 && (
                        <div className="exam-submit-early">
                            <button type="button" className="btn btn-secondary submit-exam-button"
                                    onClick={handleSubmit} disabled={isSubmitting}>
                                {isSubmitting ? t("exam.navigation.submitting") : t("exam.navigation.submit")}
                            </button>
                        </div>
                    )}

                    {/* Pinned to the bottom of the screen. */}
                    <div className="question-bottom-bar" ref={bottomBarRef}>
                        {timeLeft === 0 && isSubmitting && pendingCount > 0 && (
                            <p role="status" className="exam-unsaved-status">{t("exam.timeUpSaving")}</p>
                        )}
                        {answerSaveError && (
                            <p role="alert" className="exam-submit-error">{answerSaveError}</p>
                        )}
                        {blockedCount > 0 && (
                            <p role="alert" className="exam-submit-error">
                                {t("exam.blockedSummary", { count: blockedCount })}
                            </p>
                        )}
                        {submitError && (
                            <p role="alert" className="exam-submit-error">{submitError}</p>
                        )}
                        <ExamNavigation
                            onPrevious={handlePrevious}
                            onNext={handleNext}
                            onSubmit={handleSubmit}
                            isFirstQuestion={currentQuestionIndex === 0}
                            isLastQuestion={currentQuestionIndex === questions.length - 1}
                            isSubmitting={isSubmitting}
                            onToggleOverview={() => setOverviewOpen((open) => !open)}
                            overviewOpen={overviewOpen}
                        />
                    </div>
                </div>

                <aside className={`exam-overview-sidebar ${overviewOpen ? "is-open" : ""}`}>
                    <ExamOverview
                        questions={questions}
                        answers={answers}
                        answerStatusByQuestion={statuses}
                        bookmarks={bookmarks}
                        currentIndex={currentQuestionIndex}
                        onJumpToQuestion={handleJumpToQuestion}
                        onClose={() => setOverviewOpen(false)}
                    />
                </aside>
            </div>

            {overviewOpen && (
                <div
                    className="exam-overview-backdrop"
                    onClick={() => setOverviewOpen(false)}
                    aria-hidden="true"
                />
            )}

            {showConfirmModal && (
                <div className="confirm-backdrop">
                    <div
                        ref={confirmDialogRef}
                        className="confirm-dialog"
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="submit-exam-title"
                        tabIndex={-1}
                    >
                        <h2 id="submit-exam-title">{t("exam.confirm.title")}</h2>
                        <p>
                            {unansweredCount > 0
                                ? t("exam.confirm.unanswered", { count: unansweredCount })
                                : t("exam.confirm.allAnswered")}
                        </p>
                        <div className="confirm-actions">
                            <button type="button" className="btn btn-secondary" onClick={handleCancelSubmit}>
                                {t("exam.confirm.goBack")}
                            </button>
                            <button type="button" className="btn btn-primary" onClick={handleConfirmSubmit}>
                                {unansweredCount > 0
                                    ? t("exam.confirm.submitAnyway")
                                    : t("exam.navigation.submit")}
                            </button>
                        </div>
                    </div>
                </div>
            )}

            {blocker.state === "blocked" && (
                <LeaveExamDialog
                    onConfirm={handleLeaveConfirmed}
                    onCancel={handleLeaveCancelled}
                    isLeaving={isLeaving}
                    error={leaveError}
                    leaveAnyway={leaveFailed}
                    hasUnsaved={pendingCount > 0}
                />
            )}
        </div>
    );
};

export default Exam;
