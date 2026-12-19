// @vitest-environment jsdom
// Tests for src/pages/RouteError/RouteError.tsx (a page that can't be shown).
// The texts are the real Swedish ones (setupTests.ts loads the translations).

import {describe, it, expect, vi, afterEach} from "vitest";
import {render, screen} from "@testing-library/react";
import {createMemoryRouter, RouterProvider} from "react-router-dom";
import RouteError from "../../pages/RouteError/RouteError";

afterEach(() => vi.restoreAllMocks());

// Stands in for a separately loaded page whose file can't be downloaded.
const PageThatFailsToLoad = () => {
    throw new TypeError("Failed to fetch dynamically imported module");
};

describe("RouteError", () => {
    it("shows a Swedish message and a retry button instead of the technical error page", () => {
        vi.spyOn(console, "error").mockImplementation(() => {});
        const router = createMemoryRouter(
            [{errorElement: <RouteError />, children: [{path: "/statistics", element: <PageThatFailsToLoad />}]}],
            {initialEntries: ["/statistics"]});
        render(<RouterProvider router={router} />);

        expect(screen.getByRole("heading", {name: "Sidan kunde inte visas"})).toBeInTheDocument();
        expect(screen.getByRole("button", {name: "Försök igen"})).toBeInTheDocument();
        expect(screen.queryByText(/Failed to fetch/)).not.toBeInTheDocument();
    });
});
