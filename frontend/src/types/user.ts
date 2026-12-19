export const UserRole = {
    STUDENT: "STUDENT",
    ADMIN: "ADMIN",
} as const;

export interface CurrentUserState {
    user: User | null;
    isLoading: boolean;
    error: string;
}

/** What Layout passes to its pages: the signed-in user, plus a way to update it. */
export interface CurrentUserContext extends CurrentUserState {
    /** Replaces the signed-in user, e.g. after an admin steps down. */
    setUser: (user: User) => void;
}

export interface User {

    id: number;
    fullName: string;
    email: string;
    role: typeof UserRole[keyof typeof UserRole];
    createdAt: string;
}
