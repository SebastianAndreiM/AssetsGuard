// File: components/navigation.tsx
"use client"

import Link from "next/link"
import { usePathname, useRouter } from "next/navigation"
import { useAuth } from "@/hooks/useAuth"
import { LogOut } from "lucide-react"

export function Navigation() {
    const pathname = usePathname()
    const router = useRouter()
    const { user, logout, loading } = useAuth()

    const handleLogout = async () => {
        try {
            if (logout) await logout()
        } finally {
            // Replace history so the user can't go back to a protected page
            router.replace("/")
        }
    }

    // Hide navigation on auth pages
    if (pathname === "/login" || pathname === "/register") {
        return null
    }

    return (
        <nav className="sticky top-0 z-50 w-full border-b border-border bg-background/95 backdrop-blur supports-[backdrop-filter]:bg-background/60">
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
                <div className="flex justify-between items-center h-16">
                    {user ? (
                        <Link href="/dashboard" className="flex items-center gap-2 font-bold text-xl">
                            <div className="w-8 h-8 bg-primary rounded-lg flex items-center justify-center">
                                <span className="text-primary-foreground text-sm font-bold">CG</span>
                            </div>
                            <span>CryptoGuard</span>
                        </Link>
                    ) : (
                        <div className="flex items-center gap-2 font-bold text-xl cursor-default select-none" aria-hidden>
                            <div className="w-8 h-8 bg-primary rounded-lg flex items-center justify-center">
                                <span className="text-primary-foreground text-sm font-bold">CG</span>
                            </div>
                            <span>CryptoGuard</span>
                        </div>
                    )}

                    <div className="flex items-center gap-6">
                        {!loading && (
                            <>
                                {user ? (
                                    <>
                                        <Link href="/dashboard" className="text-sm font-medium hover:text-primary transition-colors">
                                            Dashboard
                                        </Link>

                                        <div className="flex items-center gap-4">
                                            <span className="text-sm text-muted-foreground">{user.username}</span>

                                            {/* Visible logout button: explicit text color + min width */}
                                            <button
                                                onClick={handleLogout}
                                                aria-label="Logout"
                                                title="Logout"
                                                className="px-3 py-1.5 rounded-lg bg-destructive text-white font-medium hover:opacity-90 transition-opacity flex items-center gap-2 min-w-[88px] justify-center"
                                            >
                                                <LogOut className="w-4 h-4 text-white" />
                                                <span className="text-sm">Logout</span>
                                            </button>
                                        </div>
                                    </>
                                ) : (
                                    <>
                                        <Link href="/login" className="text-sm font-medium hover:text-primary transition-colors">
                                            Login
                                        </Link>
                                        <Link
                                            href="/register"
                                            className="px-4 py-2 text-sm font-medium rounded-lg bg-primary text-primary-foreground hover:opacity-90 transition-opacity"
                                        >
                                            Sign Up
                                        </Link>
                                    </>
                                )}
                            </>
                        )}
                    </div>
                </div>
            </div>
        </nav>
    )
}
