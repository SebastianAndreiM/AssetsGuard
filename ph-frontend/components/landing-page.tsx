"use client"

import Link from "next/link"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { CheckCircle2 } from "lucide-react"

const plans = [
  {
    name: "Starter",
    price: "$29",
    period: "/month",
    description: "Perfect for casual investors",
    features: [
      "Up to 10 currency analyses per month",
      "Basic safety scoring",
      "Rug pull risk assessment",
      "Search history (30 days)",
      "Email support",
    ],
    highlighted: false,
  },
  {
    name: "Professional",
    price: "$79",
    period: "/month",
    description: "For active traders and analysts",
    features: [
      "Unlimited currency analyses",
      "Advanced safety scoring with AI insights",
      "Detailed rug pull analysis",
      "Search history (1 year)",
      "Real-time alerts",
      "Priority email support",
      "Portfolio monitoring (up to 50 tokens)",
    ],
    highlighted: true,
  },
  {
    name: "Enterprise",
    price: "Custom",
    period: "",
    description: "For professional teams",
    features: [
      "Everything in Professional",
      "API access",
      "Custom integrations",
      "Dedicated account manager",
      "Unlimited portfolio monitoring",
      "Phone & email support",
      "White-label options",
    ],
    highlighted: false,
  },
]

export function LandingPage() {
  return (
    <div className="min-h-screen bg-background">
      {/* Hero Section */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20 md:py-32">
        <div className="text-center max-w-3xl mx-auto">
          <h1 className="text-4xl md:text-6xl font-bold mb-6 text-balance">Invest Safely in Cryptocurrency</h1>
          <p className="text-xl text-muted-foreground mb-8 text-balance">
            CryptoGuard analyzes every token for security risks, rug pull probability, and investment viability. Make
            informed decisions with our advanced AI-powered analysis.
          </p>
          <div className="flex flex-col sm:flex-row gap-4 justify-center">
            <Link
              href="/register"
              className="px-8 py-3 bg-primary text-primary-foreground rounded-lg font-semibold hover:opacity-90 transition-opacity"
            >
              Start Free Trial
            </Link>
            <button className="px-8 py-3 border border-border rounded-lg font-semibold hover:bg-card transition-colors">
              Learn More
            </button>
          </div>
        </div>

        {/* Stats Section */}
        <div className="grid md:grid-cols-3 gap-8 mt-20">
          <div className="text-center">
            <div className="text-4xl font-bold mb-2">50K+</div>
            <div className="text-muted-foreground">Cryptocurrencies Analyzed</div>
          </div>
          <div className="text-center">
            <div className="text-4xl font-bold mb-2">98.5%</div>
            <div className="text-muted-foreground">Rug Pull Detection Accuracy</div>
          </div>
          <div className="text-center">
            <div className="text-4xl font-bold mb-2">5M+</div>
            <div className="text-muted-foreground">Analysis Reports Generated</div>
          </div>
        </div>
      </section>

      {/* Pricing Section */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20 border-t border-border">
        <div className="text-center mb-16">
          <h2 className="text-3xl md:text-4xl font-bold mb-4">Simple, Transparent Pricing</h2>
          <p className="text-lg text-muted-foreground max-w-2xl mx-auto">
            Choose the plan that fits your investment strategy
          </p>
        </div>

        <div className="grid md:grid-cols-3 gap-8">
          {plans.map((plan, index) => (
            <Card
              key={index}
              className={`relative ${plan.highlighted ? "border-primary" : ""} ${plan.highlighted ? "ring-2 ring-primary" : ""}`}
            >
              {plan.highlighted && (
                <div className="absolute -top-4 left-1/2 -translate-x-1/2">
                  <span className="bg-primary text-primary-foreground px-4 py-1 rounded-full text-sm font-semibold">
                    Most Popular
                  </span>
                </div>
              )}
              <CardHeader className="pt-8">
                <CardTitle className="text-2xl">{plan.name}</CardTitle>
                <CardDescription>{plan.description}</CardDescription>
              </CardHeader>
              <CardContent className="space-y-6">
                <div>
                  <span className="text-4xl font-bold">{plan.price}</span>
                  <span className="text-muted-foreground ml-2">{plan.period}</span>
                </div>

                <Link
                  href="/register"
                  className={`w-full py-2 rounded-lg font-semibold text-center block transition-opacity hover:opacity-90 ${
                    plan.highlighted ? "bg-primary text-primary-foreground" : "border border-border hover:bg-card"
                  }`}
                >
                  Get Started
                </Link>

                <ul className="space-y-3">
                  {plan.features.map((feature, idx) => (
                    <li key={idx} className="flex items-start gap-3">
                      <CheckCircle2 className="w-5 h-5 text-primary mt-0.5 flex-shrink-0" />
                      <span className="text-sm">{feature}</span>
                    </li>
                  ))}
                </ul>
              </CardContent>
            </Card>
          ))}
        </div>
      </section>

      {/* Features Section */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20 border-t border-border">
        <h2 className="text-3xl font-bold mb-12 text-center">Why Choose CryptoGuard?</h2>
        <div className="grid md:grid-cols-2 gap-12">
          <div>
            <h3 className="text-xl font-semibold mb-3">Safety Score</h3>
            <p className="text-muted-foreground">
              Our proprietary algorithm analyzes contract code, team history, liquidity, holder distribution, and more
              to generate a comprehensive safety score from 0-100.
            </p>
          </div>
          <div>
            <h3 className="text-xl font-semibold mb-3">Rug Pull Detection</h3>
            <p className="text-muted-foreground">
              Advanced machine learning models detect common rug pull patterns including liquidity removal, honeypot
              contracts, and suspicious token distributions.
            </p>
          </div>
          <div>
            <h3 className="text-xl font-semibold mb-3">Real-Time Monitoring</h3>
            <p className="text-muted-foreground">
              Get alerts when projects show warning signs or significant changes in metrics. Stay ahead of market
              movements with instant notifications.
            </p>
          </div>
          <div>
            <h3 className="text-xl font-semibold mb-3">Detailed Reporting</h3>
            <p className="text-muted-foreground">
              Access comprehensive reports explaining exactly why a token received its score, including specific risks
              and recommendations.
            </p>
          </div>
        </div>
      </section>

      {/* CTA Section */}
      <section className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20 border-t border-border">
        <div className="bg-primary/10 rounded-2xl p-12 text-center">
          <h2 className="text-3xl font-bold mb-4">Ready to Invest Smarter?</h2>
          <p className="text-lg text-muted-foreground mb-8 max-w-2xl mx-auto">
            Join thousands of investors who use CryptoGuard to make informed decisions and avoid costly mistakes.
          </p>
          <Link
            href="/register"
            className="inline-block px-8 py-3 bg-primary text-primary-foreground rounded-lg font-semibold hover:opacity-90 transition-opacity"
          >
            Start Your Free Trial
          </Link>
        </div>
      </section>

      {/* Footer */}
      <footer className="border-t border-border mt-20 py-12 bg-card">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div className="text-center text-muted-foreground text-sm">
            <p>&copy; 2025 CryptoGuard. All rights reserved. This is for educational purposes only.</p>
          </div>
        </div>
      </footer>
    </div>
  )
}
