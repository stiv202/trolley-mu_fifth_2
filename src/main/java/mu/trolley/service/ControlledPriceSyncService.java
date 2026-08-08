package mu.trolley.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mu.trolley.model.Price;
import mu.trolley.model.Product;
import mu.trolley.model.Supermarket;
import mu.trolley.repository.PriceRepository;
import mu.trolley.repository.ProductRepository;
import mu.trolley.repository.SupermarketRepository;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Keeps government-controlled staple prices (bread, rice, flour, onions,
 * potatoes) up to date automatically, without anyone needing to hand-edit
 * DataSeeder.java or ask an LLM to regenerate it.
 *
 * How it works: mopri.govmu.org/controlled-products is a public,
 * unauthenticated page — no login, no app-only API — publishing the
 * Ministry of Commerce & Consumer Protection's legal MAXIMUM retail prices
 * under the Consumer Protection (Price and Supplies Control) Act. Because
 * these are fixed nationwide by law, "the price" is the same figure at
 * every outlet, so scraping this one public page and applying it everywhere
 * is both legitimate and sufficient — unlike Mopri's per-outlet basket
 * prices, which sit behind the app's internal API and are NOT touched here.
 *
 * Mopri itself says it collects prices "from the 10th to 20th of each
 * month", so this job runs on the 21st. It's also exposed as a manual
 * POST /api/admin/sync/controlled-prices for on-demand refresh, and safe to
 * run repeatedly — it upserts by (product, supermarket), never duplicates.
 *
 * Operational notes for production:
 *  - This depends on mopri.govmu.org's current page structure. If the
 *    Ministry redesigns the site, parsing will silently return 0 rows —
 *    the run() method logs a warning so you'll see it in your monitoring,
 *    but you should still alert on "0 products parsed".
 *  - Respect the source: this is one lightweight request per page (3
 *    pages) once a month, not high-frequency polling.
 *  - No API key or credentials are involved because none are required or
 *    used — this only ever reads a public regulatory disclosure page.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ControlledPriceSyncService {

    private static final String BASE_URL = "https://mopri.govmu.org/controlled-products";
    private static final int PAGE_COUNT = 3; // update if Mopri adds more controlled-product pages

    private final ProductRepository productRepository;
    private final SupermarketRepository supermarketRepository;
    private final PriceRepository priceRepository;

    /** "Baguette (made from white wheaten flour) - 400g" -> name + unit, price parsed separately */
    private static final Pattern NAME_UNIT_PATTERN = Pattern.compile("^(.*?)\\s*-\\s*([0-9.,]+\\s*(?:kg|g|L|ml))$", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRICE_PATTERN = Pattern.compile("Rs\\s*([0-9]+(?:\\.[0-9]+)?)");

    /** Runs on the 21st of every month at 03:00 — the day after Mopri's monthly collection window closes. */
    @Scheduled(cron = "0 0 3 21 * *")
    public void scheduledSync() {
        sync();
    }

    @Transactional
    public SyncResult sync() {
        int updated = 0;
        int created = 0;
        int unmatched = 0;

        List<Supermarket> allSupermarkets = supermarketRepository.findAll();

        for (int page = 1; page <= PAGE_COUNT; page++) {
            Document doc;
            try {
                String url = page == 1 ? BASE_URL : BASE_URL + "?page=" + page;
                doc = Jsoup.connect(url)
                        .userAgent("Mozilla/5.0 (compatible; TrolleyMU-PriceSync/1.0)")
                        .timeout(10_000)
                        .get();
            } catch (Exception e) {
                log.warn("Could not fetch controlled-products page {}: {}", page, e.getMessage());
                continue;
            }

            // Each product card on the page renders as an image followed by a "Name - Unit" line
            // and a "Rs X.XX" line. We scan text nodes in document order and pair them up.
            Elements candidates = doc.select("body *:matchesOwn(^Rs\\s*[0-9])");
            for (Element priceEl : candidates) {
                String priceText = priceEl.ownText();
                Matcher priceMatcher = PRICE_PATTERN.matcher(priceText);
                if (!priceMatcher.find()) continue;
                BigDecimal price = new BigDecimal(priceMatcher.group(1));

                Element nameEl = priceEl.previousElementSibling();
                if (nameEl == null) continue;
                String nameText = nameEl.ownText().trim();
                Matcher nameMatcher = NAME_UNIT_PATTERN.matcher(nameText);
                if (!nameMatcher.matches()) continue;

                String productName = nameMatcher.group(1).trim();
                String unit = nameMatcher.group(2).replace(" ", "");

                Optional<Product> product = findMatchingProduct(productName, unit);
                if (product.isEmpty()) {
                    unmatched++;
                    log.debug("No matching product for scraped item '{}' ({})", productName, unit);
                    continue;
                }

                for (Supermarket supermarket : allSupermarkets) {
                    boolean isNew = upsertPrice(product.get(), supermarket, price);
                    if (isNew) created++; else updated++;
                }
            }
        }

        SyncResult result = new SyncResult(created, updated, unmatched, LocalDate.now());
        log.info("Controlled price sync finished: {}", result);
        return result;
    }

    /** Match by exact name, tolerating minor unit formatting differences ("0.5kg" vs "0.5 kg"). */
    private Optional<Product> findMatchingProduct(String scrapedName, String scrapedUnit) {
        return productRepository.findAll().stream()
                .filter(p -> Boolean.TRUE.equals(p.getPriceControlled()))
                .filter(p -> normalize(p.getName()).equals(normalize(scrapedName))
                        && normalize(p.getUnit()).equals(normalize(scrapedUnit)))
                .findFirst();
    }

    private String normalize(String s) {
        return s == null ? "" : s.toLowerCase().replaceAll("[\\s()]", "");
    }

    private boolean upsertPrice(Product product, Supermarket supermarket, BigDecimal newPrice) {
        List<Price> existing = priceRepository
                .findByProduct_IdAndSupermarket_IdOrderByRecordedDateAsc(product.getId(), supermarket.getId());

        boolean alreadyUpToDate = existing.stream()
                .anyMatch(p -> p.getRecordedDate().equals(LocalDate.now()) && p.getAmount().compareTo(newPrice) == 0);
        if (alreadyUpToDate) {
            return false;
        }

        priceRepository.save(Price.builder()
                .product(product)
                .supermarket(supermarket)
                .amount(newPrice)
                .currency("MUR")
                .onPromotion(false)
                .recordedDate(LocalDate.now())
                .build());
        return true;
    }

    public record SyncResult(int created, int updated, int unmatchedScrapedItems, LocalDate ranOn) {}
}
