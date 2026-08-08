package mu.trolley.controller;

import lombok.RequiredArgsConstructor;
import mu.trolley.dto.Dtos.SupermarketDto;
import mu.trolley.exception.NotFoundException;
import mu.trolley.repository.SupermarketRepository;
import mu.trolley.service.Mapper;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/supermarkets")
@RequiredArgsConstructor
public class SupermarketController {

    private final SupermarketRepository supermarketRepository;
    private final Mapper mapper;

    @GetMapping
    public List<SupermarketDto> list(@RequestParam(required = false) String chain,
                                      @RequestParam(required = false) String region) {
        if (chain != null) {
            return supermarketRepository.findByChainIgnoreCase(chain).stream().map(mapper::toDto).toList();
        }
        if (region != null) {
            return supermarketRepository.findByRegionIgnoreCase(region).stream().map(mapper::toDto).toList();
        }
        return supermarketRepository.findAll().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/{id}")
    public SupermarketDto get(@PathVariable Long id) {
        return supermarketRepository.findById(id)
                .map(mapper::toDto)
                .orElseThrow(() -> new NotFoundException("Supermarket not found: " + id));
    }

    /** Distinct chain names, useful for a filter dropdown in the UI. */
    @GetMapping("/chains")
    public List<String> chains() {
        return supermarketRepository.findAll().stream()
                .map(s -> s.getChain())
                .distinct()
                .sorted()
                .toList();
    }
}
