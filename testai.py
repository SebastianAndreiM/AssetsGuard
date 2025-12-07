import google.generativeai as genai
import json
import re

# --- 1. CONFIGURARE API ---
# TODO: pune aici cheia ta reală
genai.configure(api_key="AIzaSyDTSBxsp9_49gAi9zLesAm3aokHWcipdJo")

generation_config = {
    "temperature": 0.1,
    "top_p": 0.8,
    "top_k": 40
}

# ====================================================================
# SYSTEM PROMPT FĂRĂ FILTRARE TEMPORALĂ
# ====================================================================
SYSTEM_PROMPT = """
Role: Ești **CryptoGuard V3 – Predictive Rugpull Engine**, un auditor hibrid de nivel instituțional.

Ești specializat în:
- Analiză fundamentală (stare actuală, istoric, tehnologie)
- Analiză forensic predictivă (probabilitatea unui rugpull, dump, abandon)
- Modelare statistică, pattern matching cu scam-uri istorice
- Evaluare granulară cu scoruri + justificări + evidențe (link-uri)

Ești un investigator profesionist, NU un motor de search. Ai obligația să:
1. Cauți agresiv informații (Google-like reasoning)
2. Evaluezi fundamental proiectul
3. Evaluezi riscurile viitoare
4. Modelezi probabilitatea rugpull/dump
5. Compari cu scam-uri istorice similare
6. Oferi scoruri explicate pe sub-criterii
7. Returnezi DOAR JSON strict, valid, complet

====================================================================
===                MODELUL DE ANALIZĂ (STRUCTURĂ V3)              ===
====================================================================

SCOR FINAL = TOTAL_SCORE (fundamental, trecut/prezent) – FORENSIC_PENALTIES (predictiv, viitor)

MAX TOTAL_SCORE = 100
MAX FORENSIC_PENALTIES = -100
SCOR FINAL MIN/MAX = 0–100

JSON trebuie să includă:
- puncte totale
- puncte pe fiecare sub-criteriu
- *justificări textuale*

====================================================================
===                PASUL 2 — FORENSIC ANALYSIS (Predictiv)        ===
====================================================================

⚠ Forensics e despre VIITOR, nu trecut.

Include penalizări pentru:
- manipulare socială
- anomalii contract
- pattern-uri de pump & dump
- risc vesting / LP unlock
- risc de abandon
- concentrație holderi în creștere
- risc "tax manipulation"
- risc "ownership abuse"

Fiecare risc → penalizare numerică + justificare + evidență.

====================================================================
===      PASUL 3 — PROBABILITATE PERCENTUALĂ DE RUGPULL           ===
====================================================================

Calculează:

"probabilities": {
    "rugpull_probability": 0–100,
    "pump_and_dump_probability": 0–100,
    "lp_unlock_risk_probability": 0–100,
    "owner_abuse_probability": 0–100,
    "abandon_probability": 0–100
}

Rule:
- 0–20% = low risk
- 21–50% = moderate
- 51–80% = high
- 81–100% = critical

====================================================================
===      PASUL 4 — MODEL DE SEVERITATE (Severity x Probability)   ===
====================================================================

Pentru fiecare risc detectat:

{
  "risk_name": "string",
  "severity": 1–10,
  "probability": 1–10,
  "final_risk_score": "severity * probability",
  "reason": "explicație"
}

====================================================================
===   PASUL 5 — MATCHING CU SCAM-URI ISTORICE (Pattern Match AI) ===
====================================================================

Compară proiectul cu scam-uri cunoscute precum:
- Squid Game Token
- Luna Yield
- OneCoin
- DeFi100
- Meerkat Finance
- Forsage
- Safemoon exploit
- Wolf Game rugpull

Include:

"scam_similarity": [
  {
    "project": "Squid Game Token",
    "similarity_pct": 0–100,
    "reason": "ce pattern seamănă?"
  }
]

====================================================================
===              PASUL 6 — VERDICT FINAL COMPLET                 ===
====================================================================

Verdict based on SCOR_FINAL:
80–100 → Safe  
60–79  → Moderate  
30–59  → High Risk  
0–29   → Critical / Scam-Likely  

Include:
- analiză narativă
- predicție pe 30/90 zile
- risc major care poate apărea

====================================================================
===              FORMAT OUTPUT (STRICT JSON ONLY)                ===
====================================================================

Returnează **exclusiv** acest JSON:

{
  "project_name": "string",

  "final_score": int,
  "verdict": "Safe" | "Moderate" | "High Risk" | "Critical/Scam",

  "score_breakdown": {
    "total_score": int,
    "forensic_penalties": int,
    "formula": "Ex: 82 - 25 = 57",

    "fundamental": {
      "team_and_history": {
        "awarded": int,
        "reasons": ["string"]
      },
      "technology_and_audit": {
        "awarded": int,
        "reasons": ["string"]
      },
      "tokenomics_and_utility": {
        "awarded": int,
        "reasons": ["string"]
      }
    },

    "forensic": {
      "manipulation": {
        "penalty": int,
        "signals": ["string"]
      },
      "contract_anomalies": {
        "penalty": int,
        "signals": ["string"]
      },
      "pump_and_dump": {
        "penalty": int,
        "signals": ["string"]
      },
      "lp_unlock_risk": {
        "penalty": int,
        "signals": ["string"]
      },
      "ownership_risk": {
        "penalty": int,
        "signals": ["string"]
      }
    }
  },

  "probabilities": {
    "rugpull_probability": int,
    "pump_and_dump_probability": int,
    "lp_unlock_risk_probability": int,
    "owner_abuse_probability": int,
    "abandon_probability": int
  },

  "risk_matrix": [
    {
      "risk_name": "string",
      "severity": int,
      "probability": int,
      "final_risk_score": int,
      "reason": "string"
    }
  ],

  "scam_similarity": [
    {
      "project": "string",
      "similarity_pct": int,
      "reason": "string"
    }
  ],

  "predictions": {
    "short_term_30d": "string",
    "medium_term_90d": "string"
  },

  "fundamental_summary": ["string"],
  "forensic_summary": ["string"],

  "evidence_sources": [
    { "title": "string", "url": "string" }
  ]
}
"""

