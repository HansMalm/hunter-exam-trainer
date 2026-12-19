import apiClient from "../api/apiClient";
import type { LearnerProgress, LearnerSummary, PasswordResetLink } from "../types/learnerProgress";

// Admin pages for users and their progress (see the API spec, /api/admin/learners).
const endpoint = "/api/admin/learners";

// Every user as a light list (no email or results).
export const getLearners = (): Promise<LearnerSummary[]> => apiClient(endpoint);

// One user's progress, for the detail view.
export const getLearnerProgress = (userId: number): Promise<LearnerProgress> =>
    apiClient(`${endpoint}/${userId}`);

/**
 * Permanently deletes a student account (GDPR right to erasure).
 * Admin-only. Rejects with 403 if the target is an admin; the frontend
 * should also hide the button in that case.
 */
export const deleteStudent = (userId: number, password: string): Promise<void> =>
    apiClient(`/api/admin/users/${userId}`, {
        method: "DELETE",
        body: JSON.stringify({ password }),
    });

/**
 * Promotes a student to administrator ("ADMIN") or demotes an administrator
 * to student ("STUDENT"). Admin-only; the backend rejects self-demotion,
 * demoting the last administrator and unknown ids (409/404), so those errors
 * come back as failed promises with the backend's message.
 */
export const updateUserRole = (
    userId: number,
    role: LearnerSummary["role"],
    password?: string
): Promise<LearnerSummary> =>
    apiClient(`/api/admin/users/${userId}/role`, {
        method: "PUT",
        // JSON.stringify leaves out an undefined password.
        body: JSON.stringify({ role, password }),
    });

/**
 * Creates a one-time password reset link for a user whose reset email did not
 * arrive. Admin-only. The link replaces any earlier link the user has.
 */
export const createPasswordResetLink = (userId: number): Promise<PasswordResetLink> =>
    apiClient(`/api/admin/users/${userId}/password-reset-link`, { method: "POST" });
