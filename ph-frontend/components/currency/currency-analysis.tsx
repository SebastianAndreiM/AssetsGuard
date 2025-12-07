"use client"

import { useEffect, useState } from "react"
import { useRouter, useParams } from "next/navigation"
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card"
import { AlertCircle, CheckCircle2, Activity, Shield } from "lucide-react"
import Link from "next/link"

type FundamentalSection = {
  awarded: number
  reasons: string[]
}

type ForensicSection = {
  penalty: number
  signals: string[]
}

type ScoreBreakdown = {
  total_score: number
  forensic_penalties: number
  formula: string
  fundamental: {
    team_and_history: FundamentalSection
    technology_and_audit: FundamentalSection
    tokenomics_and_utility: FundamentalSection
  }
  forensic: {
    manipulation: ForensicSection
    contract_anomalies: ForensicSection
    pump_and_dump: ForensicSection
    lp_unlock_risk: ForensicSection
    ownership_risk: ForensicSection
  }
}

type ApiResponse = {
  project_name: string
  is_valid_asset?: boolean
  final_score?: number
  verdict?: string
  score_breakdown?: ScoreBreakdown
  fundamental_summary?: string[]
  forensic_summary?: string[]
  error?: string
}

export function CurrencyAnalysis() {
  const router = useRouter()
  const params = useParams()
  const currencyId = ((params?.id as string) || "").trim()

  const [user, setUser] = useState<{ email: string } | null>(null)
  const [data, setData] = useState<ApiResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    const storedUser = localStorage.getItem("user")
    if (!storedUser) {
      router.push("/login")
      return
    }
    setUser(JSON.parse(storedUser))
  }, [router])

  useEffect(() => {
    if (!user) return
    if (!currencyId) return

    const fetchData = async () => {
      try {
        setLoading(true)
        setError(null)

        console.log("Calling /api/analyze with keyword:", currencyId)

        const res = await fetch(`/api/analyze?keyword=${encodeURIComponent(currencyId)}`)
        if (!res.ok) {
          const text = await res.text()
          throw new Error(text || "Failed to fetch analysis")
        }

        const json: ApiResponse = await res.json()
        setData(json)
      } catch (err: any) {
        setError(err.message || "Unknown error")
      } finally {
        setLoading(false)
      }
    }

    fetchData()
  }, [user, currencyId])

  if (!user) return null

  if (!currencyId) {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center">
        <Card className="max-w-md">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-red-500">
              <AlertCircle className="w-5 h-5" />
              Invalid URL
            </CardTitle>
          </CardHeader>
          <CardContent>
            <p className="mb-4 text-muted-foreground">
              No asset identifier was provided in the URL. Please search for a currency again.
            </p>
            <Link href="/dashboard" className="text-primary hover:underline">
              ← Back to Dashboard
            </Link>
          </CardContent>
        </Card>
      </div>
    )
  }

  if (loading) {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center">
        <p className="text-muted-foreground">Running on-chain &amp; forensic analysis for "{currencyId}"...</p>
      </div>
    )
  }

  if (error) {
    return (
      <div className="min-h-screen bg-background flex items-center justify-center">
        <Card className="max-w-md">
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-red-500">
              <AlertCircle className="w-5 h-5" />
              Error
            </CardTitle>
          </CardHeader>
          <CardContent>
            <p className="mb-4 text-muted-foreground">{error}</p>
            <Link href="/dashboard" className="text-primary hover:underline">
              ← Back to Dashboard
            </Link>
          </CardContent>
        </Card>
      </div>
    )
  }

  if (!data) return null

  // If the script says it’s not a valid asset
  if (data.is_valid_asset === false) {
    return (
      <div className="min-h-screen bg-background py-12">
        <div className="max-w-3xl mx-auto px-4">
          <Link href="/dashboard" className="text-primary hover:underline mb-6 inline-block">
            ← Back to Dashboard
          </Link>

          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2 text-red-500">
                <AlertCircle className="w-5 h-5" />
                Invalid Asset Keyword
              </CardTitle>
            </CardHeader>
            <CardContent>
              <p className="mb-2">
                The keyword <strong>{currencyId}</strong> does not appear to be a valid cryptocurrency, stock, ETF, or
                other investable asset.
              </p>
              <p className="text-sm text-muted-foreground mb-4">
                Try searching for a ticker or project name like <strong>BTC</strong>, <strong>ETH</strong>,{" "}
                <strong>SOL</strong>, <strong>NVDA</strong>, etc.
              </p>
              {data.error && <p className="text-xs text-muted-foreground">Engine response: {data.error}</p>}
            </CardContent>
          </Card>
        </div>
      </div>
    )
  }

  const finalScore = data.final_score ?? 0
  const verdict = data.verdict ?? "Unknown"
  const breakdown = data.score_breakdown

  const getRiskColor = (score: number) => {
    if (score >= 80) return "text-green-500"
    if (score >= 60) return "text-yellow-500"
    return "text-red-500"
  }

  const getRiskBg = (score: number) => {
    if (score >= 80) return "bg-green-500/10"
    if (score >= 60) return "bg-yellow-500/10"
    return "bg-red-500/10"
  }

  const getVerdictLabel = (v: string) => {
    return v.replace("/", " / ")
  }

  const description =
    data.fundamental_summary?.[0] ||
    "No textual summary was provided by the engine. This asset was evaluated using on-chain, fundamental, and forensic signals."

  const fundamentalSections = breakdown?.fundamental
  const forensicSections = breakdown?.forensic

  return (
    <div className="min-h-screen bg-background py-12">
      <div className="max-w-6xl mx-auto px-4">
        <Link href="/dashboard" className="text-primary hover:underline mb-6 inline-block">
          ← Back to Dashboard
        </Link>

        {/* Header */}
        <div className="mb-8">
          <div className="flex items-start justify-between mb-4">
            <div>
              <h1 className="text-4xl font-bold mb-2">{data.project_name || currencyId}</h1>
              <p className="text-lg text-muted-foreground">Rugpull &amp; forensic risk assessment</p>
            </div>
            <div className="text-right">
              <p className="text-3xl font-bold mb-2">
                {finalScore}
                <span className="text-2xl text-muted-foreground">/100</span>
              </p>
              <p className="text-muted-foreground">Final Risk Score</p>
            </div>
          </div>
          <p className="text-lg text-muted-foreground">{description}</p>
        </div>

        {/* Score Cards */}
        <div className="grid md:grid-cols-2 gap-6 mb-8">
          <Card className={getRiskBg(finalScore)}>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <Shield className="w-5 h-5" />
                Safety Score
              </CardTitle>
            </CardHeader>
            <CardContent>
              <div className="text-5xl font-bold mb-2">
                <span className={getRiskColor(finalScore)}>{finalScore}</span>
                <span className="text-2xl text-muted-foreground">/100</span>
              </div>
              <div className="w-full bg-background rounded-full h-3">
                <div
                  className={`h-3 rounded-full ${finalScore >= 80 ? "bg-green-500" : finalScore >= 60 ? "bg-yellow-500" : "bg-red-500"
                    }`}
                  style={{ width: `${finalScore}%` }}
                />
              </div>
              {breakdown && (
                <p className="mt-3 text-sm text-muted-foreground">
                  Fundamental score: <strong>{breakdown.total_score}</strong> • Forensic penalties:{" "}
                  <strong>{breakdown.forensic_penalties}</strong> • Formula:{" "}
                  <span className="font-mono">{breakdown.formula}</span>
                </p>
              )}
            </CardContent>
          </Card>

          <Card>
            <CardHeader>
              <CardTitle className="flex items-center gap-2">
                <AlertCircle className="w-5 h-5" />
                Overall Risk Level
              </CardTitle>
            </CardHeader>
            <CardContent>
              <p className={`text-3xl font-bold mb-4 ${getRiskColor(finalScore)}`}>{getVerdictLabel(verdict)}</p>
              <p className="text-muted-foreground">
                This verdict is derived from fundamental strength, forensic penalties, rugpull probability and pattern
                similarities with historical scams.
              </p>
            </CardContent>
          </Card>
        </div>

        {/* Detailed Analysis */}
        <Card className="mb-8">
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <Activity className="w-5 h-5" />
              Detailed Security Analysis
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="space-y-8">
              {/* Fundamental Analysis */}
              {fundamentalSections && (
                <div>
                  <h2 className="text-xl font-semibold mb-4">Fundamental Analysis</h2>
                  <div className="space-y-6">
                    {Object.entries(fundamentalSections).map(([key, item]) => (
                      <div key={key} className="border-b border-border pb-6 last:border-0">
                        <div className="flex items-start justify-between mb-3">
                          <h3 className="text-lg font-semibold">
                            {key.replace(/_/g, " ").replace(/\b\w/g, (c) => c.toUpperCase())}
                          </h3>
                          <div className="text-right">
                            <p className={`text-2xl font-bold ${getRiskColor(item.awarded)}`}>{item.awarded}</p>
                            <p className="text-sm text-muted-foreground">Score</p>
                          </div>
                        </div>
                        {item.reasons?.length > 0 && (
                          <ul className="text-muted-foreground list-disc list-inside space-y-1">
                            {item.reasons.map((r, idx) => (
                              <li key={idx}>{r}</li>
                            ))}
                          </ul>
                        )}
                        <div className="w-full bg-background rounded-full h-2 mt-3">
                          <div
                            className={`h-2 rounded-full ${item.awarded >= 80 ? "bg-green-500" : item.awarded >= 60 ? "bg-yellow-500" : "bg-red-500"
                              }`}
                            style={{ width: `${Math.min(Math.max(item.awarded, 0), 100)}%` }}
                          />
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Forensic Analysis */}
              {forensicSections && (
                <div>
                  <h2 className="text-xl font-semibold mb-4">Forensic Risk Analysis</h2>
                  <div className="space-y-6">
                    {Object.entries(forensicSections).map(([key, item]) => {
                      const penalty = item.penalty ?? 0
                      const riskScore = Math.min(Math.max(Math.abs(penalty), 0), 100)

                      return (
                        <div key={key} className="border-b border-border pb-6 last:border-0">
                          <div className="flex items-start justify-between mb-3">
                            <h3 className="text-lg font-semibold">
                              {key.replace(/_/g, " ").replace(/\b\w/g, (c) => c.toUpperCase())}
                            </h3>
                            <div className="text-right">
                              <p className={`text-2xl font-bold ${getRiskColor(100 - riskScore)}`}>
                                -{penalty || 0}
                              </p>
                              <p className="text-sm text-muted-foreground">Forensic penalty</p>
                            </div>
                          </div>
                          {item.signals?.length > 0 && (
                            <ul className="text-muted-foreground list-disc list-inside space-y-1">
                              {item.signals.map((s, idx) => (
                                <li key={idx}>{s}</li>
                              ))}
                            </ul>
                          )}
                          <div className="w-full bg-background rounded-full h-2 mt-3">
                            <div
                              className={`h-2 rounded-full ${riskScore <= 20
                                ? "bg-green-500"
                                : riskScore <= 50
                                  ? "bg-yellow-500"
                                  : "bg-red-500"
                                }`}
                              style={{ width: `${riskScore}%` }}
                            />
                          </div>
                        </div>
                      )
                    })}
                  </div>
                </div>
              )}
            </div>
          </CardContent>
        </Card>

        {/* Recommendation */}
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2">
              <CheckCircle2 className="w-5 h-5 text-green-500" />
              Investment Recommendation
            </CardTitle>
          </CardHeader>
          <CardContent>
            <div className="space-y-4">
              <p className="text-lg">
                Based on our CryptoGuard V3 engine, <strong>{data.project_name || currencyId}</strong> currently shows a
                <strong className={` ${getRiskColor(finalScore)}`}> {verdict?.toLowerCase()}</strong> risk profile.
              </p>

              {data.fundamental_summary && data.fundamental_summary.length > 0 && (
                <>
                  <h3 className="font-semibold">Fundamental Highlights</h3>
                  <ul className="space-y-2 list-disc list-inside">
                    {data.fundamental_summary.map((item, idx) => (
                      <li key={idx}>{item}</li>
                    ))}
                  </ul>
                </>
              )}

              {data.forensic_summary && data.forensic_summary.length > 0 && (
                <>
                  <h3 className="font-semibold mt-4">Forensic &amp; Risk Notes</h3>
                  <ul className="space-y-2 list-disc list-inside">
                    {data.forensic_summary.map((item, idx) => (
                      <li key={idx}>{item}</li>
                    ))}
                  </ul>
                </>
              )}

              <p className="text-muted-foreground text-sm pt-4 border-t border-border">
                This analysis is generated by an AI-based forensic engine and is for educational purposes only. It
                should not be considered financial advice. Always conduct your own due diligence and consult a licensed
                professional before making investment decisions.
              </p>
            </div>
          </CardContent>
        </Card>
      </div>
    </div>
  )
}
