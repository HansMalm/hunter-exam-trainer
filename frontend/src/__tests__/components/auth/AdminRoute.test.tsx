// Tests for src/components/auth/AdminRoute.tsx

import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import type { ReactNode } from "react";
import { MemoryRouter, Outlet, Route, Routes, useOutletContext } from "react-router-dom";
import AdminRoute from "../../../components/auth/AdminRoute";
import type { CurrentUserContext, User } from "../../../types/user";

// The tabs and the feedback count load data of their own; not needed here.
vi.mock("../../../components/admin/AdminTabs", () => ({ default: () => null }));
vi.mock("../../../components/admin/AdminFeedbackCount", () => ({
    AdminFeedbackCountProvider: ({ children }: { children: ReactNode }) => <>{children}</>,
}));

const admin: User = {
    id: 1, fullName: "Admin", email: "admin@test.com", role: "ADMIN", createdAt: "2026-01-01T00:00:00",
};

// Stands in for an admin page: shows what it got from AdminRoute.
function AdminPage() {
    const context = useOutletContext<CurrentUserContext>();
    return <p>{typeof context.setUser === "function" ? "has setUser" : "no setUser"}</p>;
}

describe("AdminRoute", () => {
    it("passes Layout's whole context, including setUser, on to admin pages", () => {
        const context: CurrentUserContext = { user: admin, isLoading: false, error: "", setUser: vi.fn() };
        render(
            <MemoryRouter initialEntries={["/admin"]}>
                <Routes>
                    <Route element={<Outlet context={context} />}>
                        <Route element={<AdminRoute />}>
                            <Route path="/admin" element={<AdminPage />} />
                        </Route>
                    </Route>
                </Routes>
            </MemoryRouter>
        );

        expect(screen.getByText("has setUser")).toBeInTheDocument();
    });
});
