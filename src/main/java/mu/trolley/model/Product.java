package mu.trolley.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * A grocery product that can be priced at multiple supermarkets,
 * e.g. "Basmati Rice 5kg", "Nestle Fresh Milk 1L".
 */
@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String brand;

    /** e.g. Grocery, Dairy & Eggs, Fruits & Vegetables, Meat & Fish, Beverages, Household, Bakery */
    @Column(nullable = false)
    private String category;

    /** Pack size / unit, e.g. "1kg", "500ml", "6-pack" */
    private String unit;

    private String barcode;

    private String imageUrl;

    /** Whether this product is on the government's controlled/regulated price list */
    @Builder.Default
    private Boolean priceControlled = false;

    @Builder.Default
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Price> prices = new ArrayList<>();
}
