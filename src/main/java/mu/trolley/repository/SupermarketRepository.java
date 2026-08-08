package mu.trolley.repository;

import mu.trolley.model.Supermarket;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupermarketRepository extends JpaRepository<Supermarket, Long> {
    List<Supermarket> findByChainIgnoreCase(String chain);
    List<Supermarket> findByRegionIgnoreCase(String region);
    List<Supermarket> findByLocationContainingIgnoreCase(String location);
}
