package dev.vigie.analysis.email;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * Ce que l'analyse retient d'un e-mail. Le contenu n'est gardé qu'en mémoire, le temps
 * de l'analyse : il n'est jamais enregistré (RGPD).
 */
public record ParsedEmail(String fromName, String fromAddress, String replyToAddress, List<String> toAddresses,
                          String subject, AuthResults auth, String textBody, String htmlBody) {

    static final int MAX_BODY_CHARS = 200_000;

    public static ParsedEmail parse(byte[] raw) {
        if (raw == null || raw.length == 0) {
            throw new InvalidEmailException("Le fichier e-mail est vide.");
        }
        try {
            MimeMessage message = new MimeMessage(Session.getInstance(new Properties()), new ByteArrayInputStream(raw));
            InternetAddress from = firstAddress(message.getFrom());
            if (from == null) {
                throw new InvalidEmailException("L'e-mail n'a pas d'expéditeur (en-tête From).");
            }
            InternetAddress replyTo = firstAddress(message.getHeader("Reply-To") == null ? null : message.getReplyTo());
            List<String> to = new ArrayList<>();
            Address[] recipients = message.getRecipients(MimeMessage.RecipientType.TO);
            if (recipients != null) {
                for (Address a : recipients) {
                    if (a instanceof InternetAddress ia && ia.getAddress() != null) {
                        to.add(ia.getAddress().toLowerCase(Locale.ROOT));
                    }
                }
            }
            String[] authHeaders = message.getHeader("Authentication-Results");
            AuthResults auth = authHeaders == null ? AuthResults.none() : AuthResults.parse(authHeaders[0]);

            StringBuilder text = new StringBuilder();
            StringBuilder html = new StringBuilder();
            collectBodies(message, text, html, 0);

            return new ParsedEmail(
                    from.getPersonal() == null ? "" : from.getPersonal().strip(),
                    from.getAddress() == null ? "" : from.getAddress().toLowerCase(Locale.ROOT),
                    replyTo == null || replyTo.getAddress() == null ? null : replyTo.getAddress().toLowerCase(Locale.ROOT),
                    List.copyOf(to),
                    message.getSubject() == null ? "" : message.getSubject(),
                    auth,
                    truncate(text.toString()),
                    truncate(html.toString()));
        } catch (MessagingException | IOException e) {
            throw new InvalidEmailException("Le fichier n'est pas un e-mail lisible (format .eml attendu).");
        }
    }

    private static InternetAddress firstAddress(Address[] addresses) {
        if (addresses == null) {
            return null;
        }
        for (Address a : addresses) {
            if (a instanceof InternetAddress ia) {
                return ia;
            }
        }
        return null;
    }

    /** Parcourt les parties MIME (texte, HTML, multipart imbriqués), sans les pièces jointes. */
    private static void collectBodies(Part part, StringBuilder text, StringBuilder html, int depth)
            throws MessagingException, IOException {
        if (depth > 10 || Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition())) {
            return;
        }
        if (part.isMimeType("text/plain")) {
            text.append(part.getContent()).append('\n');
        } else if (part.isMimeType("text/html")) {
            html.append(part.getContent()).append('\n');
        } else if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart child = multipart.getBodyPart(i);
                collectBodies(child, text, html, depth + 1);
            }
        }
    }

    private static String truncate(String s) {
        return s.length() > MAX_BODY_CHARS ? s.substring(0, MAX_BODY_CHARS) : s;
    }

    public String fromDomain() {
        return domainOf(fromAddress);
    }

    public static String domainOf(String address) {
        if (address == null) {
            return "";
        }
        int at = address.lastIndexOf('@');
        return at < 0 ? "" : address.substring(at + 1).toLowerCase(Locale.ROOT);
    }
}
