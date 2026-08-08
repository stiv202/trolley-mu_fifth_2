package mu.trolley.controller;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.ProductDto;
import mu.trolley.exception.NotFoundException;
import mu.trolley.repository.ProductRepository;
import mu.trolley.service.Mapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductRepository productRepository;
    private final Mapper mapper;

    @GetMapping
    public Page<ProductDto> list(@RequestParam(required = false) String search,
                                  @RequestParam(required = false) String category,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size);

        if (search != null && !search.isBlank()) {
            return productRepository.search(search, pageable).map(mapper::toDto);
        }
        if (category != null && !category.isBlank()) {
            return productRepository.findByCategoryIgnoreCase(category, pageable).map(mapper::toDto);
        }
        return productRepository.findAll(pageable).map(mapper::toDto);
    }

    @GetMapping("/{id}")
    public ProductDto get(@PathVariable Long id) {
        return productRepository.findById(id)
                .map(mapper::toDto)
                .orElseThrow(() -> new NotFoundException("Product not found: " + id));
    }

    @GetMapping("/controlled")
    public Page<ProductDto> controlledPrices(@RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return productRepository.findByPriceControlledTrue(PageRequest.of(page, size)).map(mapper::toDto);
    }

    /** Distinct categories actually present in the catalog, for the UI's filter chips. */
    @GetMapping("/categories")
    public java.util.List<String> categories() {
        return productRepository.findDistinctCategories();
    }
}
