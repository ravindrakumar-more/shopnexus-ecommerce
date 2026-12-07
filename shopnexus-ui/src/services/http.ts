import { appConfig } from '@/config/appConfig';

/** Error carrying the RFC 9457 problem details returned by the API. */
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
    public code?: string,
    public fieldErrors?: Record<string, string>,
  ) {
    super(message);
  }
}

type TokenProvider = () => Promise<string | null>;
let tokenProvider: TokenProvider = async () => null;
let onUnauthorized: () => void = () => {};

/** Called by the auth layer so every request can carry a fresh access token. */
export function configureAuth(provider: TokenProvider, unauthorized: () => void) {
  tokenProvider = provider;
  onUnauthorized = unauthorized;
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  auth?: boolean;
  signal?: AbortSignal;
}

async function send(path: string, opts: RequestOptions, accept: string): Promise<Response> {
  const headers: Record<string, string> = { Accept: accept };
  if (opts.body !== undefined) headers['Content-Type'] = 'application/json';
  if (opts.auth !== false) {
    const token = await tokenProvider();
    if (token) headers.Authorization = `Bearer ${token}`;
  }
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), appConfig.api.timeoutMs);
  opts.signal?.addEventListener('abort', () => ctrl.abort());
  try {
    const res = await fetch(`${appConfig.api.baseUrl}${path}`, {
      method: opts.method ?? 'GET',
      headers,
      body: opts.body === undefined ? undefined : JSON.stringify(opts.body),
      signal: ctrl.signal,
    });
    if (!res.ok) {
      if (res.status === 401 && opts.auth !== false) onUnauthorized();
      let message = `Request failed (${res.status})`;
      let code: string | undefined;
      let fieldErrors: Record<string, string> | undefined;
      try {
        const problem = await res.json();
        message = problem.detail ?? problem.title ?? message;
        code = problem.code;
        fieldErrors = problem.errors;
        if (fieldErrors) message = `${message}: ${Object.entries(fieldErrors).map(([k, v]) => `${k} ${v}`).join(', ')}`;
      } catch {
        /* non-JSON error body */
      }
      throw new ApiError(res.status, message, code, fieldErrors);
    }
    return res;
  } catch (e) {
    if (e instanceof ApiError) throw e;
    if (e instanceof DOMException && e.name === 'AbortError') throw new ApiError(0, 'The server took too long to respond');
    throw new ApiError(0, 'Cannot reach ShopNexus servers. Check your connection.');
  } finally {
    clearTimeout(timer);
  }
}

export async function api<T>(path: string, opts: RequestOptions = {}): Promise<T> {
  const res = await send(path, opts, 'application/json');
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export async function apiBlob(path: string, opts: RequestOptions = {}): Promise<Blob> {
  const res = await send(path, opts, '*/*');
  return res.blob();
}

/** Downloads a protected file (e.g. invoice PDF) using the bearer token. */
export async function downloadFile(path: string, fileName: string) {
  const blob = await apiBlob(path);
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 5000);
}
