// Tests for src/components/auth/LoginForm.tsx

import { describe, it, expect, vi, beforeEach, afterEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Routes, Route, useLocation } from "react-router-dom";
import LoginForm from "../../../components/auth/LoginForm";
import { checkGoogleLoginEnabled, loginUser } from "../../../services/authService.ts";
import { ApiError, ServerUnreachableError } from "../../../api/apiClient";
import { setServerStatus } from "../../../api/serverStatus";

// Replace the real authService (which calls the backend) with mock functions.
// checkGoogleLoginEnabled must return a Promise, because LoginForm calls .then() on it.
vi.mock("../../../services/authService.ts", () => ({
    checkGoogleLoginEnabled: vi.fn().mockResolvedValue(false),
    loginUser: vi.fn(),
}));

// Draw the form inside a test router. The fake /dashboard page lets us
// see whether a successful login navigates there.
function renderLoginForm() {
    render(
        <MemoryRouter initialEntries={["/login"]}>
            <Routes>
                <Route path="/login" element={<LoginForm />} />
                <Route path="/dashboard" element={<p>Dashboard page</p>} />
            </Routes>
        </MemoryRouter>
    );
}

// Shows the router state as text, so a test can see when it has been cleared.
function LocationStateProbe() {
    const location = useLocation();
    return <p data-testid="location-state">{JSON.stringify(location.state)}</p>;
}

