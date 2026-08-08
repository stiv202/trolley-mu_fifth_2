package mu.trolley.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public class AdminDtos {

    /** One row of an uploaded CSV. Header: outletName,productName,unit,price,onPromotion,regularPrice */
    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class PriceImportRow {
        private String outletName;
        private String productName;
        private String unit;
        private java.math.BigDecimal price;
        private Boolean onPromotion;
        private java.math.BigDecimal regularPrice;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ImportResult {
        private int rowsProcessed;
        private int pricesCreated;
        private int pricesUpdated;
        private int productsCreated;
        private int supermarketsCreated;
        private List<String> errors;
    }
}
