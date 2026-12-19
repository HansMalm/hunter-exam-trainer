// Tests for src/pages/Practice/WeakPractice.tsx (practising weak questions)
//
// The round itself is the same page component as random practice (tested in
// RandomPractice.test.tsx), so these tests cover only what differs: the
// endpoint, the title, and the message when there are no weak questions.

import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { createMemoryRouter, RouterProvider } from "react-router-dom";
import WeakPractice from "../../../pages/Practice/WeakPractice";
import apiClient from "../../../api/apiClient";

vi.mock("../../../api/apiClient", () => ({ default: vi.fn() }));
const apiClientMock = vi.mocked(apiClient);

// One made-up weak question, as POST /api/practice/attempts/weak returns it.
const round = {
    attemptId: 12,
    subjectName: null,
    questions: [
        { id: 3, questionText: "Weak question?", optionA: "A1", optionB: "B1", optionC: "C1", optionD: "D1", imageUrl: null },
    ],
};

// A memory "data router" (the page's useBlocker needs one) at /practice/weak.
function renderPage() {
    const router = createMemoryRouter([
        { path: "/practice/weak", element: <WeakPractice /> },
        { path: "/practice", element: <p>Practice modes</p> },
    ], { initialEntries: ["/practice/weak"] });
    render(<RouterProvider router={router} />);
}

beforeEach(() => {
    apiClientMock.mockReset();
});

describe("WeakPractice", () => {

    it("starts a weak-questions round and shows its title and first question", async () => {
        apiClientMock.mockResolvedValue(round);
        renderPage();

        expect(await screen.findByText("Weak question?")).toBeInTheDocument();
        expect(screen.getByRole("heading", { level: 1, name: "Öva på svaga frågor" })).toBeInTheDocument();
        expect(apiClientMock).toHaveBeenCalledWith("/api/practice/attempts/weak", { method: "POST" });
    });

    it("shows a message when the student has no weak questions", async () => {
        apiClientMock.mockRejectedValue(Object.assign(new Error("No weak questions"), { status: 409 }));
        renderPage();

        expect(await screen.findByText(/Du har inga svaga frågor just nu/)).toBeInTheDocument();

        // The way back leads to the practice mode cards.
        await userEvent.click(screen.getByRole("button", { name: "Tillbaka till Quiz" }));
        expect(await screen.findByText("Practice modes")).toBeInTheDocument();
    });
});
