package mu.trolley.repository;

import mu.trolley.model.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Page<Product> findByCategoryIgnoreCase(String category, Pageable pageable);

    @Query("select p from Product p where " +
           "lower(p.name) like lower(concat('%', :search, '%')) or " +
           "lower(p.brand) like lower(concat('%', :search, '%'))")
    Page<Product> search(@Param("search") String search, Pageable pageable);

    Page<Product> findByPriceControlledTrue(Pageable pageable);

    @Query("select distinct p.category from Product p order by p.category")
    List<String> findDistinctCategories();
}