describe("LoginForm", () => {

    beforeEach(() => {
        vi.clearAllMocks();   // forget calls recorded by earlier tests
    });

    afterEach(() => {
        vi.restoreAllMocks(); // undo vi.spyOn (console.error)
        localStorage.clear(); // remove any saved token
        setServerStatus("ok"); // the server status is shared by the whole app
    });

    it("shows a notice from the login page in the form, as an alert (#188)", () => {
        render(
            <MemoryRouter>
                <LoginForm notice="Din session har gått ut." />
            </MemoryRouter>
        );

        expect(screen.getByRole("alert")).toHaveTextContent("Din session har gått ut.");
    });

    it("shows no notice when there is none", () => {
        renderLoginForm();

        expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });

    it("hides the Google button when Google login is not configured", async () => {
        // Arrange: the mock at the top answers "not configured" (false)
        renderLoginForm();

        // Assert: wait until the check has run, then the button should be missing
        await waitFor(() => expect(checkGoogleLoginEnabled).toHaveBeenCalled());
        expect(screen.queryByRole("button", { name: "Fortsätt med Google" })).not.toBeInTheDocument();
    });

    it("shows the Google button when Google login is configured", async () => {
        // Arrange: this time the check answers "configured" (true), for one call only
        vi.mocked(checkGoogleLoginEnabled).mockResolvedValueOnce(true);
        renderLoginForm();

        // Assert: findByRole waits until the button appears (or times out)
        expect(await screen.findByRole("button", { name: "Fortsätt med Google" })).toBeInTheDocument();
    });

    it("shows an error message and does not log in when the fields are empty", async () => {
        // Arrange
        renderLoginForm();

        // Act: click "Log In" without typing anything
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        // Assert: the user is told what is missing, and the backend is never called
        // role="alert" is how screen readers (and this test) find the error message
        expect(screen.getByRole("alert")).toHaveTextContent("Vänligen ange både e-postadress och lösenord");
        expect(loginUser).not.toHaveBeenCalled();
    });

    it("shows the app's error and does not log in when the email is invalid", async () => {
        renderLoginForm();

        await userEvent.type(screen.getByLabelText("E-postadress"), "hhh");
        await userEvent.type(screen.getByLabelText("Lösenord"), "secret123");
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        expect(screen.getByRole("alert")).toHaveTextContent("Ange en giltig e-postadress.");
        expect(loginUser).not.toHaveBeenCalled();
    });

    it("saves the token and goes to the dashboard after a successful login", async () => {
        // Arrange: the fake backend accepts the login and returns a token
        vi.mocked(loginUser).mockResolvedValue({ token: "test-token", tokenType: "Bearer" });
        renderLoginForm();

        // Act: fill in the form and log in
        await userEvent.type(screen.getByLabelText("E-postadress"), "anna@example.com");
        await userEvent.type(screen.getByLabelText("Lösenord"), "secret123");
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        // Assert: the backend got what was typed, the token is saved, and the dashboard shows
        expect(loginUser).toHaveBeenCalledWith({ email: "anna@example.com", password: "secret123" });
        expect(await screen.findByText("Dashboard page")).toBeInTheDocument();
        expect(localStorage.getItem("token")).toBe("test-token");
    });

    it("shows an error message and saves no token when the login fails", async () => {
        // Arrange: the fake backend rejects the login
        vi.mocked(loginUser).mockRejectedValue(new Error("401"));
        vi.spyOn(console, "error").mockImplementation(() => {}); // keep test output clean
        renderLoginForm();

        // Act
        await userEvent.type(screen.getByLabelText("E-postadress"), "anna@example.com");
        await userEvent.type(screen.getByLabelText("Lösenord"), "wrong-password");
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        // Assert: findByRole waits until the error message has appeared (or times out)
        expect(await screen.findByRole("alert")).toHaveTextContent("Fel e-postadress eller lösenord.");
        expect(localStorage.getItem("token")).toBeNull();
    });

    it("asks to wait, not an error, when the server can't be reached while it may still be starting", async () => {
        vi.mocked(loginUser).mockRejectedValue(new ServerUnreachableError());
        vi.spyOn(console, "error").mockImplementation(() => {});
        setServerStatus("starting");
        renderLoginForm();

        await userEvent.type(screen.getByLabelText("E-postadress"), "anna@example.com");
        await userEvent.type(screen.getByLabelText("Lösenord"), "password");
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        expect(await screen.findByRole("status")).toHaveTextContent("Servern startar fortfarande.");
        expect(screen.queryByText(/Fel e-postadress eller lösenord/)).not.toBeInTheDocument();
    });

    it.each([
        ["the server can't be reached and the banner has given up", new ServerUnreachableError(), "Det går inte att nå servern"],
        ["the server answers with an error", new ApiError("", 500), "Ett oväntat fel uppstod."],
    ])("says so instead of 'Invalid email or password' when %s", async (_case, error, message) => {
        setServerStatus("unreachable");
        vi.mocked(loginUser).mockRejectedValue(error);
        vi.spyOn(console, "error").mockImplementation(() => {});
        renderLoginForm();

        await userEvent.type(screen.getByLabelText("E-postadress"), "anna@example.com");
        await userEvent.type(screen.getByLabelText("Lösenord"), "password");
        await userEvent.click(screen.getByRole("button", { name: "Logga in" }));

        expect(await screen.findByRole("alert")).toHaveTextContent(message);
    });

    it("shows the account creation success message when navigated from registration", async () => {
        // Arrange: render with initialEntries that include state
        render (
            <MemoryRouter initialEntries={[{ pathname: "/login", state: { accountCreated: true } }]}>
                <Routes>
                    <Route path="/login" element={<LoginForm />} />
                </Routes>
            </MemoryRouter>
        );

        // Assert: the success message is shown
        expect(await screen.findByRole("status")).toHaveTextContent("Konto skapat! Du kan nu logga in.");
    });

    it("does not show the account creation success message when opened directly", async () => {
        // Arrange: render normally without state
        renderLoginForm();

        // Assert: no status role message should be present
        expect(screen.queryByRole("status")).not.toBeInTheDocument();
    });

    it("clears the account-created state after showing the message, so a refresh does not show it again (#296)", async () => {
        render(
            <MemoryRouter initialEntries={[{ pathname: "/login", state: { accountCreated: true } }]}>
                <Routes>
                    <Route path="/login" element={<><LoginForm /><LocationStateProbe /></>} />
                </Routes>
            </MemoryRouter>
        );

        expect(await screen.findByRole("status")).toHaveTextContent("Konto skapat! Du kan nu logga in.");
        await waitFor(() => expect(screen.getByTestId("location-state")).toHaveTextContent("null"));
    });

});
