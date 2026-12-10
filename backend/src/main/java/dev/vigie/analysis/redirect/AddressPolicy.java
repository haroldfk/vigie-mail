package dev.vigie.analysis.redirect;

import java.net.InetAddress;

/**
 * Décide si le serveur a le droit de contacter une adresse IP.
 *
 * Protection contre la SSRF (Server-Side Request Forgery) : sans elle, un lien piégé
 * comme {@code http://169.254.169.254/} ferait interroger par notre serveur son propre
 * réseau interne (métadonnées du cloud, base de données, cluster Kubernetes...).
 */
@FunctionalInterface
public interface AddressPolicy {

    boolean allowed(InetAddress address);

    /** Seulement les adresses publiques d'Internet. */
    static AddressPolicy publicOnly() {
        return a -> !(a.isLoopbackAddress()          // 127.0.0.0/8, ::1
                || a.isAnyLocalAddress()              // 0.0.0.0
                || a.isLinkLocalAddress()             // 169.254.0.0/16 (métadonnées cloud), fe80::/10
                || a.isSiteLocalAddress()             // 10/8, 172.16/12, 192.168/16
                || a.isMulticastAddress()
                || isCarrierGradeNat(a)               // 100.64.0.0/10
                || isUniqueLocalV6(a));               // fc00::/7
    }

    private static boolean isCarrierGradeNat(InetAddress a) {
        byte[] b = a.getAddress();
        return b.length == 4 && (b[0] & 0xff) == 100 && (b[1] & 0xc0) == 64;
    }

    private static boolean isUniqueLocalV6(InetAddress a) {
        byte[] b = a.getAddress();
        return b.length == 16 && (b[0] & 0xfe) == 0xfc;
    }
}
