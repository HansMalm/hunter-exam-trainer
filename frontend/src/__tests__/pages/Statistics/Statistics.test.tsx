// @vitest-environment jsdom
// Tests for src/pages/Statistics/Statistics.tsx (the summary and the order of the sections)

import { describe, expect, it, vi } from "vitest";
import { render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import Statistics from "../../../pages/Statistics/Statistics";
import apiClient from "../../../api/apiClient.ts";

vi.mock("../../../api/apiClient.ts", () => ({
    default: vi.fn(),
}));

/** Answers each endpoint the page calls; the subjects are the test's input. */
function mockApi(subjects: unknown[]) {
    vi.mocked(apiClient).mockImplementation(async (url: string) => {
        if (url === "/api/statistics/subjects") return subjects;
        if (url === "/api/dashboard") {
            return { mockExams: 0, bestCorrectAnswers: 0, bestTotalQuestions: 0 };
        }
        return [];   // recent results, progress over time
    });
}

describe("Statistics summary", () => {
    it("says 'no results yet' when no subject is started", async () => {
        // Two subjects in the bank, neither started
        mockApi([
            { subjectId: 1, subjectName: "Vapen", mastered: 0, total: 4, answered: 0, percentage: 0 },
            { subjectId: 2, subjectName: "Viltvård", mastered: 0, total: 5, answered: 0, percentage: 0 },
        ]);

        render(<MemoryRouter><Statistics /></MemoryRouter>);

        // The progress chart shows the same text when it is empty, so look inside the Kunskap card.
        const knowledgeCard = (await screen.findByRole("heading", { name: /^Behärskad kunskap/ })).closest(".card") as HTMLElement;
        expect(within(knowledgeCard).getByText("Inga svar ännu.")).toBeInTheDocument();
        // The exact name: no "0%" in the title before the first answer.
        expect(screen.getByRole("heading", { name: "Behärskad kunskap" })).toBeInTheDocument();
        expect(screen.queryByText("Starkaste ämne")).not.toBeInTheDocument();
    });

    it("names only a strongest subject when one subject is started", async () => {
        mockApi([
            { subjectId: 1, subjectName: "Vapen", mastered: 2, total: 4, answered: 3, percentage: 50 },
            { subjectId: 2, subjectName: "Viltvård", mastered: 0, total: 5, answered: 0, percentage: 0 },
        ]);

        render(<MemoryRouter><Statistics /></MemoryRouter>);

        expect(await screen.findByText("Starkaste ämne")).toBeInTheDocument();
        expect(screen.queryByText("Svagaste ämne")).not.toBeInTheDocument();
    });

    it("shows the Kunskap card before the development chart", async () => {
        mockApi([
            { subjectId: 1, subjectName: "Vapen", mastered: 2, total: 4, answered: 3, percentage: 50 },
        ]);

        render(<MemoryRouter><Statistics /></MemoryRouter>);

        const summary = await screen.findByRole("heading", { name: /^Behärskad kunskap/ });
        const chart = screen.getByRole("heading", { name: "Din utveckling" });
        // DOCUMENT_POSITION_FOLLOWING: the chart heading comes after the Kunskap heading
        expect(summary.compareDocumentPosition(chart) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    });
});
