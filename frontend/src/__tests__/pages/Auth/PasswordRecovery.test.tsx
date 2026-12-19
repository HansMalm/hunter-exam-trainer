// Tests for ForgotPassword and ResetPassword pages

import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import ForgotPassword from "../../../pages/ForgotPassword/ForgotPassword";
import ResetPassword from "../../../pages/ResetPassword/ResetPassword";
import { checkResetToken, forgotPassword, resetPassword } from "../../../services/authService";
import { ServerUnreachableError } from "../../../api/apiClient";
import { setServerStatus } from "../../../api/serverStatus";

vi.mock("../../../services/authService", () => ({
    forgotPassword: vi.fn(),
    resetPassword: vi.fn(),
    checkResetToken: vi.fn(),
}));

// What apiClient throws for a refused reset link.
const invalidLinkError = () => Object.assign(
    new Error(JSON.stringify({code: "INVALID_RESET_TOKEN", message: "Reset link is invalid"})), {status: 400});

const VALID_TOKEN = "1234567890123456789012345678901234567890123";

function renderForgotPassword() {
    render(
        <MemoryRouter initialEntries={["/forgot-password"]}>
            <Routes>
                <Route path="/forgot-password" element={<ForgotPassword />} />
                <Route path="/login" element={<p>Login page</p>} />
            </Routes>
        </MemoryRouter>
    );
}

function renderResetPassword(hashToken = `#token=${VALID_TOKEN}`) {
    Object.defineProperty(window, "location", {
        writable: true,
        configurable: true,
        value: new URL(`http://localhost/reset-password${hashToken}`),
    });

    render (
        <MemoryRouter initialEntries={["/reset-password"]}>
            <Routes>
                <Route path="/reset-password" element={<ResetPassword />} />
                <Route path="/login" element={<p>Login page</p>} />
            </Routes>
        </MemoryRouter>
    );
}

