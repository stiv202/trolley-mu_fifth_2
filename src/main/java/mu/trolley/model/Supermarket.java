package mu.trolley.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * A physical supermarket outlet in Mauritius (e.g. "Winner's Curepipe",
 * "Intermart Bagatelle"). Chain groups outlets under the same brand.
 */
@Entity
@Table(name = "supermarkets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Supermarket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Brand / chain name, e.g. "Winner's", "Intermart", "Super U", "Jumbo", "GSR" */
    @Column(nullable = false)
    private String chain;

    /** Specific outlet name, e.g. "Winner's Curepipe" */
    @Column(nullable = false)
    private String outletName;

    /** Town / region, e.g. "Curepipe", "Grand Baie", "Quatre Bornes" */
    @Column(nullable = false)
    private String location;

    /** Broad region grouping for filtering: North, South, East, West, Central */
    private String region;

    private String address;

    private Double latitude;
    private Double longitude;

    private String website;

    @Builder.Default
    @OneToMany(mappedBy = "supermarket", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Price> prices = new ArrayList<>();
}
