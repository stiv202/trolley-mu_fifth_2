package mu.trolley.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * A user's "basket of goods" — a list of products (with quantities) that
 * we can price up across every supermarket to find the cheapest place to
 * do the whole shop, same concept as Mopri's "My Basket" / trolley.co.uk's cart.
 */
@Entity
@Table(name = "baskets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Basket {

    @Id
    @Builder.Default
    private String id = UUID.randomUUID().toString();

    private String name;

    /** Optional, for anonymous baskets this can be null */
    private String ownerEmail;

    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @OneToMany(mappedBy = "basket", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<BasketItem> items = new ArrayList<>();
}
