import { describe, it, expect } from "vitest";
import { getGenitive } from "../../utils/swedishGenitive";

describe("swedishGenitive", () => {
    it("adds 's' for names not ending in s, x, or z in Swedish", () => {
        expect(getGenitive("Anna", "sv")).toBe("Annas");
        expect(getGenitive("Erik", "sv")).toBe("Eriks");
    });

    it("does not add 's' for names ending in s, x, or z in Swedish", () => {
        expect(getGenitive("Hans", "sv")).toBe("Hans");
        expect(getGenitive("Alex", "sv")).toBe("Alex");
        expect(getGenitive("Fritz", "sv")).toBe("Fritz");
    });

    it("handles English correctly", () => {
        expect(getGenitive("Anna", "en")).toBe("Anna's");
        expect(getGenitive("Hans", "en")).toBe("Hans'");
    });
});
