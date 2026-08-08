package mu.trolley;

import mu.trolley.dto.Dtos.*;
import mu.trolley.repository.ProductRepository;
import mu.trolley.repository.SupermarketRepository;
import mu.trolley.service.BasketService;
import mu.trolley.service.ComparisonService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class BasketComparisonTests {

    @Autowired
    private BasketService basketService;

    @Autowired
    private ComparisonService comparisonService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SupermarketRepository supermarketRepository;

    @Test
    void contextLoadsAndSeedsData() {
        assertTrue(supermarketRepository.count() > 0, "Supermarkets should be seeded on startup");
        assertTrue(productRepository.count() > 0, "Products should be seeded on startup");
    }

    @Test
    void canCreateBasketAddItemsAndCompare() {
        BasketDto basket = basketService.createBasket(CreateBasketRequest.builder().name("Test Basket").build());
        assertNotNull(basket.getId());

        Long firstProductId = productRepository.findAll().get(0).getId();
        basketService.addItem(basket.getId(), AddBasketItemRequest.builder()
                .productId(firstProductId).quantity(2).build());

        BasketDto updated = basketService.getBasket(basket.getId());
        assertEquals(1, updated.getItems().size());
        assertEquals(2, updated.getItems().get(0).getQuantity());

        BasketComparisonDto comparison = basketService.compareBasket(basket.getId());
        assertFalse(comparison.getTotals().isEmpty(), "Should have at least one supermarket total");
    }

    @Test
    void productComparisonReturnsCheapestFirst() {
        Long productId = productRepository.findAll().get(0).getId();
        ProductComparisonDto comparison = comparisonService.compareProduct(productId);
        assertNotNull(comparison.getQuotes());
        if (comparison.getQuotes().size() > 1) {
            assertTrue(
                comparison.getQuotes().get(0).getAmount()
                    .compareTo(comparison.getQuotes().get(comparison.getQuotes().size() - 1).getAmount()) <= 0,
                "Quotes should be sorted cheapest first"
            );
        }
    }
}
