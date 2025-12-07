"use client"

import { ArrowUp, ArrowDown } from "lucide-react"
import { Card, CardContent } from "@/components/ui/card"

interface Currency {
  id: string
  name: string
  symbol: string
  price: string
  score: number
  trend: "up" | "down"
}

interface CurrencyCardProps {
  currency: Currency
}

export function CurrencyCard({ currency }: CurrencyCardProps) {
  const scoreColor = currency.score >= 80 ? "text-green-500" : currency.score >= 60 ? "text-yellow-500" : "text-red-500"
  const scoreBg = currency.score >= 80 ? "bg-green-500/10" : currency.score >= 60 ? "bg-yellow-500/10" : "bg-red-500/10"

  return (
    <Card className="hover:shadow-lg transition-shadow cursor-pointer h-full">
      <CardContent className="p-6">
        <div className="flex items-start justify-between mb-4">
          <div>
            <h3 className="text-lg font-semibold">{currency.name}</h3>
            <p className="text-sm text-muted-foreground">{currency.symbol}</p>
          </div>
          {currency.trend === "up" ? (
            <ArrowUp className="w-5 h-5 text-green-500" />
          ) : (
            <ArrowDown className="w-5 h-5 text-red-500" />
          )}
        </div>

        <div className="space-y-4">
          <div>
            <p className="text-2xl font-bold">{currency.price}</p>
          </div>

          <div className={`p-3 rounded-lg ${scoreBg}`}>
            <div className="flex items-center justify-between mb-1">
              <span className="text-sm font-medium">Safety Score</span>
              <span className={`text-lg font-bold ${scoreColor}`}>{currency.score}</span>
            </div>
            <div className="w-full bg-background rounded-full h-2">
              <div
                className={`h-2 rounded-full ${currency.score >= 80 ? "bg-green-500" : currency.score >= 60 ? "bg-yellow-500" : "bg-red-500"}`}
                style={{ width: `${currency.score}%` }}
              />
            </div>
          </div>

          <button className="w-full py-2 border border-primary text-primary rounded-lg font-semibold hover:bg-primary/10 transition-colors">
            View Analysis
          </button>
        </div>
      </CardContent>
    </Card>
  )
}
