// Types et appel de l'API Vigie (voir docs/api/openapi.yaml).

export type Verdict = "SAFE" | "SUSPICIOUS" | "DANGEROUS";
export type Severity = "INFO" | "WARNING" | "DANGER";

export interface Reason {
  code: string;
  severity: Severity;
  points: number;
  message: string;
}

export interface Analysis {
  id: string;
  status: "PENDING" | "PARTIAL" | "COMPLETE";
  verdict: Verdict;
  score: number;
  reasons: Reason[];
  createdAt: string;
}

export const VERDICT_LABEL: Record<Verdict, string> = {
  SAFE: "Fiable",
  SUSPICIOUS: "Douteux",
  DANGEROUS: "Dangereux",
};

export const VERDICT_ADVICE: Record<Verdict, string[]> = {
  SAFE: ["Rien d'anormal détecté. Restez attentif si le message vous presse ou demande un paiement."],
  SUSPICIOUS: [
    "Ne cliquez pas si vous n'attendiez pas ce message.",
    "Allez sur le site en tapant son adresse vous-même.",
  ],
  DANGEROUS: [
    "Ne cliquez pas, ne saisissez aucun mot de passe ni code bancaire.",
    "Supprimez le message ou signalez-le comme hameçonnage.",
    "Vous avez déjà payé ? Appelez votre banque.",
  ],
};

export class AnalysisError extends Error {}

export async function analyzeUrl(url: string): Promise<Analysis> {
  let response: Response;
  try {
    response = await fetch("/api/v1/analyses/url", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ url }),
    });
  } catch {
    throw new AnalysisError("Le service d'analyse est injoignable. Réessayez dans un instant.");
  }
  if (!response.ok) {
    // L'API renvoie un ProblemDetail (RFC 9457) avec un message en français dans « detail ».
    const problem = (await response.json().catch(() => null)) as { detail?: string } | null;
    throw new AnalysisError(problem?.detail ?? `Erreur ${response.status} pendant l'analyse.`);
  }
  return (await response.json()) as Analysis;
}
