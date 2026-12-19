import apiClient from "../api/apiClient";

// All calls go through apiClient, so they get its time limit and its
// "server can't be reached" handling (ServerUnreachableError).

export interface LoginRequest {
    email: string;
    password: string;
}

export interface LoginResponse {
    token: string;
    tokenType: string;
}

export const loginUser = async (
    request: LoginRequest
): Promise<LoginResponse> => {
    return apiClient("/api/auth/login", {
        method: "POST",
        body: JSON.stringify(request),
    });
};

export const checkGoogleLoginEnabled = async (): Promise<boolean> => {
    try {
        const data = await apiClient<{ enabled?: boolean } | null>("/api/auth/google/status");
        return data?.enabled === true;
    } catch {
        return false;
    }
};

export interface ForgotPasswordResponse {
    message: string;
}

// Errors are passed on unchanged (status included), so the page picks its own text.
export const forgotPassword = (email: string): Promise<ForgotPasswordResponse> =>
    apiClient("/api/auth/forgot-password", {
        method: "POST",
        body: JSON.stringify({email}),
    });

// Errors are passed on unchanged, so the page can pick its own text from the
// backend's code (e.g. INVALID_RESET_TOKEN) instead of showing the backend's message.
export const resetPassword = (token: string, newPassword: string): Promise<{message: string}> =>
    apiClient("/api/auth/reset-password", {
        method: "POST",
        body: JSON.stringify({token, newPassword}),
    });

// Checks a reset link without using it up. Resolves if the link works; rejects
// with code INVALID_RESET_TOKEN if it is unknown, expired or already used.
export const checkResetToken = (token: string): Promise<void> =>
    apiClient("/api/auth/reset-password/check", {
        method: "POST",
        body: JSON.stringify({token}),
    });