describe("Password Recovery Pages", () => {
    beforeEach(() => {
        vi.clearAllMocks();
        setServerStatus("ok"); // the server status is shared by the whole app
        vi.mocked(checkResetToken).mockResolvedValue(undefined);
        Object.defineProperty(window, "location", {
            writable: true,
            configurable: true,
            value: new URL("http://localhost/"),
        });
        vi.spyOn(console, "error").mockImplementation(() => {});
    });

    afterEach(() => {
        vi.restoreAllMocks();
    });

    describe("ForgotPassword Page", () => {
        it("shows no error message on initial load", () => {
            renderForgotPassword();
            expect(screen.queryByRole("alert")).not.toBeInTheDocument();
        });

        it("asks to wait, not an error, when the server can't be reached while it may still be starting", async () => {
            vi.mocked(forgotPassword).mockRejectedValue(new ServerUnreachableError());
            setServerStatus("starting");
            renderForgotPassword();

            await userEvent.type(screen.getByLabelText(/e-post/i), "test@example.com");
            await userEvent.click(screen.getByRole("button", {name: /skicka/i}));

            expect(await screen.findByRole("status")).toHaveTextContent("Servern startar fortfarande.");
            expect(screen.queryByRole("alert")).not.toBeInTheDocument();
        });

        it("sends request link on valid email submission", async () => {
            vi.mocked(forgotPassword).mockResolvedValueOnce({message: "Återställningslänk skickad"});
            renderForgotPassword();

            const emailInput = screen.getByLabelText(/e-post/i);
            const submitButton = screen.getByRole("button", {name: /skicka/i});

            await userEvent.type(emailInput, "test@example.com");
            await userEvent.click(submitButton);

            expect(forgotPassword).toHaveBeenCalledWith("test@example.com");
            expect(await screen.findByText(/har vi skickat en länk för att återställa lösenordet/i)).toBeInTheDocument();
        });

        it("displays error message when backend request fails", async () => {
            vi.mocked(forgotPassword).mockRejectedValueOnce(
                Object.assign(new Error(JSON.stringify({message: "Internal server error"})), {status: 500}));
            renderForgotPassword();

            const emailInput = screen.getByLabelText(/e-post/i);
            const submitButton = screen.getByRole("button", {name: /skicka/i});

            await userEvent.type(emailInput, "unknown@example.com");
            await userEvent.click(submitButton);

            expect(await screen.findByRole("alert")).toHaveTextContent("Något gick fel. Försök igen.");
            expect(screen.queryByText(/Internal server error/)).not.toBeInTheDocument();
        });
    });

    describe("ResetPassword Page", () => {
        it("shows error when reset token is missing from URL hash", async () => {
            renderResetPassword("");

            expect(await screen.findByText(/Återställningslänken är ogiltig/i)).toBeInTheDocument();
            expect(screen.queryByLabelText(/bekräfta nytt lösenord/i)).not.toBeInTheDocument();
        });

        it("resets password successfully with valid input and token", async () => {
            vi.mocked(resetPassword).mockResolvedValueOnce({message: "Lösenordet har återställts"});
            renderResetPassword(`#token=${VALID_TOKEN}`);

            const passwordInput = await screen.findByLabelText(/^nytt lösenord/i);
            const confirmInput = screen.getByLabelText(/bekräfta nytt lösenord/i);
            const submitButton = screen.getByRole("button", {name: /återställ lösenord/i});

            await userEvent.type(passwordInput, "ValidPassword123");
            await userEvent.type(confirmInput, "ValidPassword123");
            await userEvent.click(submitButton);

            expect(resetPassword).toHaveBeenCalledWith(VALID_TOKEN, "ValidPassword123");
            expect(await screen.findByText(/Lösenordet är ändrat/i)).toBeInTheDocument();
        });

        it("asks to wait, not an error, when the server can't be reached while it may still be starting", async () => {
            vi.mocked(resetPassword).mockRejectedValue(new ServerUnreachableError());
            setServerStatus("starting");
            renderResetPassword(`#token=${VALID_TOKEN}`);

            await userEvent.type(await screen.findByLabelText(/^nytt lösenord/i), "ValidPassword123");
            await userEvent.type(screen.getByLabelText(/bekräfta nytt lösenord/i), "ValidPassword123");
            await userEvent.click(screen.getByRole("button", {name: /återställ lösenord/i}));

            expect(await screen.findByText(/Servern startar fortfarande/)).toBeInTheDocument();
            expect(screen.queryByRole("alert")).not.toBeInTheDocument();
        });

        it("shows error when passwords do not match", async () => {
            renderResetPassword(`#token=${VALID_TOKEN}`);

            const passwordInput = await screen.findByLabelText(/^nytt lösenord/i);
            const confirmInput = screen.getByLabelText(/bekräfta nytt lösenord/i);
            const submitButton = screen.getByRole("button", {name: /återställ lösenord/i});

            await userEvent.type(passwordInput, "ValidPassword123");
            await userEvent.type(confirmInput, "MismatchPassword123");
            await userEvent.click(submitButton);

            expect(await screen.findByRole("alert")).toHaveTextContent(/matchar inte/i);
            expect(resetPassword).not.toHaveBeenCalled();
        });

        it("shows error when password is under 8 characters", async () => {
            renderResetPassword(`#token=${VALID_TOKEN}`);

            const passwordInput = await screen.findByLabelText(/^nytt lösenord/i);
            const confirmInput = screen.getByLabelText(/bekräfta nytt lösenord/i);
            const submitButton = screen.getByRole("button", {name: /återställ lösenord/i});

            await userEvent.type(passwordInput, "Short1");
            await userEvent.type(confirmInput, "Short1");
            await userEvent.click(submitButton);

            expect(await screen.findByRole("alert")).toHaveTextContent(/minst 8 tecken/i);
            expect(resetPassword).not.toHaveBeenCalled();
        });
    
        it("shows a used or expired link as invalid before the user types, without the form", async () => {
            vi.mocked(checkResetToken).mockRejectedValueOnce(invalidLinkError());
            renderResetPassword(`#token=${VALID_TOKEN}`);

            expect(await screen.findByText(/har gått ut eller har redan använts/i)).toBeInTheDocument();
            expect(checkResetToken).toHaveBeenCalledWith(VALID_TOKEN);
            expect(screen.queryByLabelText(/bekräfta nytt lösenord/i)).not.toBeInTheDocument();
        });

        it("shows the invalid-link notice, not an English message, if the link stops working before submit", async () => {
            vi.mocked(resetPassword).mockRejectedValueOnce(invalidLinkError());
            renderResetPassword(`#token=${VALID_TOKEN}`);

            await userEvent.type(await screen.findByLabelText(/^nytt lösenord/i), "ValidPassword123");
            await userEvent.type(screen.getByLabelText(/bekräfta nytt lösenord/i), "ValidPassword123");
            await userEvent.click(screen.getByRole("button", {name: /återställ lösenord/i}));

            expect(await screen.findByText(/har gått ut eller har redan använts/i)).toBeInTheDocument();
            expect(screen.queryByText("Reset link is invalid")).not.toBeInTheDocument();
        });
});
});
