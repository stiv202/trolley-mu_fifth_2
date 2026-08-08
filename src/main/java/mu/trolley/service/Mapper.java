package mu.trolley.service;

import mu.trolley.dto.Dtos.*;
import mu.trolley.model.*;
import org.springframework.stereotype.Component;

@Component
public class Mapper {

    public SupermarketDto toDto(Supermarket s) {
        return SupermarketDto.builder()
                .id(s.getId())
                .chain(s.getChain())
                .outletName(s.getOutletName())
                .location(s.getLocation())
                .region(s.getRegion())
                .address(s.getAddress())
                .latitude(s.getLatitude())
                .longitude(s.getLongitude())
                .website(s.getWebsite())
                .build();
    }

    public ProductDto toDto(Product p) {
        return ProductDto.builder()
                .id(p.getId())
                .name(p.getName())
                .brand(p.getBrand())
                .category(p.getCategory())
                .unit(p.getUnit())
                .barcode(p.getBarcode())
                .imageUrl(p.getImageUrl())
                .priceControlled(p.getPriceControlled())
                .build();
    }

    public PriceQuoteDto toDto(Price price) {
        Supermarket s = price.getSupermarket();
        return PriceQuoteDto.builder()
                .supermarketId(s.getId())
                .supermarketOutletName(s.getOutletName())
                .chain(s.getChain())
                .amount(price.getAmount())
                .currency(price.getCurrency())
                .onPromotion(price.getOnPromotion())
                .regularPrice(price.getRegularPrice())
                .recordedDate(price.getRecordedDate())
                .build();
    }

    public BasketItemDto toDto(BasketItem item) {
        return BasketItemDto.builder()
                .id(item.getId())
                .product(toDto(item.getProduct()))
                .quantity(item.getQuantity())
                .build();
    }

    public BasketDto toDto(Basket basket) {
        return BasketDto.builder()
                .id(basket.getId())
                .name(basket.getName())
                .ownerEmail(basket.getOwnerEmail())
                .items(basket.getItems().stream().map(this::toDto).toList())
                .build();
    }
}
