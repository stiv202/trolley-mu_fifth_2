package mu.trolley.service;

import com.opencsv.CSVReader;
import lombok.RequiredArgsConstructor;
import mu.trolley.dto.AdminDtos.ImportResult;
import mu.trolley.model.ImportLogEntry;
import mu.trolley.model.Price;
import mu.trolley.model.Product;
import mu.trolley.model.Supermarket;
import mu.trolley.repository.ImportLogRepository;
import mu.trolley.repository.PriceRepository;
import mu.trolley.repository.ProductRepository;
import mu.trolley.repository.SupermarketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Core CSV price-import logic, shared by two entry points:
 *  - AdminController's POST /api/admin/prices/import (manual HTTP upload)
 *  - EmailImportWatcherService (automatic, polls an inbox for attachments)
 *
 * Can both update existing prices AND create new products/outlets on the
 * fly - that's what makes this the actual landing spot for data coming out
 * of a Mopri or PikSou partnership: those sources cover products and
 * outlets that don't exist in the app's starting ~24 controlled-price
 * catalog, so the importer has to be able to grow the catalog itself, not
 * just update prices on rows that already exist.
 *
 * Expected CSV header (case-insensitive), only outletName/productName/unit/price
 * are required - everything else is only used the first time a given
 * outlet or product is seen, to create it:
 *
 *   outletName,chain,location,region,productName,brand,category,unit,priceControlled,price,onPromotion,regularPrice
 *
 * - If outletName matches an existing Supermarket, chain/location/region are
 *   ignored (the existing row is used as-is). If it doesn't match, a new
 *   Supermarket is created from chain/location/region (falling back to the
 *   outlet name / "Unknown" if left blank).
 * - If productName+unit matches an existing Product, brand/category/
 *   priceControlled are ignored. If not, a new Product is created (category
 *   falls back to "Grocery" if left blank) and its image is resolved via
 *   ProductImageResolver immediately, same as the startup seed.
 * - onPromotion/regularPrice are optional; leave blank for a regular price.
 *
 * Every import (successful or not) is recorded via ImportLogRepository so
 * GET /api/admin/imports can answer "did this week's email actually load?"
 */
@Service
@RequiredArgsConstructor
public class PriceImportService {

    private final SupermarketRepository supermarketRepository;
    private final ProductRepository productRepository;
    private final PriceRepository priceRepository;
    private final ProductImageResolver imageResolver;
    private final ImportLogRepository importLogRepository;

    @Transactional
    public ImportResult importCsv(MultipartFile file) throws Exception {
        ImportResult result = importCsv(file.getInputStream());
        logImport("http-upload", null, file.getOriginalFilename(), result);
        return result;
    }

    /**
     * Same as importCsv(MultipartFile) but logs against an email source
     * instead — used by EmailImportWatcherService.
     */
    @Transactional
    public ImportResult importCsv(InputStream inputStream, String emailSender, String emailSubject, String fileName)
            throws Exception {
        ImportResult result = importCsv(inputStream);
        logImport("email:" + emailSender, emailSubject, fileName, result);
        return result;
    }

