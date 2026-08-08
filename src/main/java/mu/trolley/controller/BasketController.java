package mu.trolley.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.*;
import mu.trolley.service.BasketService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/baskets")
@RequiredArgsConstructor
public class BasketController {

    private final BasketService basketService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BasketDto create(@RequestBody(required = false) CreateBasketRequest request) {
        return basketService.createBasket(request != null ? request : CreateBasketRequest.builder().build());
    }

    @GetMapping("/{id}")
    public BasketDto get(@PathVariable String id) {
        return basketService.getBasket(id);
    }

    @PostMapping("/{id}/items")
    public BasketDto addItem(@PathVariable String id, @Valid @RequestBody AddBasketItemRequest request) {
        return basketService.addItem(id, request);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public BasketDto removeItem(@PathVariable String id, @PathVariable Long itemId) {
        return basketService.removeItem(id, itemId);
    }

    /** The headline endpoint: total basket cost at every supermarket, cheapest first. */
    @GetMapping("/{id}/compare")
    public BasketComparisonDto compare(@PathVariable String id) {
        return basketService.compareBasket(id);
    }
}
