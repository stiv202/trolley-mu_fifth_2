package mu.trolley.service;

import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.search.FlagTerm;
import lombok.extern.slf4j.Slf4j;
import mu.trolley.dto.AdminDtos.ImportResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Watches an email inbox for CSV price-list attachments and imports them
 * automatically — this is what removes the human from "PikSou/Mopri emails
 * me a CSV weekly, I download and upload it": once they agree to send data
 * this way, this service checks the inbox on a schedule, and any matching
 * attachment lands in the database with nobody opening an email.
 *
 * How it works:
 *  - Connects via IMAP(S) using credentials from application.yml
 *    (trolley.email-import.*), all sourced from environment variables —
 *    nothing is hardcoded.
 *  - Only processes unread messages.
 *  - SECURITY: only processes attachments from senders on
 *    trolley.email-import.allowed-senders. This is the single most
 *    important safeguard here — CSV import can create new products,
 *    outlets and prices, so processing attachments from an unverified
 *    sender would let anyone who can spoof or guess your inbox address
 *    inject arbitrary catalog data. An empty allowlist means nothing is
 *    ever processed, even if enabled=true — see checkInbox().
 *  - Every .csv attachment found is handed to PriceImportService, using
 *    the exact same parsing/upsert logic as the manual HTTP upload.
 *  - Every message is marked read after being looked at (whether it was
 *    processed, skipped as untrusted, or had no CSV attachment) so the
 *    same email is never reprocessed. Import results are recorded via
 *    ImportLogRepository regardless of outcome, so GET /api/admin/imports
 *    tells you exactly what happened to every email.
 *
 * Runs on the cron in trolley.email-import.poll-cron (default: every 30
 * minutes). Also exposed as POST /api/admin/sync/email-import for a manual
 * on-demand check.
 */
@Service
@Slf4j
public class EmailImportWatcherService {

    private final PriceImportService priceImportService;

    @Value("${trolley.email-import.enabled:false}")
    private boolean enabled;

    @Value("${trolley.email-import.imap-host:}")
    private String host;

    @Value("${trolley.email-import.imap-port:993}")
    private int port;

    @Value("${trolley.email-import.username:}")
    private String username;

    @Value("${trolley.email-import.password:}")
    private String password;

    @Value("${trolley.email-import.folder:INBOX}")
    private String folderName;

    @Value("${trolley.email-import.allowed-senders:}")
    private String allowedSendersRaw;

    public EmailImportWatcherService(PriceImportService priceImportService) {
        this.priceImportService = priceImportService;
    }

    @Scheduled(cron = "${trolley.email-import.poll-cron:0 */30 * * * *}")
    public void scheduledCheck() {
        checkInbox();
    }