    /** Core parsing/upsert logic, with no knowledge of where the stream came from. */
    private ImportResult importCsv(InputStream inputStream) throws Exception {
        List<String> errors = new ArrayList<>();
        int pricesCreated = 0;
        int pricesUpdated = 0;
        int productsCreated = 0;
        int supermarketsCreated = 0;
        int rowsProcessed = 0;

        List<Supermarket> supermarkets = new ArrayList<>(supermarketRepository.findAll());
        List<Product> products = new ArrayList<>(productRepository.findAll());

        try (Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8);
             CSVReader csvReader = new CSVReader(reader)) {

            String[] header = csvReader.readNext();
            if (header == null) {
                errors.add("CSV file is empty");
                return emptyResult(errors);
            }

            int colOutlet = indexOf(header, "outletName");
            int colChain = indexOf(header, "chain");
            int colLocation = indexOf(header, "location");
            int colRegion = indexOf(header, "region");
            int colProduct = indexOf(header, "productName");
            int colBrand = indexOf(header, "brand");
            int colCategory = indexOf(header, "category");
            int colUnit = indexOf(header, "unit");
            int colControlled = indexOf(header, "priceControlled");
            int colPrice = indexOf(header, "price");
            int colPromo = indexOf(header, "onPromotion");
            int colRegular = indexOf(header, "regularPrice");

            if (colOutlet < 0 || colProduct < 0 || colUnit < 0 || colPrice < 0) {
                errors.add("Header must include at least: outletName, productName, unit, price");
                return emptyResult(errors);
            }

            String[] row;
            int lineNum = 1;
            while ((row = csvReader.readNext()) != null) {
                lineNum++;
                rowsProcessed++;
                try {
                    String outletName = cell(row, colOutlet);
                    String productName = cell(row, colProduct);
                    String unit = cell(row, colUnit);
                    BigDecimal price = new BigDecimal(cell(row, colPrice));
                    boolean onPromotion = Boolean.parseBoolean(cell(row, colPromo));
                    String regularStr = cell(row, colRegular);
                    BigDecimal regularPrice = regularStr.isBlank() ? null : new BigDecimal(regularStr);

                    if (outletName.isBlank() || productName.isBlank() || unit.isBlank()) {
                        errors.add("Line " + lineNum + ": outletName, productName and unit cannot be blank");
                        continue;
                    }

                    Optional<Supermarket> existingOutlet = supermarkets.stream()
                            .filter(s -> s.getOutletName().equalsIgnoreCase(outletName))
                            .findFirst();

                    Supermarket supermarket;
                    if (existingOutlet.isPresent()) {
                        supermarket = existingOutlet.get();
                    } else {
                        String chain = orDefault(cell(row, colChain), outletName);
                        String location = orDefault(cell(row, colLocation), "Unknown");
                        String region = orDefault(cell(row, colRegion), "Unknown");
                        supermarket = supermarketRepository.save(Supermarket.builder()
                                .chain(chain)
                                .outletName(outletName)
                                .location(location)
                                .region(region)
                                .build());
                        supermarkets.add(supermarket);
                        supermarketsCreated++;
                    }

                    Optional<Product> existingProduct = products.stream()
                            .filter(p -> p.getName().equalsIgnoreCase(productName)
                                    && String.valueOf(p.getUnit()).equalsIgnoreCase(unit))
                            .findFirst();

                    Product product;
                    if (existingProduct.isPresent()) {
                        product = existingProduct.get();
                    } else {
                        String brand = cell(row, colBrand);
                        String category = orDefault(cell(row, colCategory), "Grocery");
                        boolean controlled = Boolean.parseBoolean(cell(row, colControlled));

                        Product newProduct = Product.builder()
                                .name(productName)
                                .brand(brand.isBlank() ? null : brand)
                                .category(category)
                                .unit(unit)
                                .priceControlled(controlled)
                                .build();
                        newProduct.setImageUrl(imageResolver.resolve(newProduct));

                        product = productRepository.save(newProduct);
                        products.add(product);
                        productsCreated++;
                    }

                    boolean isNewPrice = upsertPrice(product, supermarket, price, onPromotion, regularPrice);
                    if (isNewPrice) pricesCreated++; else pricesUpdated++;

                } catch (Exception rowEx) {
                    errors.add("Line " + lineNum + ": " + rowEx.getMessage());
                }
            }
        }

        return ImportResult.builder()
                .rowsProcessed(rowsProcessed)
                .pricesCreated(pricesCreated)
                .pricesUpdated(pricesUpdated)
                .productsCreated(productsCreated)
                .supermarketsCreated(supermarketsCreated)
                .errors(errors)
                .build();
    }

    private void logImport(String source, String subject, String fileName, ImportResult result) {
        String errorSummary = result.getErrors() == null || result.getErrors().isEmpty()
                ? null
                : String.join("; ", result.getErrors().subList(0, Math.min(10, result.getErrors().size())));

        importLogRepository.save(ImportLogEntry.builder()
                .source(source)
                .subject(subject)
                .fileName(fileName)
                .success(result.getErrors() == null || result.getErrors().isEmpty())
                .rowsProcessed(result.getRowsProcessed())
                .pricesCreated(result.getPricesCreated())
                .pricesUpdated(result.getPricesUpdated())
                .productsCreated(result.getProductsCreated())
                .supermarketsCreated(result.getSupermarketsCreated())
                .errorSummary(errorSummary)
                .build());
    }

    private boolean upsertPrice(Product product, Supermarket supermarket, BigDecimal price,
                                 boolean onPromotion, BigDecimal regularPrice) {
        List<Price> existing = priceRepository
                .findByProduct_IdAndSupermarket_IdOrderByRecordedDateAsc(product.getId(), supermarket.getId());

        boolean updatedToday = existing.stream().anyMatch(p -> p.getRecordedDate().equals(LocalDate.now()));

        priceRepository.save(Price.builder()
                .product(product)
                .supermarket(supermarket)
                .amount(price)
                .currency("MUR")
                .onPromotion(onPromotion)
                .regularPrice(regularPrice)
                .recordedDate(LocalDate.now())
                .build());

        return !updatedToday;
    }

    private String cell(String[] row, int col) {
        return (col >= 0 && col < row.length && row[col] != null) ? row[col].trim() : "";
    }

    private String orDefault(String value, String fallback) {
        return value.isBlank() ? fallback : value;
    }

    private int indexOf(String[] header, String columnName) {
        for (int i = 0; i < header.length; i++) {
            if (header[i].trim().equalsIgnoreCase(columnName)) return i;
        }
        return -1;
    }

    private ImportResult emptyResult(List<String> errors) {
        return ImportResult.builder()
                .rowsProcessed(0).pricesCreated(0).pricesUpdated(0)
                .productsCreated(0).supermarketsCreated(0)
                .errors(errors).build();
    }
}
