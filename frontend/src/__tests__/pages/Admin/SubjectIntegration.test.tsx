import {afterEach, beforeEach, describe, expect, it, vi} from "vitest";
import {render, screen, within} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import AppRoutes from "../../../routes/AppRoutes";
import apiClient from "../../../api/apiClient";
import {UserRole} from "../../../types/user";
import type {Subject} from "../../../types/subject";
import {fakeToken} from "../../fakeToken";

vi.mock("../../../api/apiClient", () => ({default: vi.fn()}));
beforeEach(() => {
    vi.resetAllMocks(); localStorage.setItem("token", fakeToken());
    window.history.replaceState({}, "", "/admin/subjects");
});
afterEach(() => localStorage.clear());

describe("Subject synchronization on navigation", () => {
    it.each(["create", "edit", "delete"] as const)("refreshes question selectors and practice cards after %s", async mode => {
        let subjects: Subject[] = [{id: 1, name: "Safety", description: "Safe hunting", questionCount: 0, includedInMockExam: true},
            {id: 2, name: "Wildlife", description: "Animals", questionCount: 0, includedInMockExam: true}];
        vi.mocked(apiClient).mockImplementation(async (endpoint, options) => {
            if (endpoint === "/api/users/me") return {id: 1, fullName: "Admin", role: UserRole.ADMIN};
            if (options?.method === "POST" || options?.method === "PUT" || options?.method === "DELETE") {
                const writeUrl = options.method === "POST" ? "/api/admin/subjects" : "/api/admin/subjects/1";
                if (endpoint !== writeUrl) throw new Error(`Unexpected write endpoint ${endpoint}`);
                if (options.method === "DELETE") { subjects = subjects.filter(item => item.id !== 1); return null; }
                const saved = {...JSON.parse(options.body as string), id: options.method === "POST" ? 3 : 1, questionCount: 0};
                subjects = options.method === "POST" ? [...subjects, saved] : subjects.map(item => item.id === 1 ? saved : item);
                return saved;
            }
            if (endpoint === "/api/subjects") return subjects;
            if (endpoint.startsWith("/api/admin/questions?")) return [];
            throw new Error(`Unexpected endpoint ${endpoint}`);
        });
        render(<AppRoutes />);
        await screen.findByRole("heading", {name: "Safety"}, {timeout: 5000});
        await userEvent.click(screen.getByRole("button", {name: mode === "create" ? "Skapa ämne" : `${mode === "edit" ? "Redigera" : "Ta bort"} ämne Safety`}));
        if (mode === "delete") await userEvent.click(screen.getByRole("button", {name: "Bekräfta borttagning"}));
        else {
            await userEvent.clear(screen.getByLabelText("Namn (obligatoriskt)"));
            await userEvent.type(screen.getByLabelText("Namn (obligatoriskt)"), "New subject");
            await userEvent.clear(screen.getByLabelText("Beskrivning (obligatoriskt)"));
            await userEvent.type(screen.getByLabelText("Beskrivning (obligatoriskt)"), "New description");
            await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        }
        await screen.findByText(new RegExp(`Ämne .* ${mode === "create" ? "skapades" : mode === "edit" ? "uppdaterades" : "har tagits bort"}\\.`));
        await userEvent.click(screen.getByRole("link", {name: "Frågor"}));
        await screen.findByRole("option", {name: `${mode === "delete" ? "Wildlife" : "New subject"} (0)`});
        if (mode !== "create") expect(screen.queryByRole("option", {name: "Safety (0)"})).not.toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", {name: "Lägg till fråga"}));
        expect(screen.getByLabelText("Frågans ämne (obligatoriskt)")).toHaveTextContent(mode === "delete" ? "Wildlife" : "New subject");
        await userEvent.click(screen.getByRole("link", {name: "Quiz"}));
        const practiceCard = (await screen.findByRole("heading", {name: "Öva per ämne"})).closest(".practice-card")!;
        await userEvent.click(within(practiceCard as HTMLElement).getByRole("button", {name: "Välj"}));
        expect(await screen.findByRole("heading", {name: mode === "delete" ? "Wildlife" : "New subject"})).toBeInTheDocument();
        if (mode !== "delete") expect(screen.getByText("New description")).toBeInTheDocument();
        if (mode !== "create") expect(screen.queryByRole("heading", {name: "Safety"})).not.toBeInTheDocument();
        expect(vi.mocked(apiClient).mock.calls.filter(([endpoint, options]) => endpoint === "/api/subjects" && !options?.method)).toHaveLength(3);
        const writes = vi.mocked(apiClient).mock.calls.filter(([, options]) => options?.method);
        expect(writes).toHaveLength(1);
        expect(writes[0][0]).toBe(mode === "create" ? "/api/admin/subjects" : "/api/admin/subjects/1");
    });
});
