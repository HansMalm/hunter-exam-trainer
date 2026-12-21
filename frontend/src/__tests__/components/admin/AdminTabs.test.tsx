// @vitest-environment jsdom
// Tests for src/components/admin/AdminTabs.tsx

import { describe, it, expect, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import AdminTabs from "../../../components/admin/AdminTabs";
import { AdminFeedbackCountProvider } from "../../../components/admin/AdminFeedbackCount";
import { getAdminStats } from "../../../services/adminStatsService";

vi.mock("../../../services/adminStatsService", () => ({ getAdminStats: vi.fn() }));

const stats = (unhandledFeedbackCount: number) =>
    ({ questionCount: 1, subjectCount: 1, studentCount: 1, unhandledFeedbackCount });

const renderTabs = (path: string) => render(
    <MemoryRouter initialEntries={[path]}>
        <AdminFeedbackCountProvider><AdminTabs /></AdminFeedbackCountProvider>
    </MemoryRouter>,
);

describe("AdminTabs", () => {
    beforeEach(() => vi.clearAllMocks());

    it("links to the four admin pages in order and marks the current one", async () => {
        vi.mocked(getAdminStats).mockResolvedValue(stats(0));
        renderTabs("/admin/learners/5");

        const links = within(screen.getByRole("navigation")).getAllByRole("link");
        expect(links.map(link => link.getAttribute("href")))
            .toEqual(["/admin/learners", "/admin/feedback", "/admin/questions", "/admin/subjects"]);
        // A participant's page belongs to Deltagare.
        expect(links[0]).toHaveAttribute("aria-current", "page");
        expect(links[1]).not.toHaveAttribute("aria-current");
    });

    it("shows the number of unhandled feedback messages on the Feedback tab", async () => {
        vi.mocked(getAdminStats).mockResolvedValue(stats(3));
        renderTabs("/admin/learners");

        expect(await screen.findByText("3")).toBeInTheDocument();
    });

    it("shows an arrow only on the sides that have more tabs to scroll to", () => {
        vi.mocked(getAdminStats).mockResolvedValue(stats(0));
        const { container } = renderTabs("/admin/learners");
        const strip = container.querySelector(".admin-tabs-strip")!;
        const arrows = () => [
            container.querySelector(".admin-tabs-more--before") !== null,
            container.querySelector(".admin-tabs-more--after") !== null,
        ];
        expect(arrows()).toEqual([false, false]);

        // The test environment has no layout, so the sizes are set by hand:
        // 400px of tabs in a strip that shows 300px.
        Object.defineProperty(strip, "clientWidth", { value: 300 });
        Object.defineProperty(strip, "scrollWidth", { value: 400 });
        const scrollTo = (left: number) => {
            strip.scrollLeft = left;
            fireEvent.scroll(strip);
        };

        scrollTo(0);
        expect(arrows()).toEqual([false, true]);
        scrollTo(50);
        expect(arrows()).toEqual([true, true]);
        scrollTo(100);
        expect(arrows()).toEqual([true, false]);
    });
});
