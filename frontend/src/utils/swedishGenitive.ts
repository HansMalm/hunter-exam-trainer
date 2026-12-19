/**
 * Swedish genitive rule for names ending in s, x, or z: no extra "s".
 * English always gets "'s".
 */
export function getGenitive(name: string, locale: string): string {
    const trimmed = name.trim();
    if (!trimmed) return trimmed;

    if (locale === "sv") {
        const last = trimmed[trimmed.length - 1].toLowerCase();
        if (last === "s" || last === "x" || last === "z") {
            return trimmed;
        }
        return `${trimmed}s`;
    }

    // English
    if (trimmed.toLowerCase().endsWith("s")) {
        return `${trimmed}'`;
    }
    return `${trimmed}'s`;
}
