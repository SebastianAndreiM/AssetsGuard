"use client"

import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react"
import { AuthAPI, setToken, type User } from "@/lib/api"

type AuthContextValue = {
  user: User | null
  loading: boolean
  login: (login: string, password: string) => Promise<void>
  register: (email: string, username: string, password: string) => Promise<void>
  logout: () => void
  refreshUser: () => Promise<void>
}

const AuthCtx = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [loading, setLoading] = useState(true)

  const refreshUser = useCallback(async () => {
    try {
      const me = await AuthAPI.me()
      setUser(me)
    } catch (err) {
      // On failure (e.g., 401), ensure cleared
      setUser(null)
      setToken(null)
    }
  }, [])

  useEffect(() => {
    // Initialize from localStorage token if present
    const t = typeof window !== "undefined" ? localStorage.getItem("auth_token") : null
    if (!t) {
      setLoading(false)
      return
    }
    // Ensure in-memory token is set (setToken is imported from lib/api)
    setToken(t)
    refreshUser().finally(() => setLoading(false))
  }, [refreshUser])

  useEffect(() => {
    // Global 401 listener to auto-logout
    const handler = () => {
      setUser(null)
      setToken(null)
    }
    if (typeof window !== "undefined") {
      window.addEventListener("auth_unauthorized", handler as EventListener)
    }
    return () => {
      if (typeof window !== "undefined") {
        window.removeEventListener("auth_unauthorized", handler as EventListener)
      }
    }
  }, [])

  const login = useCallback(async (login: string, password: string) => {
    const resp = await AuthAPI.login(login, password)
    setUser(resp.user)
  }, [])

  const register = useCallback(async (email: string, username: string, password: string) => {
    const resp = await AuthAPI.register(email, username, password)
    setUser(resp.user)
  }, [])

  const logout = useCallback(() => {
    setUser(null)
    setToken(null)
  }, [])

  const value = useMemo<AuthContextValue>(() => ({ user, loading, login, register, logout, refreshUser }), [user, loading, login, register, logout, refreshUser])

  return <AuthCtx.Provider value={value}>{children}</AuthCtx.Provider>
}

export function useAuth() {
  const ctx = useContext(AuthCtx)
  if (!ctx) throw new Error("useAuth must be used within AuthProvider")
  return ctx
}
