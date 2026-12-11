import * as React from 'react';
import { authApi } from '@/api/endpoints/auth';
import { TOKEN_STORAGE_KEY, USER_STORAGE_KEY } from '@/api/http';
import type { AuthResponse, Role, UserDto } from '@/api/types';
import { queryClient } from '@/app/query-client';

interface AuthContextValue {
  user: UserDto | null;
  token: string | null;
  isAuthenticated: boolean;
  mustChangePassword: boolean;
  loading: boolean;
  login: (email: string, password: string) => Promise<AuthResponse>;
  logout: () => Promise<void>;
  refreshMe: () => Promise<UserDto | null>;
  setUserState: (user: UserDto | null) => void;
}

const AuthContext = React.createContext<AuthContextValue | null>(null);

function readStoredUser(): UserDto | null {
  try {
    const raw = localStorage.getItem(USER_STORAGE_KEY);
    return raw ? (JSON.parse(raw) as UserDto) : null;
  } catch {
    return null;
  }
}

export function getPortalHome(role?: Role | null): string {
  return role === 'TEACHER' ? '/teacher' : '/admin';
}

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = React.useState<UserDto | null>(() => readStoredUser());
  const [token, setToken] = React.useState<string | null>(() =>
    localStorage.getItem(TOKEN_STORAGE_KEY)
  );
  const [loading, setLoading] = React.useState(false);

  const setUserState = React.useCallback((next: UserDto | null) => {
    setUser(next);
    if (next) {
      localStorage.setItem(USER_STORAGE_KEY, JSON.stringify(next));
    } else {
      localStorage.removeItem(USER_STORAGE_KEY);
    }
  }, []);

  const refreshMe = React.useCallback(async (): Promise<UserDto | null> => {
    if (!localStorage.getItem(TOKEN_STORAGE_KEY)) return null;
    try {
      const res = await authApi.getMe();
      if (res.data.role === 'STUDENT') {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
        localStorage.removeItem(USER_STORAGE_KEY);
        queryClient.clear();
        setToken(null);
        setUserState(null);
        return null;
      }
      setUserState(res.data);
      return res.data;
    } catch {
      return null;
    }
  }, [setUserState]);

  React.useEffect(() => {
    if (token) {
      void refreshMe();
    }
  }, [token, refreshMe]);

  const login = React.useCallback(
    async (email: string, password: string): Promise<AuthResponse> => {
      setLoading(true);
      try {
        queryClient.clear();
        const res = await authApi.login(email, password);
        const data = res.data;
        if (data.role === 'STUDENT') {
          throw new Error('Học viên vui lòng sử dụng ứng dụng Android');
        }
        const syncedUser: UserDto = {
          ...data.user,
          mustChangePassword: data.mustChangePassword,
        };
        localStorage.setItem(TOKEN_STORAGE_KEY, data.token);
        setToken(data.token);
        setUserState(syncedUser);
        return data;
      } finally {
        setLoading(false);
      }
    },
    [setUserState]
  );

  const logout = React.useCallback(async () => {
    try {
      if (localStorage.getItem(TOKEN_STORAGE_KEY)) {
        await authApi.logout();
      }
    } catch {
      // Stateless JWT: ignore network errors on logout
    } finally {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      queryClient.clear();
      setToken(null);
      setUser(null);
    }
  }, []);

  const value = React.useMemo<AuthContextValue>(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(token && user),
      mustChangePassword: Boolean(user?.mustChangePassword),
      loading,
      login,
      logout,
      refreshMe,
      setUserState,
    }),
    [user, token, loading, login, logout, refreshMe, setUserState]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = React.useContext(AuthContext);
  if (!ctx) throw new Error('useAuth phải được sử dụng bên trong AuthProvider');
  return ctx;
}
