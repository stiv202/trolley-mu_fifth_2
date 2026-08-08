package mu.trolley.config;

import lombok.RequiredArgsConstructor;
import mu.trolley.model.Price;
import mu.trolley.model.Product;
import mu.trolley.model.Supermarket;
import mu.trolley.repository.PriceRepository;
import mu.trolley.repository.ProductRepository;
import mu.trolley.repository.SupermarketRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Seeds the database on startup with ONLY real, verifiable data:
 *
 *  1) The 46 retail outlets listed on Mopri's own "Basket of Goods" page
 *     (mopri.govmu.org/basket-of-goods, fetched 19 Jul 2026) - the Ministry
 *     of Commerce & Consumer Protection's own current survey list,
 *     transcribed outlet-by-outlet. Chain, town and region were inferred
 *     from each outlet's name, since Mopri's page lists them as one string
 *     rather than separate fields.
 *
 *  2) Real, currently-published government MAXIMUM controlled prices for
 *     bread, rice, flour, onions and potatoes (~24 product/size variants),
 *     transcribed from mopri.govmu.org/controlled-products (pages 1-3,
 *     fetched 19 Jul 2026). These are legally-fixed ceiling prices under
 *     the Consumer Protection (Price and Supplies Control) Act, so they are
 *     uniform at every outlet nationwide by law - applying the same figure
 *     everywhere here is accurate, not a simplification.
 *
 * That's it. There is deliberately NO placeholder/estimated data for
 * dairy, meat, beverages, etc. here anymore - Mopri's fuller dataset for
 * those lives inside the app only (no public API), and brochure.mu /
 * piksou.com explicitly prohibit scraping in their robots.txt / Terms of
 * Service respectively. Real coverage for everything beyond these ~24
 * controlled items grows through:
 *
 *   - PriceImportService (POST /api/admin/prices/import) - a CSV upload
 *     that can both update existing products AND create new products/
 *     outlets on the fly, so a partnership with Mopri, PikSou, or a
 *     retailer can be plugged in without another code change.
 *   - ControlledPriceSyncService - keeps this seed data itself fresh
 *     automatically (monthly), independent of DataSeeder.
 *
 * See README.md "Keeping prices current in production" for the full picture.
 */
@Component
@RequiredArgsConstructor
@Order(1)
public class DataSeeder implements CommandLineRunner {

    private final SupermarketRepository supermarketRepository;
    private final ProductRepository productRepository;
    private final PriceRepository priceRepository;

    @Override
    public void run(String... args) {
        if (supermarketRepository.count() > 0) {
            return; // already seeded
        }

        List<Supermarket> supermarkets = seedSupermarkets();
        List<Product> products = seedControlledProducts();
        seedControlledPrices(supermarkets, products);
    }

    private void seedControlledPrices(List<Supermarket> supermarkets, List<Product> products) {
        for (Product product : products) {
            String key = product.getName() + "|" + product.getUnit();
            BigDecimal fixedPrice = CONTROLLED_PRICES.get(key);
            if (fixedPrice == null) continue;

            for (Supermarket supermarket : supermarkets) {
                priceRepository.save(Price.builder()
                        .product(product)
                        .supermarket(supermarket)
                        .amount(fixedPrice)
                        .currency("MUR")
                        .onPromotion(false)
                        .recordedDate(LocalDate.now())
                        .build());
            }
        }
    }

