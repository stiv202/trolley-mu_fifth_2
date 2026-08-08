package mu.trolley.service;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.*;
import mu.trolley.exception.NotFoundException;
import mu.trolley.model.Price;
import mu.trolley.model.Product;
import mu.trolley.repository.PriceRepository;
import mu.trolley.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ComparisonService {

    private final ProductRepository productRepository;
    private final PriceRepository priceRepository;
    private final Mapper mapper;

    /**
     * Compares the price of a single product across every supermarket that
     * stocks it, cheapest first — the core "compare" feature.
     */
    public ProductComparisonDto compareProduct(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new NotFoundException("Product not found: " + productId));

        List<Price> latestPrices = priceRepository.findLatestPricesForProduct(productId);

        // Deduplicate by supermarket ID (keep first occurrence)
        Map<Long, Price> deduplicated = latestPrices.stream()
                .collect(Collectors.toMap(
                        p -> p.getSupermarket().getId(),
                        p -> p,
                        (existing, replacement) -> existing
                ));

        List<PriceQuoteDto> quotes = deduplicated.values().stream()
                .map(mapper::toDto)
                .sorted((a, b) -> a.getAmount().compareTo(b.getAmount()))
                .toList();

        PriceQuoteDto cheapest = quotes.stream().findFirst().orElse(null);
        BigDecimal maxSaving = BigDecimal.ZERO;
        if (!quotes.isEmpty()) {
            BigDecimal min = quotes.get(0).getAmount();
            BigDecimal max = quotes.get(quotes.size() - 1).getAmount();
            maxSaving = max.subtract(min);
        }

        return ProductComparisonDto.builder()
                .product(mapper.toDto(product))
                .quotes(quotes)
                .cheapest(cheapest)
                .maxSaving(maxSaving)
                .build();
    }

    /** All products currently on promotion somewhere, for a "deals" page. */
    public List<PriceQuoteDto> currentDeals() {
        return priceRepository.findByOnPromotionTrue().stream().map(mapper::toDto).toList();
    }
}
