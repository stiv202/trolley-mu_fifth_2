package mu.trolley.controller;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.PriceQuoteDto;
import mu.trolley.dto.Dtos.ProductComparisonDto;
import mu.trolley.service.ComparisonService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ComparisonController {

    private final ComparisonService comparisonService;

    /** Compare one product's price across every supermarket that stocks it. */
    @GetMapping("/products/{id}/compare")
    public ProductComparisonDto compare(@PathVariable("id") Long productId) {
        return comparisonService.compareProduct(productId);
    }

    /** Everything currently on promotion, across all supermarkets. */
    @GetMapping("/deals")
    public List<PriceQuoteDto> deals() {
        return comparisonService.currentDeals();
    }
}