    private List<Supermarket> seedSupermarkets() {
        List<Supermarket> list = List.of(
                outlet("Carrefour City", "Carrefour City Helvetia", "Helvetia", "Central"),
                outlet("Carrefour", "Carrefour Phoenix", "Phoenix", "Central"),
                outlet("Cityway", "Cityway Brabant Street", "Port Louis", "Port Louis"),
                outlet("Dream Price", "Dream Price Beau Bassin", "Beau Bassin", "Central"),
                outlet("Dream Price", "Dream Price Chemin Grenier", "Chemin Grenier", "South"),
                outlet("Dream Price", "Dream Price Flacq", "Centre de Flacq", "East"),
                outlet("Dream Price", "Dream Price Magon Street", "Port Louis", "Port Louis"),
                outlet("Dream Price", "Dream Price Palma", "Palma", "Central"),
                outlet("Dream Price", "Dream Price Pamplemousses", "Pamplemousses", "North"),
                outlet("Dream Price", "Dream Price Petite Riviere", "Petite Riviere", "West"),
                outlet("Dream Price", "Dream Price Souillac", "Souillac", "South"),
                outlet("Dream Price", "Dream Price St Pierre", "St Pierre", "Central"),
                outlet("Dream Price", "Dream Price Vacoas", "Vacoas-Phoenix", "Central"),
                outlet("Dream Price", "Dream Price Vieux Moulin", "Vieux Moulin", "East"),
                outlet("Intermart", "Intermart Bagatelle", "Bagatelle, Moka", "Central"),
                outlet("Intermart", "Intermart Beau Bassin", "Beau Bassin", "Central"),
                outlet("Intermart", "Intermart Calodyne", "Calodyne", "North"),
                outlet("Intermart", "Intermart Curepipe", "Curepipe", "Central"),
                outlet("Intermart", "Intermart Grand Bay", "Grand Baie", "North"),
                outlet("Intermart", "Intermart Quatre Bornes", "Quatre Bornes", "Central"),
                outlet("Intermart", "Intermart Soflo Floreal", "Floreal", "Central"),
                outlet("King Savers", "King Savers Goodlands", "Goodlands", "North"),
                outlet("King Savers", "King Savers Mahebourg (Beau Vallon)", "Mahebourg", "South"),
                outlet("Lolo", "Lolo Hypermarket", "Mauritius", "Central"),
                outlet("London Way", "London Way Black River", "Riviere Noire (Black River)", "West"),
                outlet("London Way", "London Way London", "London, Moka", "Central"),
                outlet("London Way", "London Way Mahebourg", "Mahebourg", "South"),
                outlet("M. Savers", "M. Savers Bel-Air", "Bel Air", "East"),
                outlet("Savemart", "Savemart Nouvelle France", "Nouvelle France", "South"),
                outlet("Sik Yuen", "Sik Yuen", "Port Louis", "Port Louis"),
                outlet("Simla Supermarket", "Simla Supermarket (Bay Du Tombeau)", "Baie du Tombeau", "North"),
                outlet("Tangs Way", "Tangs Way Beau-Bassin", "Beau Bassin", "Central"),
                outlet("Winner's", "Winner's Boulet Rouge", "Boulet Rouge, Curepipe", "Central"),
                outlet("Winner's", "Winner's Candos", "Candos, Quatre Bornes", "Central"),
                outlet("Winner's", "Winner's Cascavelle", "Cascavelle", "West"),
                outlet("Winner's", "Winner's Chemin Grenier", "Chemin Grenier", "South"),
                outlet("Winner's", "Winner's Curepipe", "Curepipe", "Central"),
                outlet("Winner's", "Winner's La Source Flacq", "Centre de Flacq", "East"),
                outlet("Winner's", "Winner's Port Louis MHC", "Port Louis", "Port Louis"),
                outlet("Winner's", "Winner's Quatre Bornes (Boundary)", "Quatre Bornes", "Central"),
                outlet("Winner's", "Winner's Riv Du Rempart", "Riviere du Rempart", "North"),
                outlet("Winner's", "Winner's Roche Brunes", "Roches Brunes, Rose Hill", "Central"),
                outlet("Winner's", "Winner's Rose Belle", "Rose Belle", "South"),
                outlet("Winner's", "Winner's St Pierre", "St Pierre", "Central"),
                outlet("Winner's", "Winner's Triolet", "Triolet", "North"),
                outlet("Winner's", "Winner's Vacoas", "Vacoas-Phoenix", "Central")
        );

        return supermarketRepository.saveAll(list);
    }

    private Supermarket outlet(String chain, String outletName, String location, String region) {
        return Supermarket.builder()
                .chain(chain)
                .outletName(outletName)
                .location(location)
                .region(region)
                .build();
    }

