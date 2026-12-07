/**
 * User query keys, in their own module so other features (the profile) can invalidate them
 * without importing the user hooks.
 */
export const USERS_KEY = ["users"] as const;
