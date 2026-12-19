import { getServerStatus } from "../api/serverStatus";

// Helpers for reading errors thrown by apiClient (an ApiError: the response body as
// message, plus the HTTP status). Kept outside apiClient.ts so tests that mock
// apiClient can still use them.

// The HTTP status, or undefined when there was no response (e.g. the network is down).
// Checks for a "status" field instead of instanceof ApiError, which also works with mocks.
export function errorStatus(error: unknown): number | undefined {
    return error instanceof Error && "status" in error && typeof error.status === "number"
        ? error.status : undefined;
}

// One text field from the backend's JSON error body, or undefined if it isn't there.
function bodyField(error: unknown, field: string): string | undefined {
    if (!(error instanceof Error)) return undefined;
    try {
        const body: unknown = JSON.parse(error.message);
        if (typeof body === "object" && body !== null && field in body) {
            const value = (body as Record<string, unknown>)[field];
            if (typeof value === "string") return value;
        }
    } catch { /* Not JSON, e.g. an empty body. */ }
    return undefined;
}

// The backend sends {"message": "..."}; returns that message, or undefined if there is none.
export function backendMessage(error: unknown): string | undefined {
    return bodyField(error, "message");
}

// Some errors also carry {"code": "..."} (e.g. "WRONG_PASSWORD"); returns that code,
// or undefined if there is none. Check the code, not the message, to tell errors apart.
export function backendCode(error: unknown): string | undefined {
    return bodyField(error, "code");
}

// A 500 also carries {"reference": "7F3A2C"}, the code written to the server log
// with the full error. Show it so a reported error can be found there.
export function backendReference(error: unknown): string | undefined {
    return bodyField(error, "reference");
}

// True when the backend gave no usable answer (see ServerUnreachableError in apiClient.ts).
// Checks the name instead of instanceof, which also works with mocks.
export function isServerUnreachable(error: unknown): boolean {
    return error instanceof Error && error.name === "ServerUnreachableError";
}

// For a request the server didn't answer: while the server may still be
// starting (orange banner), a calm "still starting, press again" text; only
// once the banner has given up (red), the "can't reach the server" error.
// Returns the text key and whether it is an error or just a wait notice.
export function serverUnreachableText(): { key: string; isError: boolean } {
    return getServerStatus() === "unreachable"
        ? { key: "serverStatus.error", isError: true }
        : { key: "serverStatus.stillStarting", isError: false };
}
