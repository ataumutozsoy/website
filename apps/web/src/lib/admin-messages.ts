// The sign-in page's texts (spec 0007, R-2, R-3, R-4, R-6, R-8), shared by the page and its tests.

export const MESSAGES = {
  rejected: 'Username or password is incorrect.',
  ended: 'Your session has ended. Sign in again.',
  signedOut: 'You have signed out.',
  unavailable: 'Sign-in is temporarily unavailable. Try again later.',
  usernameMissing: 'Enter your username',
  passwordMissing: 'Enter your password',
  usernameTooLong: 'Username must be 64 characters or fewer',
  passwordTooLong: 'Password must be 128 characters or fewer',
} as const;

/** "Too many attempts. Try again in N minutes." (R-3). */
export const tooMany = (minutes: number) =>
  `Too many attempts. Try again in ${minutes} ${minutes === 1 ? 'minute' : 'minutes'}.`;
