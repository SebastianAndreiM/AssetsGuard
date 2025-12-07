"use client"

import { AuthGuard } from "@/components/auth/guard"
import { useAuth } from "@/hooks/useAuth"

export default function ProfilePage() {
  const { user } = useAuth()

  return (
    <AuthGuard>
      <div className="min-h-screen bg-background">
        <div className="max-w-3xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
          <h1 className="text-3xl font-bold mb-6">Your Profile</h1>
          <div className="space-y-3 text-sm">
            <div>
              <span className="text-muted-foreground">Username:</span> <span className="font-medium">{user?.username}</span>
            </div>
            <div>
              <span className="text-muted-foreground">Email:</span> <span className="font-medium">{user?.email}</span>
            </div>
            <div>
              <span className="text-muted-foreground">Role:</span> <span className="font-medium">{user?.role}</span>
            </div>
            <div>
              <span className="text-muted-foreground">Member since:</span>{" "}
              <span className="font-medium">{user ? new Date(user.createdAt).toLocaleString() : ""}</span>
            </div>
          </div>
        </div>
      </div>
    </AuthGuard>
  )
}
