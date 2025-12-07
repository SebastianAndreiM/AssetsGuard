"use client"

import { useEffect, useState } from "react"
import Link from "next/link"
import { SearchBar } from "@/components/dashboard/search-bar"
import { CurrencyCard } from "@/components/dashboard/currency-card"
import { TrendingUp } from "lucide-react"
import { useAuth } from "@/hooks/useAuth"

const mockCurrencies = [
  { id: "btc", name: "Bitcoin", symbol: "BTC", price: "$43,250", score: 95, trend: "up" },
  { id: "eth", name: "Ethereum", symbol: "ETH", price: "$2,340", score: 92, trend: "up" },
  { id: "bnb", name: "Binance Coin", symbol: "BNB", price: "$610", score: 88, trend: "down" },
  { id: "sol", name: "Solana", symbol: "SOL", price: "$189", score: 85, trend: "up" },
  { id: "xrp", name: "Ripple", symbol: "XRP", price: "$2.15", score: 78, trend: "up" },
]

export function Dashboard() {
  const { user } = useAuth()
  const [searchResults, setSearchResults] = useState<typeof mockCurrencies>([])
  const [searchHistory, setSearchHistory] = useState<typeof mockCurrencies>([])
  const [hasSearched, setHasSearched] = useState(false)

  // Load search history once on mount (unrelated to auth)
  useEffect(() => {
    const history = typeof window !== "undefined" ? localStorage.getItem("searchHistory") : null
    if (history) {
      try {
        setSearchHistory(JSON.parse(history))
      } catch {
        // ignore parse errors
      }
    }
  }, [])

  const handleSearch = (query: string) => {
    const results = mockCurrencies.filter(
      (c) => c.name.toLowerCase().includes(query.toLowerCase()) || c.symbol.toLowerCase().includes(query.toLowerCase()),
    )
    setSearchResults(results)
    setHasSearched(true)

    // Add to search history
    const newHistory = results.filter((r) => !searchHistory.find((h) => h.id === r.id))
    const updatedHistory = [...newHistory, ...searchHistory].slice(0, 10)
    setSearchHistory(updatedHistory)
    localStorage.setItem("searchHistory", JSON.stringify(updatedHistory))
  }

  if (!user) return null

  return (
    <div className="min-h-screen bg-background">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        <div className="mb-8">
          <h1 className="text-3xl font-bold mb-2">Cryptocurrency Analysis</h1>
          <p className="text-sm text-muted-foreground">Signed in as {user.username}</p>
          <p className="text-muted-foreground">
            Search and analyze cryptocurrencies for safety and investment potential
          </p>
        </div>

        <SearchBar onSearch={handleSearch} />

        {/* Search Results */}
        {hasSearched && searchResults.length > 0 && (
          <div className="mt-12">
            <h2 className="text-2xl font-bold mb-6">Search Results</h2>
            <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-6">
              {searchResults.map((currency) => (
                <Link key={currency.id} href={`/currency/${currency.id}`}>
                  <CurrencyCard currency={currency} />
                </Link>
              ))}
            </div>
          </div>
        )}

        {/* Search History */}
        {searchHistory.length > 0 && (
          <div className="mt-12">
            <h2 className="text-2xl font-bold mb-6">Recently Viewed</h2>
            <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-6">
              {searchHistory.map((currency) => (
                <Link key={currency.id} href={`/currency/${currency.id}`}>
                  <CurrencyCard currency={currency} />
                </Link>
              ))}
            </div>
          </div>
        )}

        {/* Trending if no search */}
        {!hasSearched && searchHistory.length === 0 && (
          <div className="mt-12">
            <h2 className="text-2xl font-bold mb-6 flex items-center gap-2">
              <TrendingUp className="w-6 h-6" />
              Trending Cryptocurrencies
            </h2>
            <div className="grid md:grid-cols-2 lg:grid-cols-3 gap-6">
              {mockCurrencies.slice(0, 6).map((currency) => (
                <Link key={currency.id} href={`/currency/${currency.id}`}>
                  <CurrencyCard currency={currency} />
                </Link>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
