package mu.trolley.service;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.*;
import mu.trolley.exception.NotFoundException;
import mu.trolley.model.*;
import mu.trolley.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BasketService {

    private final BasketRepository basketRepository;
    private final BasketItemRepository basketItemRepository;
    private final ProductRepository productRepository;
    private final SupermarketRepository supermarketRepository;
    private final PriceRepository priceRepository;
    private final Mapper mapper;

    @Transactional
    public BasketDto createBasket(CreateBasketRequest request) {
        Basket basket = Basket.builder()
                .name(request.getName() != null ? request.getName() : "My Basket")
                .ownerEmail(request.getOwnerEmail())
                .build();
        return mapper.toDto(basketRepository.save(basket));
    }

    public BasketDto getBasket(String basketId) {
        return mapper.toDto(findBasket(basketId));
    }

    @Transactional
    public BasketDto addItem(String basketId, AddBasketItemRequest request) {
        Basket basket = findBasket(basketId);
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new NotFoundException("Product not found: " + request.getProductId()));

        int qty = request.getQuantity() == null ? 1 : request.getQuantity();
        if (qty < 1) {
            throw new IllegalArgumentException("Quantity must be at least 1");
        }

        // If the product is already in the basket, just bump the quantity
        Optional<BasketItem> existing = basket.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(product.getId()))
                .findFirst();

        if (existing.isPresent()) {
            existing.get().setQuantity(existing.get().getQuantity() + qty);
        } else {
            BasketItem item = BasketItem.builder()
                    .basket(basket)
                    .product(product)
                    .quantity(qty)
                    .build();
            basket.getItems().add(item);
        }

        return mapper.toDto(basketRepository.save(basket));
    }

    @Transactional
    public BasketDto removeItem(String basketId, Long itemId) {
        Basket basket = findBasket(basketId);
        basket.getItems().removeIf(i -> i.getId().equals(itemId));
        return mapper.toDto(basketRepository.save(basket));
    }

    /**
     * The headline feature: price the *whole basket* at every supermarket
     * and rank them, cheapest fully-stocked basket first — same idea as
     * Mopri's "Basket of Goods" comparison, but across all outlets at once
     * instead of two at a time.
     */
    public BasketComparisonDto compareBasket(String basketId) {
        Basket basket = findBasket(basketId);
        List<Supermarket> supermarkets = supermarketRepository.findAll();

        List<SupermarketTotalDto> totals = new ArrayList<>();

        for (Supermarket supermarket : supermarkets) {
            BigDecimal total = BigDecimal.ZERO;
            int available = 0;
            List<String> missing = new ArrayList<>();

            for (BasketItem item : basket.getItems()) {
                Optional<Price> price = priceRepository.findLatestOne(item.getProduct().getId(), supermarket.getId());
                if (price.isPresent()) {
                    total = total.add(price.get().getAmount().multiply(BigDecimal.valueOf(item.getQuantity())));
                    available++;
                } else {
                    missing.add(item.getProduct().getName());
                }
            }

            if (available == 0) {
                continue; // supermarket stocks none of the basket items, skip it entirely
            }

            totals.add(SupermarketTotalDto.builder()
                    .supermarketId(supermarket.getId())
                    .outletName(supermarket.getOutletName())
                    .chain(supermarket.getChain())
                    .total(total)
                    .itemsAvailable(available)
                    .itemsMissing(missing.size())
                    .missingProductNames(missing)
                    .build());
        }

        // Fully-stocked baskets first (itemsMissing == 0), then cheapest total
        totals.sort(Comparator
                .comparingInt(SupermarketTotalDto::getItemsMissing)
                .thenComparing(SupermarketTotalDto::getTotal));

        SupermarketTotalDto cheapestComplete = totals.stream()
                .filter(t -> t.getItemsMissing() == 0)
                .findFirst()
                .orElse(totals.isEmpty() ? null : totals.get(0));

        BigDecimal maxSaving = BigDecimal.ZERO;
        List<SupermarketTotalDto> complete = totals.stream().filter(t -> t.getItemsMissing() == 0).toList();
        if (complete.size() > 1) {
            maxSaving = complete.get(complete.size() - 1).getTotal().subtract(complete.get(0).getTotal());
        }

        return BasketComparisonDto.builder()
                .basketId(basketId)
                .totals(totals)
                .cheapestComplete(cheapestComplete)
                .maxSaving(maxSaving)
                .build();
    }

    private Basket findBasket(String basketId) {
        return basketRepository.findById(basketId)
                .orElseThrow(() -> new NotFoundException("Basket not found: " + basketId));
    }
}
