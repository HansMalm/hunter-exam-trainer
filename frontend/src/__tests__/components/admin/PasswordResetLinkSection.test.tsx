// @vitest-environment jsdom
// Tests for src/components/admin/PasswordResetLinkSection.tsx.
// The texts are the real Swedish ones (setupTests.ts loads the translations).

import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, fireEvent, cleanup } from "@testing-library/react";
import PasswordResetLinkSection from "../../../components/admin/PasswordResetLinkSection";
import { createPasswordResetLink } from "../../../services/adminLearnerService";

vi.mock("../../../services/adminLearnerService", () => ({
    createPasswordResetLink: vi.fn(),
}));
const createLinkMock = vi.mocked(createPasswordResetLink);

const LINK = "http://localhost:5173/reset-password#token=abc";

beforeEach(() => {
    vi.resetAllMocks();
    createLinkMock.mockResolvedValue({ link: LINK, expiresAt: "2026-12-08T13:00:00Z" });
});
afterEach(cleanup);

const renderSection = () =>
    render(<PasswordResetLinkSection userId={7} userName="Anna" email="anna@example.test" />);

describe("PasswordResetLinkSection", () => {
    it("asks for confirmation before creating a link", () => {
        renderSection();
        fireEvent.click(screen.getByRole("button", { name: "Skapa återställningslänk" }));

        expect(screen.getByRole("dialog")).toBeTruthy();
        expect(createLinkMock).not.toHaveBeenCalled();

        fireEvent.click(screen.getByRole("button", { name: "Avbryt" }));
        expect(screen.queryByRole("dialog")).toBeNull();
        expect(createLinkMock).not.toHaveBeenCalled();
    });

    it("shows the link and a mailto: to the user after confirming", async () => {
        renderSection();
        fireEvent.click(screen.getByRole("button", { name: "Skapa återställningslänk" }));
        fireEvent.click(screen.getByRole("button", { name: "Skapa länk" }));

        const field = await screen.findByDisplayValue(LINK);
        expect(field).toBeTruthy();
        expect(createLinkMock).toHaveBeenCalledWith(7);

        const mail = screen.getByRole("link", { name: "Skicka via e-post" }).getAttribute("href")!;
        expect(mail.startsWith("mailto:anna@example.test?")).toBe(true);
        expect(mail).toContain(encodeURIComponent(LINK));
    });

    it("shows a Swedish message when the account no longer exists (404)", async () => {
        createLinkMock.mockRejectedValue(Object.assign(new Error("User not found"), { status: 404 }));
        renderSection();
        fireEvent.click(screen.getByRole("button", { name: "Skapa återställningslänk" }));
        fireEvent.click(screen.getByRole("button", { name: "Skapa länk" }));

        expect((await screen.findByRole("alert")).textContent)
            .toBe("Kontot finns inte längre. Ladda om listan med deltagare.");
    });
});
