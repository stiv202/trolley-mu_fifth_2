package mu.trolley.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * All lightweight API DTOs collected in one file for brevity.
 */
public class Dtos {

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SupermarketDto {
        private Long id;
        private String chain;
        private String outletName;
        private String location;
        private String region;
        private String address;
        private Double latitude;
        private Double longitude;
        private String website;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProductDto {
        private Long id;
        private String name;
        private String brand;
        private String category;
        private String unit;
        private String barcode;
        private String imageUrl;
        private Boolean priceControlled;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PriceQuoteDto {
        private Long supermarketId;
        private String supermarketOutletName;
        private String chain;
        private BigDecimal amount;
        private String currency;
        private Boolean onPromotion;
        private BigDecimal regularPrice;
        private LocalDate recordedDate;
    }

    /** Price of one product across every supermarket that stocks it, cheapest first. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ProductComparisonDto {
        private ProductDto product;
        private List<PriceQuoteDto> quotes;
        private PriceQuoteDto cheapest;
        private BigDecimal maxSaving; // difference between most expensive and cheapest
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class AddBasketItemRequest {
        private Long productId;
        private Integer quantity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateBasketRequest {
        private String name;
        private String ownerEmail;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BasketItemDto {
        private Long id;
        private ProductDto product;
        private Integer quantity;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BasketDto {
        private String id;
        private String name;
        private String ownerEmail;
        private List<BasketItemDto> items;
    }

    /** Total cost of a whole basket at one particular supermarket. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SupermarketTotalDto {
        private Long supermarketId;
        private String outletName;
        private String chain;
        private BigDecimal total;
        private int itemsAvailable;
        private int itemsMissing;
        private List<String> missingProductNames;
    }

    /** Full basket comparison result: totals at every supermarket, cheapest highlighted. */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class BasketComparisonDto {
        private String basketId;
        private List<SupermarketTotalDto> totals; // sorted cheapest first (fully-available baskets first)
        private SupermarketTotalDto cheapestComplete;
        private BigDecimal maxSaving;
    }
}
