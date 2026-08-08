package mu.trolley.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The price of a specific Product at a specific Supermarket on a given date.
 * Keeping a date lets us show price history / trends, same idea as trolley.co.uk's
 * price-tracking charts.
 */
@Entity
@Table(
    name = "prices",
    indexes = {
        @Index(name = "idx_price_product", columnList = "product_id"),
        @Index(name = "idx_price_supermarket", columnList = "supermarket_id"),
        @Index(name = "idx_price_recorded_date", columnList = "recordedDate")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Price {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supermarket_id", nullable = false)
    private Supermarket supermarket;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Builder.Default
    private String currency = "MUR";

    @Builder.Default
    private Boolean onPromotion = false;

    /** The regular price, if onPromotion is true, so we can show the discount */
    private BigDecimal regularPrice;

    @Builder.Default
    private LocalDate recordedDate = LocalDate.now();
}
