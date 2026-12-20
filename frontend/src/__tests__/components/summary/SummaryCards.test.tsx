import {afterEach, describe, expect, it, vi} from "vitest";
import {render, screen, within} from "@testing-library/react";
import SummaryCards from "../../../components/summary/SummaryCards";
import type {SubjectPerformance} from "../../../types/subjectPerformance";
import "../../../i18n/config";

afterEach(() => {
    vi.unstubAllGlobals();
});

const stubDashboard = (mockExams: number) => {
    const body = {mockExams, bestCorrectAnswers: mockExams ? 63 : 0, bestTotalQuestions: mockExams ? 70 : 0, bestPassed: mockExams > 0};
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(
        new Response(JSON.stringify(body), {
            status: 200,
            headers: {"Content-Type": "application/json"},
        }),
    ));
};

// 2 of 9 questions mastered in the whole bank: 22%
const subjects: SubjectPerformance[] = [
    {subjectId: 1, subjectName: "Vapen", mastered: 2, total: 4, answered: 3, percentage: 50},
    {subjectId: 2, subjectName: "Viltvård", mastered: 0, total: 5, answered: 1, percentage: 0},
];

// A card by its title; the heading also holds the card's key number.
const cardOf = async (title: string) =>
    (await screen.findByRole("heading", {name: new RegExp(`^${title}`)})).closest(".card") as HTMLElement;

describe("SummaryCards (Statistik)", () => {
    it("shows the share of the whole bank mastered and the strongest and weakest subject", async () => {
        stubDashboard(3);
        render(<SummaryCards subjects={subjects} latestExam={null} />);

        const card = await cardOf("Behärskad kunskap");

        expect(within(card).getByRole("heading")).toHaveTextContent(/Behärskad kunskap\s*22%/);
        expect(within(card).getByText("Vapen")).toBeInTheDocument();
        const weakest = within(card).getByText("Svagaste ämne").closest(".card-row") as HTMLElement;
        expect(within(weakest).getByText("Viltvård")).toBeInTheDocument();
    });

    it("groups the mock exam numbers in the Övningsprov card", async () => {
        stubDashboard(3);
        render(<SummaryCards subjects={subjects} latestExam={null} />);

        const card = await cardOf("Övningsprov");

        expect(within(card).getByRole("heading")).toHaveTextContent("Antal: 3");
        expect(within(card).getByText("63 av 70 rätt")).toBeInTheDocument();
        expect(within(card).queryByText("Snitt")).not.toBeInTheDocument();
    });

    it("shows no 0% when the learner has no mock exam", async () => {
        stubDashboard(0);
        render(<SummaryCards subjects={subjects} latestExam={null} />);

        const card = await cardOf("Övningsprov");

        expect(within(card).getByText("Inga övningsprov ännu.")).toBeInTheDocument();
        expect(within(card).queryByText("0%")).not.toBeInTheDocument();
    });

    it("shows the latest mock exam's result, without its date, in the Övningsprov card", async () => {
        stubDashboard(3);
        const latestExam = {id: 7, correctAnswers: 7, totalQuestions: 25, score: 28, passed: false, completedAt: "2026-12-03T10:00:00"};
        render(<SummaryCards subjects={subjects} latestExam={latestExam} />);

        const card = await cardOf("Övningsprov");
        expect(within(card).getByText("Senaste resultat")).toBeInTheDocument();
        const detail = within(card).getByText("Senaste resultat").closest(".card-row") as HTMLElement;
        expect(detail).toHaveTextContent("7 av 25 rätt");
        expect(within(card).queryByText("3 dec 2026")).not.toBeInTheDocument();
        expect(within(detail).getByRole("img", {name: "Ej godkänt"})).toBeInTheDocument();
    });

    it("shows pass/fail for the best and the latest mock exam", async () => {
        stubDashboard(3);
        const latestExam = {id: 7, correctAnswers: 59, totalQuestions: 70, score: 84, passed: false, completedAt: "2026-12-03T10:00:00"};
        render(<SummaryCards subjects={subjects} latestExam={latestExam} />);

        const card = await cardOf("Övningsprov");
        // The best exam (63 of 70) passed; the latest one did not.
        const best = within(card).getByText("Bäst resultat").closest(".card-row") as HTMLElement;
        const latest = within(card).getByText("Senaste resultat").closest(".card-row") as HTMLElement;

        expect(within(best).getByRole("img", {name: "Godkänt"})).toBeInTheDocument();
        expect(within(latest).getByRole("img", {name: "Ej godkänt"})).toBeInTheDocument();
        expect(within(latest).queryByRole("img", {name: "Godkänt"})).not.toBeInTheDocument();
    });
});
