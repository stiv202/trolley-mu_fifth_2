package mu.trolley.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mu.trolley.model.Product;
import mu.trolley.repository.ProductRepository;
import mu.trolley.service.ProductImageResolver;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Populates Product.imageUrl for every seeded product at startup, using
 * ProductImageResolver (real Open Food Facts photos for branded items,
 * original icons for generic/local ones - see that class for the full
 * rationale). Runs once, after DataSeeder (@Order), and caches the result
 * on the Product row so we never repeat a lookup for the same product.
 *
 * Products created later via PriceImportService's CSV upload are resolved
 * inline at creation time using the same ProductImageResolver, so this
 * class only needs to handle the initial seed.
 */
@Component
@RequiredArgsConstructor
@Slf4j
@Order(2) // DataSeeder is @Order(1) and must populate products before this runs
public class ProductImageEnrichmentService implements CommandLineRunner {

    private final ProductRepository productRepository;
    private final ProductImageResolver imageResolver;

    @Override
    public void run(String... args) {
        List<Product> products = productRepository.findAll();
        int resolved = 0;

        for (Product product : products) {
            if (product.getImageUrl() != null) continue; // already enriched (idempotent re-run)
            product.setImageUrl(imageResolver.resolve(product));
            resolved++;
        }

        productRepository.saveAll(products);
        log.info("Product image enrichment: resolved images for {} products", resolved);
    }
}
