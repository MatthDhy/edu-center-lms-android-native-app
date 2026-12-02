import axios, { type AxiosRequestConfig } from 'axios';
import type { ApiResponse } from './types';

export const TOKEN_STORAGE_KEY = 'celehub_token';
export const USER_STORAGE_KEY = 'celehub_user';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  headers: { 'Content-Type': 'application/json' },
});

apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(TOKEN_STORAGE_KEY);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

apiClient.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status as number | undefined;
    const url = (error.config?.url as string | undefined) ?? '';
    const isLoginCall = url.includes('/api/auth/login');
    const serverMessage =
      typeof error.response?.data?.message === 'string'
        ? error.response.data.message
        : undefined;

    if (status === 401 && !isLoginCall) {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
      localStorage.removeItem(USER_STORAGE_KEY);
      if (window.location.pathname !== '/login') {
        window.location.assign('/login');
      }
    } else if (
      status === 403 &&
      serverMessage &&
      serverMessage.toLowerCase().includes('đổi mật khẩu')
    ) {
      if (window.location.pathname !== '/change-password') {
        window.location.assign('/change-password?forced=1');
      }
    }

    const message = serverMessage || error.message || 'Đã có lỗi xảy ra';
    return Promise.reject(new Error(message));
  }
);

export const http = {
  get: <T>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>> =>
    apiClient.get(url, config),
  post: <T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> =>
    apiClient.post(url, data, config),
  put: <T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> =>
    apiClient.put(url, data, config),
  patch: <T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<ApiResponse<T>> =>
    apiClient.patch(url, data, config),
  delete: <T>(url: string, config?: AxiosRequestConfig): Promise<ApiResponse<T>> =>
    apiClient.delete(url, config),
  getBlob: (url: string, config?: AxiosRequestConfig): Promise<Blob> =>
    apiClient.get(url, { ...config, responseType: 'blob' }),
};

export const multipartConfig: AxiosRequestConfig = {
  headers: { 'Content-Type': 'multipart/form-data' },
};
