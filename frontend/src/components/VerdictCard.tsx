import { Analysis, VERDICT_ADVICE, VERDICT_LABEL } from "@/lib/analysis";
import styles from "./VerdictCard.module.css";

const ICON = { SAFE: "✓", SUSPICIOUS: "!", DANGEROUS: "✕" } as const;
const REASON_ICON = { INFO: "i", WARNING: "!", DANGER: "✕" } as const;

/** Affiche un verdict comme le panneau Gmail : verdict, au plus 3 raisons, conseils. */
export function VerdictCard({ analysis }: { analysis: Analysis }) {
  const { verdict, score, reasons, status } = analysis;
  const shown = reasons.slice(0, 3);
  const hidden = reasons.length - shown.length;

  return (
    <section className={`${styles.card} ${styles[verdict]}`} aria-live="polite">
      <header className={styles.verdict}>
        <span className={styles.badge} aria-hidden="true">{ICON[verdict]}</span>
        <div>
          <h2 className={styles.label}>{VERDICT_LABEL[verdict]}</h2>
          <p className={styles.score}>
            Risque {score} / 100
            {status === "PARTIAL" && " · vérification partielle"}
          </p>
        </div>
      </header>

      <div className={styles.section}>
        <h3>Pourquoi</h3>
        {shown.length === 0 ? (
          <p className={styles.reason}>Aucun signal d&apos;arnaque trouvé sur ce lien.</p>
        ) : (
          <ul className={styles.reasons}>
            {shown.map((r) => (
              <li key={r.code} className={`${styles.reason} ${styles[r.severity]}`}>
                <span className={styles.reasonIcon} aria-hidden="true">{REASON_ICON[r.severity]}</span>
                <span>{r.message}</span>
              </li>
            ))}
          </ul>
        )}
        {hidden > 0 && <p className={styles.more}>+ {hidden} autre{hidden > 1 ? "s" : ""} signal{hidden > 1 ? "aux" : ""}</p>}
      </div>

      <div className={styles.section}>
        <h3>Que faire</h3>
        <ul className={styles.advice}>
          {VERDICT_ADVICE[verdict].map((a) => <li key={a}>{a}</li>)}
        </ul>
      </div>
    </section>
  );
}
