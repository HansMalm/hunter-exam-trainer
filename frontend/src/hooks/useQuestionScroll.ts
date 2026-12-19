import { type RefObject, useEffect, useRef } from "react";

// Space left between the last answer option and the bottom bar.
const GAP_ABOVE_BAR = 16;

// The pinned header's height on a phone (the question's scroll-margin-top, see
// .question-top in global.css): the question must start below it.
const coveredAbove = (questionTop: HTMLElement): number =>
    parseFloat(getComputedStyle(questionTop).scrollMarginTop) || 0;

// Scrolls down just far enough for `content` to end GAP_ABOVE_BAR above the
// bottom bar; not at all if it already does. With `questionTop`, never past
// the question's own top: a question taller than the screen starts at its
// beginning, just below the header.
function scrollAboveBar(content: HTMLElement, questionTop: HTMLElement | null, bottomBar: HTMLElement) {
    const hidden = content.getBoundingClientRect().bottom
        - bottomBar.getBoundingClientRect().top + GAP_ABOVE_BAR;
    const distance = questionTop
        ? Math.min(hidden, questionTop.getBoundingClientRect().top - coveredAbove(questionTop))
        : hidden;
    if (distance > 0) {
        window.scrollBy({ top: distance });
    }
}

// Keeps the current question in view on a phone, shared by Quiz and Övningsprov.
//
// questionId: the shown question's id, undefined while the questions are loading.
// questionTopRef: the question's top edge (what the page scrolls back to).
// answersRef: the answer options; their bottom edge should end above the bar.
// bottomBarRef: the bar pinned to the bottom of the screen ("Föregående / Nästa").
//
// On every question shown: if the student had scrolled past its start, scroll
// back up to it; otherwise scroll down just far enough for its last answer
// option to end above the bottom bar. Never past the question's top, so the
// question image (at the top of the question) is always fully visible; on a
// long question the last options are reached by scrolling.
export function useQuestionScroll(
    questionId: string | number | undefined,
    questionTopRef: RefObject<HTMLElement | null>,
    answersRef: RefObject<HTMLElement | null>,
    bottomBarRef: RefObject<HTMLElement | null>,
) {
    useEffect(() => {
        const questionTop = questionTopRef.current;
        if (questionId === undefined || !questionTop) return;

        if (questionTop.getBoundingClientRect().top < coveredAbove(questionTop)) {
            questionTop.scrollIntoView({ block: "start" });
            return;
        }
        const answers = answersRef.current;
        const bottomBar = bottomBarRef.current;
        if (answers && bottomBar) {
            scrollAboveBar(answers, questionTop, bottomBar);
        }
    }, [questionId, questionTopRef, answersRef, bottomBarRef]);
}

// Quiz: when the shown question's answer has just been checked, scrolls just
// far enough for what appears under the options (the feedback line, "Rapportera
// fel i frågan") to end above the bottom bar. Unlike a new question, this may
// scroll the question's top (and its image) out of view: once answered, the
// feedback matters more than the image the student has already seen.
//
// checked: whether the shown question's answer is checked. Only the change from
// unchecked to checked on the same question scrolls, not moving to a question
// that was answered earlier.
// cardRef: the question card; its bottom edge should end above the bar.
export function useFeedbackScroll(
    questionId: string | number | undefined,
    checked: boolean,
    questionTopRef: RefObject<HTMLElement | null>,
    cardRef: RefObject<HTMLElement | null>,
    bottomBarRef: RefObject<HTMLElement | null>,
) {
    const previous = useRef({ questionId, checked });

    useEffect(() => {
        const was = previous.current;
        previous.current = { questionId, checked };
        if (!checked || was.checked || was.questionId !== questionId) return;

        const card = cardRef.current;
        const bottomBar = bottomBarRef.current;
        if (card && bottomBar) {
            scrollAboveBar(card, null, bottomBar);
        }
    }, [questionId, checked, questionTopRef, cardRef, bottomBarRef]);
}
