import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as authService from '../services/authService.js';
import { clearSession, loadSession, saveSession } from '../utils/session.js';

const AuthContext = createContext(null);

function toSession(authResponse) {
  return {
    token: authResponse.accessToken,
    expiresAt: Date.now() + authResponse.expiresInSeconds * 1000,
    user: authResponse.user,
  };
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(() => loadSession());

  const applySession = useCallback((next) => {
    if (next) {
      saveSession(next);
    } else {
      clearSession();
    }
    setSession(next);
  }, []);

  const login = useCallback(async (credentials) => {
    const response = await authService.loginRequest(credentials);
    const next = toSession(response);
    applySession(next);
    return next.user;
  }, [applySession]);

  const register = useCallback(async (payload) => {
    const response = await authService.registerRequest(payload);
    const next = toSession(response);
    applySession(next);
    return next.user;
  }, [applySession]);

  const logout = useCallback(async () => {
    try {
      await authService.logoutRequest();
    } catch {
      // The token may already be expired or revoked; the local session is cleared regardless.
    }
    applySession(null);
  }, [applySession]);

  const refreshUser = useCallback(async () => {
    const user = await authService.fetchCurrentUser();
    setSession((current) => {
      if (!current) {
        return current;
      }
      const next = { ...current, user };
      saveSession(next);
      return next;
    });
    return user;
  }, []);

  const updateUser = useCallback((patch) => {
    setSession((current) => {
      if (!current) {
        return current;
      }
      const next = { ...current, user: { ...current.user, ...patch } };
      saveSession(next);
      return next;
    });
  }, []);

  useEffect(() => {
    const handleUnauthorized = () => setSession(null);
    window.addEventListener('mediqueue:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('mediqueue:unauthorized', handleUnauthorized);
  }, []);

  useEffect(() => {
    const timer = window.setInterval(() => {
      setSession((current) => {
        if (current && Date.now() >= current.expiresAt) {
          clearSession();
          return null;
        }
        return current;
      });
    }, 30000);
    return () => window.clearInterval(timer);
  }, []);

  const value = useMemo(() => ({
    session,
    user: session?.user ?? null,
    isAuthenticated: Boolean(session && session.expiresAt > Date.now()),
    login,
    register,
    logout,
    refreshUser,
    updateUser,
  }), [session, login, register, logout, refreshUser, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside <AuthProvider>.');
  }
  return context;
}
