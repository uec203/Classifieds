import React, { createContext, useContext, useEffect, useState } from 'react';
import { apiFetch } from './api';

export interface User {
  id: string;
  auth_provider: string;
  google_id?: string | null;
  email?: string | null;
  name?: string | null;
  avatar_url?: string | null;
  phone?: string | null;
  phone_verified?: boolean;
}

interface AuthContextValue {
  user: User | null;
  loading: boolean;
  refreshUser: () => Promise<void>;
  logout: () => Promise<void>;
  showAuthModal: boolean;
  setShowAuthModal: (open: boolean) => void;
  toast: { msg: string; type: 'info' | 'error' | 'success' } | null;
  showToast: (msg: string, type?: 'info' | 'error' | 'success') => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export const AuthProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  const [showAuthModal, setShowAuthModal] = useState(false);
  const [toast, setToast] = useState<{ msg: string; type: 'info' | 'error' | 'success' } | null>(null);

  const showToast = (msg: string, type: 'info' | 'error' | 'success' = 'info') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 4000);
  };

  const refreshUser = async () => {
    try {
      const data = await apiFetch<{ authenticated: boolean; user: User }>('/api/auth/me');
      setUser(data.authenticated && data.user?.id ? data.user : null);
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  };

  const logout = async () => {
    await apiFetch('/api/auth/logout', { method: 'POST' });
    localStorage.removeItem('rh_token');
    setUser(null);
    showToast('Logged out successfully.');
  };

  useEffect(() => {
    refreshUser();
  }, []);

  return (
    <AuthContext.Provider value={{ user, loading, refreshUser, logout, showAuthModal, setShowAuthModal, toast, showToast }}>
      {children}
      {toast && (
        <div className={`toast-box ${toast.type === 'error' ? 'toast-error' : toast.type === 'success' ? 'toast-success' : ''}`}>
          {toast.msg}
        </div>
      )}
    </AuthContext.Provider>
  );
};

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
