import {beforeEach, describe, expect, it, vi} from "vitest";
import {act, fireEvent, render, screen} from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import Subjects from "../../../pages/Admin/Subjects";
import apiClient from "../../../api/apiClient";

vi.mock("../../../api/apiClient", () => ({default: vi.fn()}));

const httpError = (status: number, body: string) => Object.assign(new Error(body), {status});
const subject = {id: 1, name: "Safety", description: "Safe hunting", questionCount: 0};
const mutations = () => vi.mocked(apiClient).mock.calls.filter(([, options]) => options?.method);
beforeEach(() => { vi.resetAllMocks(); vi.mocked(apiClient).mockResolvedValue([subject]); });

async function open(mode: "create" | "edit" | "delete") {
    render(<Subjects />);
    await screen.findByRole("heading", {name: "Safety"});
    await userEvent.click(screen.getByRole("button", {name: mode === "create" ? "Skapa ämne" : `${mode === "edit" ? "Redigera" : "Ta bort"} ämne Safety`}));
}
function fill(name = "Wildlife", description = "Wildlife description") {
    fireEvent.change(screen.getByLabelText("Namn (obligatoriskt)"), {target: {value: name}});
    fireEvent.change(screen.getByLabelText("Beskrivning"), {target: {value: description}});
}

describe("Subject management", () => {
    it("loads names, descriptions and question counts", async () => {
        render(<Subjects />);
        expect(screen.getByRole("status")).toHaveTextContent("Laddar ämnen...");
        expect(await screen.findByRole("heading", {name: "Safety"})).toBeInTheDocument();
        expect(screen.getByText("Safe hunting")).toBeInTheDocument();
        expect(screen.getByText("0 frågor")).toBeInTheDocument();
        expect(apiClient).toHaveBeenCalledWith("/api/subjects");
    });
    it("shows an empty state and allows creation", async () => {
        vi.mocked(apiClient).mockResolvedValue([]);
        render(<Subjects />);
        expect(await screen.findByText(/Inga ämnen tillgängliga/)).toBeInTheDocument();
        await userEvent.click(screen.getByRole("button", {name: "Skapa ämne"}));
        expect(screen.getByRole("form", {name: "Skapa ämne"})).toBeInTheDocument();
        expect(screen.getByLabelText("Namn (obligatoriskt)")).toHaveFocus();
    });
    it("shows a safe load failure and retries", async () => {
        vi.mocked(apiClient).mockRejectedValueOnce(new Error("SQL secret"));
        render(<Subjects />);
        expect(await screen.findByRole("alert")).toHaveTextContent("Det gick inte att ladda ämnena. Försök igen.");
        await userEvent.click(screen.getByRole("button", {name: "Försök ladda ämnen igen"}));
        expect(await screen.findByRole("heading", {name: "Safety"})).toBeInTheDocument();
    });
    it.each([
        ["", "description", "Ange ett ämnesnamn."],
        ["   ", "description", "Ange ett ämnesnamn."],
        ["x".repeat(256), "description", "Namn och beskrivning får högst vara 255 tecken var."],
        ["Name", "x".repeat(256), "Namn och beskrivning får högst vara 255 tecken var."]
    ])("validates input before sending", async (name, description, message) => {
        await open("create"); fill(name, description);
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(screen.getByRole("alert")).toHaveTextContent(message);
        expect(mutations()).toHaveLength(0);
    });
    it("creates using the required payload and immediately displays the server response", async () => {
        await open("create"); fill(" Wildlife ", " Wildlife description ");
        vi.mocked(apiClient).mockResolvedValueOnce({...subject, id: 2, name: "Wildlife", description: "Wildlife description"});
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(apiClient).toHaveBeenCalledWith("/api/admin/subjects", {method: "POST", body: JSON.stringify({name: "Wildlife", description: "Wildlife description", includedInMockExam: true})});
        expect(await screen.findByRole("heading", {name: "Wildlife"})).toBeInTheDocument();
        expect(screen.getByRole("status")).toHaveTextContent('Ämne "Wildlife" skapades.');
        expect(screen.getByRole("button", {name: "Skapa ämne"})).toHaveFocus();
    });
    it("saves a subject without a description", async () => {
        await open("create"); fill("Wildlife", "");
        vi.mocked(apiClient).mockResolvedValueOnce({...subject, id: 2, name: "Wildlife", description: ""});
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(apiClient).toHaveBeenCalledWith("/api/admin/subjects", {method: "POST", body: JSON.stringify({name: "Wildlife", description: "", includedInMockExam: true})});
    });
    it("prepopulates and updates both fields using PUT", async () => {
        await open("edit");
        expect(screen.getByLabelText("Namn (obligatoriskt)")).toHaveValue("Safety");
        expect(screen.getByLabelText("Beskrivning")).toHaveValue("Safe hunting");
        fill("Renamed", "New description");
        vi.mocked(apiClient).mockResolvedValueOnce({...subject, name: "Renamed", description: "New description"});
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(apiClient).toHaveBeenCalledWith("/api/admin/subjects/1", {method: "PUT", body: JSON.stringify({name: "Renamed", description: "New description", includedInMockExam: true})});
        expect(await screen.findByRole("heading", {name: "Renamed"})).toBeInTheDocument();
        expect(screen.getByText("New description")).toBeInTheDocument();
        expect(screen.queryByRole("heading", {name: "Safety"})).not.toBeInTheDocument();
        expect(screen.getByRole("status")).toHaveTextContent("uppdaterades");
    });
    it.each(["create", "edit"] as const)("translates a 409 duplicate name on %s and preserves inputs", async mode => {
        await open(mode); fill();
        vi.mocked(apiClient).mockRejectedValueOnce(httpError(409, '{"message":"This change conflicts with existing data"}'));
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(await screen.findByRole("alert")).toHaveTextContent("Det finns redan ett ämne med det namnet. Välj ett annat namn.");
        expect(screen.getByLabelText("Namn (obligatoriskt)")).toHaveValue("Wildlife");
    });
    it.each([
        ["404", httpError(404, '{"message":"Subject not found with id: 1"}'), "Ämnet finns inte längre. Ämneslistan har uppdaterats."],
        ["403", httpError(403, "API request failed: 403"), "Du har inte behörighet att hantera ämnen. Logga in med ett administratörskonto."],
        ["network failure", new Error("Failed to fetch"), "Något gick fel. Försök igen. Om det fortsätter, kontakta en administratör."],
        ["400 too long", httpError(400, '{"message":"Name must be at most 255 characters"}'), "Servern godkände inte uppgifterna. Kontrollera fälten och försök igen."],
        ["500 with reference", httpError(500, '{"message":"An unexpected error occurred and has been logged as code 7F3A2C. Please try again.","reference":"7F3A2C"}'), "Ett oväntat fel uppstod (felkod 7F3A2C)."],
    ])("handles update failure: %s", async (_label, error, message) => {
        await open("edit"); fill();
        vi.mocked(apiClient).mockRejectedValueOnce(error);
        await userEvent.click(screen.getByRole("button", {name: "Spara ämne"}));
        expect(await screen.findByRole("alert")).toHaveTextContent(message);
        expect(screen.getByLabelText("Namn (obligatoriskt)")).toHaveValue("Wildlife");
        expect(screen.getByLabelText("Beskrivning")).toHaveValue("Wildlife description");
        expect(screen.getByRole("button", {name: "Spara ämne"})).toBeEnabled();
    });
    it("requires named confirmation, cancels without a request and deletes only on success", async () => {
        await open("delete");
        expect(screen.getByRole("region", {name: /Ta bort ämne|Delete subject/i})).toBeInTheDocument();
        expect(screen.getByRole("button", {name: /Avbryt borttagning|Cancel/i})).toHaveFocus();
        expect(mutations()).toHaveLength(0);
        await userEvent.click(screen.getByRole("button", {name: /Avbryt borttagning|Cancel/i}));
        expect(mutations()).toHaveLength(0);
        expect(screen.getByRole("button", {name: "Ta bort ämne Safety"})).toHaveFocus();
        await userEvent.click(screen.getByRole("button", {name: "Ta bort ämne Safety"}));
        vi.mocked(apiClient).mockResolvedValueOnce(null);
        await userEvent.click(screen.getByRole("button", {name: /Bekräfta borttagning|Confirm/i}));
        expect(apiClient).toHaveBeenCalledWith("/api/admin/subjects/1", {method: "DELETE"});
        expect(await screen.findByRole("status")).toHaveTextContent('Ämne "Safety" har tagits bort.');
        expect(screen.queryByRole("heading", {name: "Safety"})).not.toBeInTheDocument();
        expect(screen.getByRole("button", {name: "Skapa ämne"})).toHaveFocus();
    });
    it("preserves the subject when deletion is refused with 409 (subject in use)", async () => {
        await open("delete");
        vi.mocked(apiClient).mockRejectedValueOnce(httpError(409, '{"message":"This change conflicts with existing data"}'));
        await userEvent.click(screen.getByRole("button", {name: /Bekräfta borttagning|Confirm/i}));
        expect(await screen.findByRole("alert")).toHaveTextContent("Ämnet kan inte tas bort just nu eftersom det används av frågor eller övningsresultat. Inget ämne togs bort.");
        expect(screen.getByRole("heading", {name: "Safety"})).toBeInTheDocument();
        expect(screen.queryByRole("status")).not.toBeInTheDocument();
    });
    it.each(["create", "edit", "delete"] as const)("prevents duplicate %s requests and keeps retry usable", async mode => {
        await open(mode);
        if (mode !== "delete") fill();
        let reject!: (error: Error) => void;
        vi.mocked(apiClient).mockImplementationOnce(() => new Promise((_resolve, rejectRequest) => { reject = rejectRequest; }));
        const button = screen.getByRole("button", {name: mode === "delete" ? /Bekräfta borttagning|Confirm/i : "Spara ämne"});
        fireEvent.click(button); fireEvent.click(button);
        if (mode !== "delete") fireEvent.submit(screen.getByRole("form"));
        expect(mutations()).toHaveLength(1);
        expect(button).toBeDisabled();
        expect(screen.getByRole("heading", {name: "Safety"})).toBeInTheDocument();
        await act(async () => reject(new Error("Server unavailable")));
        expect(screen.getByRole("alert")).toHaveTextContent("Något gick fel. Försök igen. Om det fortsätter, kontakta en administratör.");
        expect(button).toBeEnabled();
        vi.mocked(apiClient).mockResolvedValueOnce(mode === "delete" ? null : {...subject, name: "Wildlife"});
        await userEvent.click(button);
        expect(mutations()).toHaveLength(2);
        expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });
});
