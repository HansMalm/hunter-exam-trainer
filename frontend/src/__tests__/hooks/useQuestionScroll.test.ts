// @vitest-environment jsdom
// Tests for src/hooks/useQuestionScroll.ts

import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook } from "@testing-library/react";
import { useFeedbackScroll, useQuestionScroll } from "../../hooks/useQuestionScroll";

// An element whose top and bottom on the screen are given.
const elementAt = (top: number, bottom: number) => {
    const element = document.createElement("div");
    element.getBoundingClientRect = () => ({ top, bottom } as DOMRect);
    element.scrollIntoView = vi.fn();
    return element;
};

describe("useQuestionScroll", () => {
    beforeEach(() => {
        window.scrollBy = vi.fn() as typeof window.scrollBy;
    });

    it("scrolls a question's answers just above the bar", () => {
        // Answers end at 900, the bar starts at 780: 120 px hidden, plus the 16 px gap.
        const refs = [{ current: elementAt(400, 1000) }, { current: elementAt(500, 900) }, { current: elementAt(780, 840) }] as const;

        renderHook(() => useQuestionScroll(1, ...refs));

        expect(window.scrollBy).toHaveBeenCalledWith({ top: 136 });
    });

    it("scrolls a later question back into view when its start is above the screen", () => {
        const questionTop = elementAt(-200, 600);
        const refs = [{ current: questionTop }, { current: elementAt(0, 500) }, { current: elementAt(780, 840) }] as const;

        const { rerender } = renderHook(({ id }) => useQuestionScroll(id, ...refs), { initialProps: { id: 1 } });
        rerender({ id: 2 });

        expect(questionTop.scrollIntoView).toHaveBeenCalledWith({ block: "start" });
    });

    it("also scrolls a later question's answers just above the bar", () => {
        const answers = { current: elementAt(500, 900) };
        const refs = [{ current: elementAt(400, 1000) }, answers, { current: elementAt(780, 840) }] as const;

        const { rerender } = renderHook(({ id }) => useQuestionScroll(id, ...refs), { initialProps: { id: 1 } });
        vi.mocked(window.scrollBy).mockClear();
        rerender({ id: 2 });

        expect(window.scrollBy).toHaveBeenCalledWith({ top: 136 });
    });

    it("never scrolls past the question's top, so the image stays in view", () => {
        // A long question: answers end far below the bar, but the top is only 150 px down.
        const refs = [{ current: elementAt(150, 1600) }, { current: elementAt(500, 1500) }, { current: elementAt(780, 840) }] as const;

        renderHook(() => useQuestionScroll(1, ...refs));

        expect(window.scrollBy).toHaveBeenCalledWith({ top: 150 });
    });
});

describe("useFeedbackScroll", () => {
    beforeEach(() => {
        window.scrollBy = vi.fn() as typeof window.scrollBy;
    });

    // The question starts at 300, the bar at 780; the card ends at `cardBottom`.
    const renderChecked = (cardBottom: number) => {
        const refs = [{ current: elementAt(300, 1000) }, { current: elementAt(320, cardBottom) }, { current: elementAt(780, 840) }] as const;
        const { rerender } = renderHook(
            ({ checked }) => useFeedbackScroll(1, checked, ...refs),
            { initialProps: { checked: false } },
        );
        rerender({ checked: true });
    };

    it("scrolls the feedback above the bar when it would end under it", () => {
        // The card ends at 850: 70 px under the bar, plus the 16 px gap.
        renderChecked(850);

        expect(window.scrollBy).toHaveBeenCalledWith({ top: 86 });
    });

    it("doesn't scroll when the feedback already fits", () => {
        renderChecked(700);

        expect(window.scrollBy).not.toHaveBeenCalled();
    });

    it("scrolls past the question's top when the feedback needs it", () => {
        // The card ends at 1164: 384 px under the bar, plus the 16 px gap,
        // although the question starts only 300 px down.
        renderChecked(1164);

        expect(window.scrollBy).toHaveBeenCalledWith({ top: 400 });
    });
});
