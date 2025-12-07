"use client"

import { useState } from "react"
import { useRouter } from "next/navigation"
import { Search } from "lucide-react"

export function SearchBar() {
  const [query, setQuery] = useState("")
  const router = useRouter()

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    const trimmed = query.trim()
    if (!trimmed) return

    // 🔥 Go to /currency/[id]
    router.push(`/currency/${encodeURIComponent(trimmed)}`)
  }

  return (
    <form onSubmit={handleSubmit} className="w-full">
      <div className="relative">
        <input
          type="text"
          placeholder="Search cryptocurrencies by name or symbol (e.g., Bitcoin, BTC)"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          className="w-full px-6 py-4 pl-12 border border-input rounded-lg focus:outline-none focus:ring-2 focus:ring-primary/50 bg-card"
        />
        <Search className="absolute left-4 top-1/2 -translate-y-1/2 w-5 h-5 text-muted-foreground" />
        <button
          type="submit"
          className="absolute right-2 top-1/2 -translate-y-1/2 px-6 py-2 bg-primary text-primary-foreground rounded-lg font-semibold hover:opacity-90 transition-opacity"
        >
          Analyze
        </button>
      </div>
    </form>
  )
}
