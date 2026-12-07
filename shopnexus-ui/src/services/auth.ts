import { appConfig } from '@/config/appConfig';
import type { User } from '@/types';

const ACCOUNTS: { email: string; name: string }[] = [
  { email: 'demo.user@gmail.com', name: 'Demo User' },
  { email: 'aarav.kapoor@gmail.com', name: 'Aarav Kapoor' },
  { email: 'diya.nair@gmail.com', name: 'Diya Nair' },
];

// Mock Google account chooser. In production this is replaced by the real
// Google OAuth flow configured via appConfig.auth.googleClientId.
export const authService = {
  current(): User | null {
    try {
      const raw = localStorage.getItem(appConfig.storageKeys.user);
      return raw ? (JSON.parse(raw) as User) : null;
    } catch {
      return null;
    }
  },

  signIn(email: string): User {
    const known = ACCOUNTS.find((a) => a.email.toLowerCase() === email.trim().toLowerCase());
    const name = known?.name ?? email.split('@')[0].replace(/[._-]/g, ' ').replace(/\b\w/g, (c) => c.toUpperCase());
    const user: User = {
      id: `google-${email.toLowerCase().trim()}`,
      name,
      email: email.trim(),
      initials: name.split(' ').map((w) => w[0]).slice(0, 2).join('').toUpperCase(),
    };
    localStorage.setItem(appConfig.storageKeys.user, JSON.stringify(user));
    return user;
  },

  signOut() {
    localStorage.removeItem(appConfig.storageKeys.user);
  },

  suggestedAccounts() {
    return ACCOUNTS;
  },
};
