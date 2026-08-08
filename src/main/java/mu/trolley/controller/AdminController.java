package mu.trolley.controller;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.AdminDtos.ImportResult;
import mu.trolley.model.ImportLogEntry;
import mu.trolley.repository.ImportLogRepository;
import mu.trolley.service.ControlledPriceSyncService;
import mu.trolley.service.ControlledPriceSyncService.SyncResult;
import mu.trolley.service.EmailImportWatcherService;
import mu.trolley.service.EmailImportWatcherService.InboxCheckSummary;
import mu.trolley.service.PriceImportService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Guarded by AdminApiKeyFilter (requires X-Admin-Key header) — see that
 * class for how to enable it in production.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PriceImportService priceImportService;
    private final ControlledPriceSyncService controlledPriceSyncService;
    private final EmailImportWatcherService emailImportWatcherService;
    private final ImportLogRepository importLogRepository;

    /**
     * Bulk price update for anything NOT government-controlled (dairy, meat,
     * beverages, household, etc). Upload a CSV — see PriceImportService's
     * class comment for the full column format, including how new
     * products/outlets get created automatically.
     */
    @PostMapping(value = "/prices/import", consumes = "multipart/form-data")
    public ImportResult importPrices(@RequestParam("file") MultipartFile file) throws Exception {
        return priceImportService.importCsv(file);
    }

    /**
     * Manually trigger the controlled-staple price sync (normally runs
     * automatically on the 21st of each month — see ControlledPriceSyncService).
     * Useful right after deploying, or if you want to force a refresh.
     */
    @PostMapping("/sync/controlled-prices")
    public SyncResult syncControlledPrices() {
        return controlledPriceSyncService.sync();
    }

    /**
     * Manually trigger an inbox check (normally runs automatically on the
     * cron in trolley.email-import.poll-cron). Useful for testing your IMAP
     * config, or checking right after a partner says "just sent it".
     */
    @PostMapping("/sync/email-import")
    public InboxCheckSummary checkEmailInbox() {
        return emailImportWatcherService.checkInbox();
    }

    /**
     * Recent import history (both manual uploads and email-triggered ones),
     * newest first — answers "did this week's PikSou email actually load?"
     */
    @GetMapping("/imports")
    public Page<ImportLogEntry> importHistory(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return importLogRepository.findAllByOrderByProcessedAtDesc(PageRequest.of(page, size));
    }
}
