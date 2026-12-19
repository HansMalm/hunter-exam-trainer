// Tests for src/pages/Profile/Profile.tsx

import { describe, it, expect, vi } from "vitest";
import { render, screen } from "@testing-library/react";
import { MemoryRouter, Outlet, Route, Routes } from "react-router-dom";
import Profile from "../../../pages/Profile/Profile";
import type { CurrentUserContext, User } from "../../../types/user";

// The sections load data of their own; only which sections show matters here.
vi.mock("../../../components/profile/UserInformation", () => ({ default: () => null }));
vi.mock("../../../components/profile/AccountSettings", () => ({ default: () => null }));
vi.mock("../../../components/profile/DangerZone", () => ({ default: () => null }));
vi.mock("../../../components/legal/LegalLinks", () => ({ default: () => null }));
vi.mock("../../../components/profile/ResultSharingSettings", () => ({
    default: () => <p>Result sharing section</p>,
}));

function renderProfile(role: User["role"]) {
    const user: User = {
        id: 1, fullName: "Test", email: "test@example.com", role, createdAt: "2026-01-01T00:00:00",
    };
    const context: CurrentUserContext = { user, isLoading: false, error: "", setUser: vi.fn() };
    render(
        <MemoryRouter initialEntries={["/profile"]}>
            <Routes>
                <Route element={<Outlet context={context} />}>
                    <Route path="/profile" element={<Profile />} />
                </Route>
            </Routes>
        </MemoryRouter>
    );
}

describe("Profile", () => {
    it("shows the result sharing section to a student", () => {
        renderProfile("STUDENT");
        expect(screen.getByText("Result sharing section")).toBeInTheDocument();
    });

    it("hides the result sharing section from an admin", () => {
        renderProfile("ADMIN");
        expect(screen.queryByText("Result sharing section")).not.toBeInTheDocument();
    });
});
