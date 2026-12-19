import { markServerStarting, setServerStatus } from "./serverStatus";

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || "http://localhost:8080";

export class ApiError extends Error {
    readonly status: number;
    constructor(message: string, status: number) {
        super(message);
        this.name = "ApiError";
        this.status = status;
    }
}

// How long to wait for an answer before giving up. A sleeping backend on
// Render has been measured to take about 2½–3 minutes to wake up; 5 minutes
// leaves room for a slow start.
export const REQUEST_TIMEOUT_MS = 300_000;

// How long a request may wait before we tell the user the server is starting.
export const STARTING_MESSAGE_AFTER_MS = 5_000;

// Counts answers from the backend. A slow request compares it with the count
// from when it started: if another request got an answer meanwhile, the
// server is clearly awake, so we don't show "starting".
let answerCount = 0;

// Thrown when no usable answer comes from the backend: the request failed
// (offline, server down, blocked by CORS), took longer than
// REQUEST_TIMEOUT_MS, or the host answered that the server is unavailable.
export class ServerUnreachableError extends Error {
    constructor() {
        super("The server can't be reached. Please try again later.");
        this.name = "ServerUnreachableError";
    }
}

// Answers from the host (e.g. Render) when the backend itself is down or restarting.
export const SERVER_UNAVAILABLE_STATUSES = [502, 503, 504];

// Login, register, password reset etc. These work without a login, so they get
// no token (an old token makes the backend answer 401 even here), and a 401
// from them means wrong input, not an expired login.
const isAuthEndpoint = (endpoint: string): boolean =>
    endpoint.startsWith("/api/auth/") || endpoint.startsWith("/auth/");


/**
 * The caller names the type it expects (apiClient<User>(...), or the type of
 * the variable it assigns to); the response isn't checked against it.
 */
const apiClient = async <T = unknown>(
    endpoint: string,
    options: RequestInit = {}
): Promise<T> => {

    const token = localStorage.getItem("token");

    const headers = new Headers(options.headers);

    if (!headers.has("Content-Type")) {
        headers.set("Content-Type", "application/json");
    }

    if (token && !isAuthEndpoint(endpoint)) {
        headers.set("Authorization", `Bearer ${token}`);
    }

    // AbortController lets us cancel the request ourselves when it takes too long.
    const controller = new AbortController();
    const timeoutId = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

    const answersBefore = answerCount;
    const startingId = setTimeout(() => {
        if (answerCount === answersBefore) markServerStarting();
    }, STARTING_MESSAGE_AFTER_MS);

    let response: Response;
    try {
        response = await fetch(`${API_BASE_URL}${endpoint}`, {
            ...options,
            headers,
            signal: controller.signal,
        });
    } catch {
        // fetch only throws when no answer came at all, or when we aborted it.
        markServerStarting();
        throw new ServerUnreachableError();
    } finally {
        clearTimeout(timeoutId);
        clearTimeout(startingId);
    }

    if (SERVER_UNAVAILABLE_STATUSES.includes(response.status)) {
        markServerStarting();
        throw new ServerUnreachableError();
    }
    answerCount++;
    setServerStatus("ok");

    if (response.status === 401 && !isAuthEndpoint(endpoint)) {
        // Try to read the body to distinguish "account deleted" from
        // a plain session timeout. The backend sends {"code": "..."} only
        // for the delete case; everything else gets the normal redirect.
        const bodyText = await response.text();
        let isAccountDeleted = false;
        try {
            const body = JSON.parse(bodyText);
            isAccountDeleted = body?.code === "ACCOUNT_DELETED";
        } catch { /* not JSON — treat as ordinary 401 */ }

        localStorage.removeItem("token");
        if (!window.location.pathname.startsWith("/login")) {
            window.location.href = isAccountDeleted
                ? "/login?deleted=1"
                : "/login?expired=1";
        }
        throw new ApiError(bodyText || "Unauthorized", 401);
    }
    // The backend may return a refreshed JWT when the current one is
    // getting old. Store it so the next request uses it. Optional chaining
    // because a mock or a misbehaving proxy may not have a headers object.
    const refreshedToken = response.headers?.get?.("X-Refreshed-Token");
    if (refreshedToken) {
        localStorage.setItem("token", refreshedToken);
    }

    if (!response.ok) {
        const errorMessage = await response.text();
        throw new ApiError(
            errorMessage || `API request failed: ${response.status}`,
            response.status
        );
    }

    if (response.status === 204) {
        return null as T;
    }

    const contentType = response.headers.get("content-type");

    if (contentType?.includes("application/json")) {
        return response.json();
    }

    return (await response.text()) as T;
};

export default apiClient;
