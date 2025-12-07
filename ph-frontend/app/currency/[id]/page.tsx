import { CurrencyAnalysis } from "@/components/currency/currency-analysis"

interface Props {
  params: Promise<{ id: string }>
}

export default function CurrencyPage() {
  // No params handled here, let the component read from URL
  return <CurrencyAnalysis />
}