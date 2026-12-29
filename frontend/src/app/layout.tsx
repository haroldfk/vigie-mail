import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Vigie · Ce lien est-il une arnaque ?",
  description: "Vérifiez un lien suspect en quelques secondes, avec un verdict expliqué.",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="fr">
      <body>{children}</body>
    </html>
  );
}