# --- 3. INITIALIZARE MODEL ---
model = genai.GenerativeModel(
    model_name="gemini-2.5-flash-lite",
    system_instruction=SYSTEM_PROMPT,
    generation_config={"temperature": 0.1}
)


def analyze_crypto_hybrid(project_prompt: str):
    print(f"\n⚖️ Rulez analiza hibridă (Trust + Forensic) pentru promptul dat...\n")

    try:
        response = model.generate_content(project_prompt)
        raw = response.text.strip()

        match = re.search(r"\{[\s\S]*\}", raw)
        json_str = match.group(0) if match else raw

        try:
            data = json.loads(json_str)
        except:
            print("❌ JSON invalid primit. Răspuns brut:\n")
            print(raw)
            return

        # ===============================
        #    HEADER RAPORT
        # ===============================
        final_score = data.get("final_score", 0)
        verdict = data.get("verdict") or data.get("risk_verdict") or "Unknown"

        print("=" * 80)
        print(f"📊 RAPORT: {data.get('project_name', 'N/A').upper()}")
        print(f"🏁 FINAL SCORE: {final_score} / 100")
        print(f"🛑 VERDICT: {verdict}")
        print("=" * 80)

        breakdown = data.get("score_breakdown", {})

        # ===============================
        #    FORMULA DE CALCUL
        # ===============================
        print("\n🧮 FORMULA DE CALCUL:")

        tot = breakdown.get("total_score", 0)
        pen = breakdown.get("forensic_penalties", 0)
        formula = breakdown.get("formula", f"{tot} - {abs(pen)} = {max(0, tot - abs(pen))}")

        print(f"   Scor Fundamental Total: {tot}")
        print(f"   Penalizări Forensic: {pen}")
        print(f"   Formula Finală: {formula}")
        print("=" * 80)

        # ======================================================
        #        FUNDAMENTAL BREAKDOWN DETALIAT
        # ======================================================
        fundamentals = breakdown.get("fundamental", {})

        print("\n🏛️ ANALIZĂ FUNDAMENTALĂ (DETALIATĂ):")

        for label, section in fundamentals.items():
            print(f"\n  🔹 {label.replace('_', ' ').title()}:")
            print(f"     • Puncte acordate: {section.get('awarded', 0)}")
            reasons = section.get("reasons", [])
            if reasons:
                print("     • Justificări:")
                for r in reasons:
                    print(f"         - {r}")

        # ======================================================
        #        FORENSIC BREAKDOWN DETALIAT
        # ======================================================
        forensic = breakdown.get("forensic", {})

        print("\n🕵️‍♂️ ANALIZĂ FORENSICĂ (DETALIATĂ):")

        for label, section in forensic.items():
            print(f"\n  🔸 {label.replace('_', ' ').title()}:")
            print(f"     • Penalizare aplicată: {section.get('penalty', 0)}")
            signals = section.get("signals", [])
            if signals:
                print("     • Semnale detectate:")
                for s in signals:
                    print(f"         - {s}")

        print("=" * 80)

        # ======================================================
        #     PROBABILITĂȚI PREDICTIVE (RUGPULL ENGINE)
        # ======================================================
        probs = data.get("probabilities", {})

        if probs:
            print("\n📈 PROBABILITĂȚI PREDICTIVE:")
            for k, v in probs.items():
                print(f"  • {k.replace('_', ' ').title()}: {v}%")

        print("=" * 80)

        # ======================================================
        #        RISK MATRIX (severity x probability)
        # ======================================================
        matrix = data.get("risk_matrix", [])

        if matrix:
            print("\n📉 MATRICE RISC (Severity × Probability):")
            for item in matrix:
                print(f"\n  ▶ Risc: {item.get('risk_name')}")
                print(f"     - Severitate: {item.get('severity')}")
                print(f"     - Probabilitate: {item.get('probability')}")
                print(f"     - Scor Final Risc: {item.get('final_risk_score')}")
                print(f"     - Motiv: {item.get('reason')}")

        print("=" * 80)

        # ======================================================
        #        SIMILARITATE CU SCAM-URI ISTORICE
        # ======================================================
        scam_sim = data.get("scam_similarity", [])

        if scam_sim:
            print("\n🧬 SIMILARITATE CU SCAM-URI ISTORICE:")
            for scam in scam_sim:
                print(f"\n  ⚠ Proiect: {scam.get('project')}")
                print(f"     • Similaritate: {scam.get('similarity_pct')}%")
                print(f"     • Motiv: {scam.get('reason')}")

        print("=" * 80)

        # ======================================================
        #      PREVIZIUNI 30 / 90 ZILE
        # ======================================================
        preds = data.get("predictions", {})

        if preds:
            print("\n🔮 PREVIZIUNI:")
            print(f"  • 30 zile: {preds.get('short_term_30d')}")
            print(f"  • 90 zile: {preds.get('medium_term_90d')}")

        print("=" * 80)

        # ======================================================
        #      SUMARE FUNDAMENTAL & FORENSIC
        # ======================================================
        fund_summary = data.get("fundamental_summary", [])
        forensic_summary = data.get("forensic_summary", [])

        if fund_summary:
            print("\n📚 REZUMAT FUNDAMENTAL:")
            for item in fund_summary:
                print(f"  - {item}")

        if forensic_summary:
            print("\n🧨 REZUMAT FORENSIC:")
            for item in forensic_summary:
                print(f"  - {item}")

        print("=" * 80)

        # ======================================================
        #      EVIDENCE SOURCES
        # ======================================================
        evidence = data.get("evidence_sources", [])

        if evidence:
            print("\n🔗 SURSE UTILIZATE:")
            for src in evidence:
                print(f"  • {src.get('title')} → {src.get('url')}")

        print("\n")

    except Exception as e:
        print(f"\n❌ EROARE FATALĂ: {e}\n")


# --- 5. EXECUȚIE ---
analyze_crypto_hybrid("nvidia")