    public InboxCheckSummary checkInbox() {
        if (!enabled) {
            log.debug("Email import is disabled (trolley.email-import.enabled=false)");
            return new InboxCheckSummary(false, 0, 0, 0, "disabled");
        }

        Set<String> allowedSenders = parseAllowedSenders();
        if (allowedSenders.isEmpty()) {
            log.warn("Email import is enabled but no allowed-senders are configured — refusing to process anything. "
                    + "Set EMAIL_IMPORT_ALLOWED_SENDERS.");
            return new InboxCheckSummary(true, 0, 0, 0, "no-allowed-senders-configured");
        }

        if (host.isBlank() || username.isBlank() || password.isBlank()) {
            log.warn("Email import is enabled but IMAP host/username/password are not fully configured");
            return new InboxCheckSummary(true, 0, 0, 0, "imap-not-configured");
        }

        int messagesSeen = 0;
        int attachmentsImported = 0;
        int skippedUntrusted = 0;

        Properties props = new Properties();
        props.put("mail.store.protocol", "imaps");
        props.put("mail.imaps.host", host);
        props.put("mail.imaps.port", String.valueOf(port));
        props.put("mail.imaps.ssl.enable", "true");

        Session session = Session.getInstance(props);

        try (Store store = session.getStore("imaps")) {
            store.connect(host, port, username, password);
            Folder folder = store.getFolder(folderName);
            folder.open(Folder.READ_WRITE);

            try {
                Message[] unread = folder.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
                messagesSeen = unread.length;

                for (Message message : unread) {
                    try {
                        String fromAddress = extractFromAddress(message);
                        String subject = message.getSubject();

                        if (fromAddress == null || !allowedSenders.contains(fromAddress.toLowerCase())) {
                            log.info("Skipping email from untrusted sender: {}", fromAddress);
                            skippedUntrusted++;
                            continue;
                        }

                        List<AttachmentRef> attachments = collectCsvAttachments(message);
                        if (attachments.isEmpty()) {
                            log.info("Email from {} (subject: '{}') had no CSV attachment, skipping", fromAddress, subject);
                            continue;
                        }

                        for (AttachmentRef attachment : attachments) {
                            try (InputStream in = attachment.part.getInputStream()) {
                                ImportResult result = priceImportService.importCsv(
                                        in, fromAddress, subject, attachment.fileName);
                                log.info("Imported '{}' from {}: {} rows, {} prices created, {} updated, "
                                                + "{} products created, {} outlets created, {} errors",
                                        attachment.fileName, fromAddress, result.getRowsProcessed(),
                                        result.getPricesCreated(), result.getPricesUpdated(),
                                        result.getProductsCreated(), result.getSupermarketsCreated(),
                                        result.getErrors().size());
                                attachmentsImported++;
                            }
                        }

                    } catch (Exception messageEx) {
                        log.warn("Failed to process one email during inbox check: {}", messageEx.getMessage());
                    } finally {
                        // Mark read regardless of outcome so we never reprocess the same email
                        message.setFlag(Flags.Flag.SEEN, true);
                    }
                }
            } finally {
                folder.close(true);
            }
        } catch (Exception e) {
            log.error("Email import inbox check failed: {}", e.getMessage());
            return new InboxCheckSummary(true, messagesSeen, attachmentsImported, skippedUntrusted, "error: " + e.getMessage());
        }

        InboxCheckSummary summary = new InboxCheckSummary(true, messagesSeen, attachmentsImported, skippedUntrusted, "ok");
        log.info("Email import inbox check finished: {}", summary);
        return summary;
    }

    private Set<String> parseAllowedSenders() {
        if (allowedSendersRaw == null || allowedSendersRaw.isBlank()) return Set.of();
        return Arrays.stream(allowedSendersRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
    }

    private String extractFromAddress(Message message) throws MessagingException {
        Address[] from = message.getFrom();
        if (from == null || from.length == 0) return null;
        if (from[0] instanceof InternetAddress internetAddress) {
            return internetAddress.getAddress();
        }
        return from[0].toString();
    }

    /** Recursively walks a message's parts (handles nested multipart/mixed + multipart/alternative) for .csv attachments. */
    private List<AttachmentRef> collectCsvAttachments(Part part) throws MessagingException, java.io.IOException {
        List<AttachmentRef> found = new ArrayList<>();
        collectCsvAttachmentsInto(part, found);
        return found;
    }

    private void collectCsvAttachmentsInto(Part part, List<AttachmentRef> found) throws MessagingException, java.io.IOException {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                collectCsvAttachmentsInto(multipart.getBodyPart(i), found);
            }
            return;
        }

        String fileName = part.getFileName();
        boolean looksLikeCsv = fileName != null && fileName.toLowerCase().endsWith(".csv");
        boolean isAttachmentDisposition = Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition());

        if (looksLikeCsv && (isAttachmentDisposition || fileName != null)) {
            found.add(new AttachmentRef(part, fileName));
        }
    }

    private record AttachmentRef(Part part, String fileName) {}

    public record InboxCheckSummary(boolean enabled, int messagesChecked, int attachmentsImported,
                                     int skippedUntrusted, String status) {}
}