    private List<Product> seedControlledProducts() {
        List<Product> list = List.of(
                product("Baguette (white wheaten flour)", null, "Bakery & Flour", "100g", true),
                product("Baguette (white wheaten flour)", null, "Bakery & Flour", "200g", true),
                product("Baguette (white wheaten flour)", null, "Bakery & Flour", "400g", true),
                product("Baguette (whole wheat flour)", null, "Bakery & Flour", "400g", true),
                product("Pain Maison", null, "Bakery & Flour", "100g", true),
                product("Pain Rond", null, "Bakery & Flour", "100g", true),
                product("Pain Moule", null, "Bakery & Flour", "200g", true),
                product("Pain Moule", null, "Bakery & Flour", "500g", true),
                product("Pain Moule", null, "Bakery & Flour", "1000g", true),
                product("Pain Moule", null, "Bakery & Flour", "1500g", true),
                product("Pain Moule", null, "Bakery & Flour", "2000g", true),
                product("Long Grain White Rice (Riz Ration)", null, "Grocery", "0.5kg", true),
                product("Long Grain White Rice (Riz Ration)", null, "Grocery", "2.5kg", true),
                product("Long Grain White Rice (Riz Ration)", null, "Grocery", "5kg", true),
                product("Long Grain White Rice (Riz Ration)", null, "Grocery", "25kg", true),
                product("Long Grain White Rice (Riz Ration)", null, "Grocery", "50kg", true),
                product("White Wheaten Flour", null, "Bakery & Flour", "0.5kg", true),
                product("White Wheaten Flour", null, "Bakery & Flour", "2.5kg", true),
                product("White Wheaten Flour", null, "Bakery & Flour", "25kg", true),
                product("White Wheaten Flour", null, "Bakery & Flour", "50kg", true),
                product("Wholewheat and Brown Flour", null, "Bakery & Flour", "0.5kg", true),
                product("Wholewheat and Brown Flour", null, "Bakery & Flour", "1kg", true),
                product("Wholewheat and Brown Flour", null, "Bakery & Flour", "25kg", true),
                product("Onions", "Local Produce", "Fruits & Vegetables", "1kg", true),
                product("Potatoes", "Local Produce", "Fruits & Vegetables", "1kg", true)
        );

        return productRepository.saveAll(list);
    }

    private Product product(String name, String brand, String category, String unit, boolean controlled) {
        return Product.builder()
                .name(name)
                .brand(brand)
                .category(category)
                .unit(unit)
                .priceControlled(controlled)
                .build();
    }

    private static final Map<String, BigDecimal> CONTROLLED_PRICES = Map.ofEntries(
            Map.entry("Baguette (white wheaten flour)|100g", BigDecimal.valueOf(2.70)),
            Map.entry("Baguette (white wheaten flour)|200g", BigDecimal.valueOf(5.40)),
            Map.entry("Baguette (white wheaten flour)|400g", BigDecimal.valueOf(10.80)),
            Map.entry("Baguette (whole wheat flour)|400g", BigDecimal.valueOf(10.80)),
            Map.entry("Pain Maison|100g", BigDecimal.valueOf(2.60)),
            Map.entry("Pain Rond|100g", BigDecimal.valueOf(2.60)),
            Map.entry("Pain Moule|200g", BigDecimal.valueOf(5.20)),
            Map.entry("Pain Moule|500g", BigDecimal.valueOf(13.00)),
            Map.entry("Pain Moule|1000g", BigDecimal.valueOf(26.00)),
            Map.entry("Pain Moule|1500g", BigDecimal.valueOf(39.00)),
            Map.entry("Pain Moule|2000g", BigDecimal.valueOf(52.00)),
            Map.entry("Long Grain White Rice (Riz Ration)|0.5kg", BigDecimal.valueOf(5.40)),
            Map.entry("Long Grain White Rice (Riz Ration)|2.5kg", BigDecimal.valueOf(28.00)),
            Map.entry("Long Grain White Rice (Riz Ration)|5kg", BigDecimal.valueOf(56.00)),
            Map.entry("Long Grain White Rice (Riz Ration)|25kg", BigDecimal.valueOf(270.00)),
            Map.entry("Long Grain White Rice (Riz Ration)|50kg", BigDecimal.valueOf(511.00)),
            Map.entry("White Wheaten Flour|0.5kg", BigDecimal.valueOf(4.85)),
            Map.entry("White Wheaten Flour|2.5kg", BigDecimal.valueOf(26.00)),
            Map.entry("White Wheaten Flour|25kg", BigDecimal.valueOf(242.50)),
            Map.entry("White Wheaten Flour|50kg", BigDecimal.valueOf(460.00)),
            Map.entry("Wholewheat and Brown Flour|0.5kg", BigDecimal.valueOf(4.00)),
            Map.entry("Wholewheat and Brown Flour|1kg", BigDecimal.valueOf(9.00)),
            Map.entry("Wholewheat and Brown Flour|25kg", BigDecimal.valueOf(200.00)),
            Map.entry("Onions|1kg", BigDecimal.valueOf(50.00)),
            Map.entry("Potatoes|1kg", BigDecimal.valueOf(50.00))
    );
}
