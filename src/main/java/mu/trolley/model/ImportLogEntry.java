package mu.trolley.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * A record of one CSV import attempt, whether triggered by a manual HTTP
 * upload or picked up automatically by EmailImportWatcherService polling
 * an inbox. Exists so "did this week's PikSou email actually get imported?"
 * has a real answer via GET /api/admin/imports, not just a log line someone
 * has to go find.
 */
@Entity
@Table(name = "import_log_entries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class ImportLogEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** e.g. "http-upload" or "email:contact@piksou.com" */
    @Column(nullable = false)
    private String source;

    /** Email subject, if this came from the inbox watcher; null for HTTP uploads. */
    private String subject;

    private String fileName;

    @Builder.Default
    private LocalDateTime processedAt = LocalDateTime.now();

    @Builder.Default
    private Boolean success = true;

    private int rowsProcessed;
    private int pricesCreated;
    private int pricesUpdated;
    private int productsCreated;
    private int supermarketsCreated;

    /** First few error messages, joined — full list only in the live ImportResult, not persisted verbatim. */
    @Column(length = 2000)
    private String errorSummary;
}
