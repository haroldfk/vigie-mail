import type { NextConfig } from "next";

// L'API Spring Boot tourne à part (8080 en local). Le site lui transmet les appels /api/*
// (réécriture côté serveur) : le navigateur ne parle qu'à une seule origine, donc pas de CORS à ouvrir.
const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  cacheComponents: true,
  partialPrefetching: true,
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backendUrl}/api/:path*` }];
  },
};

export default nextConfig;
