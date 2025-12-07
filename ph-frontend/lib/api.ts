// Centralized API client for auth and protected requests
// Works in Next.js (App Router). Configure base URL via NEXT_PUBLIC_API_BASE.

export type User = {
  id: number
  email: string
  username: string
  role: string
  createdAt: string
}

export type AuthResponse = {
  token: string
  user: User
}

const BASE = process.env.NEXT_PUBLIC_API_BASE || process.env.VITE_API_BASE || "http://localhost:8081"

let token: string | null = undefined

if (typeof window !== "undefined") {
  token = window.localStorage.getItem("auth_token")
}

export function getToken() {
  return token
}

export function setToken(t: string | null) {
  token = t
  if (typeof window !== "undefined") {
    if (t) window.localStorage.setItem("auth_token", t)
    else window.localStorage.removeItem("auth_token")
  }
}

export async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  headers.set("Content-Type", "application/json")
  if (token) headers.set("Authorization", `Bearer ${token}`)

  const res = await fetch(`${BASE}${path}`, { ...options, headers, credentials: "omit" })

  if (res.status === 401) {
    let message = "Unauthorized"
    try {
      const txt = await res.text()
      if (txt) message = txt
    } catch {
      // ignore
    }
    setToken(null)
    if (typeof window !== "undefined") {
      window.dispatchEvent(new CustomEvent("auth_unauthorized"))
    }
    throw new Error(message)
  }

  if (!res.ok) {
    let message = res.statusText
    try {
      const text = await res.text()
      message = text || message
    } catch {
      // ignore
    }
    throw new Error(message)
  }

  const authHeader = res.headers.get("Authorization")
  if (authHeader?.startsWith("Bearer ")) {
    setToken(authHeader.substring("Bearer ".length))
  }

  // Prefer reading explicit JSON body
  const data = (await res.json()) as T

  // If response body contains token, persist it (preferred)
  const bodyToken = (data as any)?.token as string | undefined
  if (bodyToken) setToken(bodyToken)

  return data
}

export const AuthAPI = {
  async register(email: string, username: string, password: string): Promise<AuthResponse> {
    return request<AuthResponse>("/api/auth/register", {
      method: "POST",
      body: JSON.stringify({ email, username, password }),
    })
  },

  async login(login: string, password: string): Promise<AuthResponse> {
    return request<AuthResponse>("/api/auth/login", {
      method: "POST",
      body: JSON.stringify({ login, password }),
    })
  },

  async me(): Promise<User> {
    return request<User>("/api/users/me")
  },
}
