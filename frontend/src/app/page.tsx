import { LinkChecker } from "@/components/LinkChecker";

export default function Home() {
  return (
    <main className="container">
      <header className="hero">
        <div className="logo" aria-hidden="true">V</div>
        <h1>Ce lien est-il une arnaque ?</h1>
        <p>Vigie vérifie un lien en quelques secondes et vous explique pourquoi il est fiable ou dangereux.</p>
      </header>
      <LinkChecker />
      <footer className="footer">
        Vigie n&apos;enregistre pas les liens analysés : seulement le verdict et une empreinte, pendant 24 h.
        Projet open source étudiant ·{" "}
        <a href="https://github.com/haroldfk/vigie-mail">code source</a>
      </footer>
    </main>
  );
}
