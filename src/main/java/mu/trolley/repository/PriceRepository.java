package mu.trolley.repository;

import mu.trolley.model.Price;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PriceRepository extends JpaRepository<Price, Long> {

    /** Latest price for every supermarket that stocks this product, cheapest first. */
    @Query("""
           select pr from Price pr
           where pr.product.id = :productId
           and pr.recordedDate = (
               select max(pr2.recordedDate) from Price pr2
               where pr2.product.id = pr.product.id and pr2.supermarket.id = pr.supermarket.id
           )
           order by pr.amount asc
           """)
    List<Price> findLatestPricesForProduct(@Param("productId") Long productId);

    /** Latest price of one product at one supermarket, used for basket totals. */
    @Query("""
           select pr from Price pr
           where pr.product.id = :productId and pr.supermarket.id = :supermarketId
           order by pr.recordedDate desc
           """)
    List<Price> findLatestPriceForProductAtSupermarket(@Param("productId") Long productId,
                                                         @Param("supermarketId") Long supermarketId);

    default Optional<Price> findLatestOne(Long productId, Long supermarketId) {
        return findLatestPriceForProductAtSupermarket(productId, supermarketId)
                .stream().findFirst();
    }

    /** Full price history for a product at a supermarket, oldest first, for trend charts. */
    List<Price> findByProduct_IdAndSupermarket_IdOrderByRecordedDateAsc(Long productId, Long supermarketId);

    List<Price> findByOnPromotionTrue();
}
