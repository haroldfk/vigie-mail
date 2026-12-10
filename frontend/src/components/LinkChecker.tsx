"use client";

import { FormEvent, useState } from "react";
import { Analysis, AnalysisError, analyzeUrl } from "@/lib/analysis";
import { VerdictCard } from "./VerdictCard";
import styles from "./LinkChecker.module.css";

const EXAMPLES = ["https://www.laposte.fr/outils/suivre-vos-envois", "https://paypa1.com/login", "http://www.laposte.fr@198.51.100.7/suivi"];

export function LinkChecker() {
  const [url, setUrl] = useState("");
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [analysis, setAnalysis] = useState<Analysis | null>(null);

  async function check(value: string) {
    setLoading(true);
    setError(null);
    setAnalysis(null);
    try {
      setAnalysis(await analyzeUrl(value.trim()));
    } catch (e) {
      setError(e instanceof AnalysisError ? e.message : "Une erreur inattendue est survenue.");
    } finally {
      setLoading(false);
    }
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault();
    if (url.trim()) void check(url);
  }

  return (
    <div>
      <form className={styles.form} onSubmit={onSubmit}>
        <label htmlFor="url" className={styles.srOnly}>Lien à vérifier</label>
        <input
          id="url"
          className={styles.input}
          type="text"
          inputMode="url"
          autoComplete="off"
          spellCheck={false}
          placeholder="Collez un lien reçu par e-mail ou SMS"
          value={url}
          onChange={(e) => setUrl(e.target.value)}
        />
        <button className={styles.button} type="submit" disabled={loading || !url.trim()}>
          {loading ? "Analyse…" : "Vérifier"}
        </button>
      </form>

      <p className={styles.examples}>
        Essayer :{" "}
        {EXAMPLES.map((ex) => (
          <button key={ex} type="button" className={styles.example} onClick={() => { setUrl(ex); void check(ex); }}>
            {new URL(ex).host}
          </button>
        ))}
      </p>

      {error && <p role="alert" className={styles.error}>{error}</p>}
      {analysis && <VerdictCard analysis={analysis} />}
    </div>
  );
}
