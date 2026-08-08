package mu.trolley.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import mu.trolley.model.Product;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

@Service
@Slf4j
public class ProductImageResolver {

    private HttpClient httpClient;
    private ObjectMapper objectMapper;

    private static final String USER_AGENT = "TrolleyMU/1.0 (contact@example.com)";

    // Stored all keys in strict lowercase to allow case-insensitive comparisons
    private static final Map<String, String> CATEGORY_ICONS = Map.of(
            "bakery & flour", "/icons/bakery.svg",
            "dairy & eggs", "/icons/dairy.svg",
            "fruits & vegetables", "/icons/produce.svg",
            "meat & fish", "/icons/meat.svg",
            "beverages", "/icons/beverages.svg",
            "household", "/icons/household.svg",
            "grocery", "/icons/grocery.svg"
    );

    public ProductImageResolver() {
    }

    private synchronized HttpClient getHttpClient() {
        if (this.httpClient == null) {
            try {
                this.httpClient = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(8))
                        .build();
            } catch (Throwable t) {
                System.err.println("CRITICAL: System networking environment blocked HttpClient: " + t.getMessage());
            }
        }
        return this.httpClient;
    }

    private synchronized ObjectMapper getObjectMapper() {
        if (this.objectMapper == null) {
            try {
                this.objectMapper = new ObjectMapper();
            } catch (Throwable t) {
                System.err.println("CRITICAL: Jackson library initialization failed: " + t.getMessage());
            }
        }
        return this.objectMapper;
    }

    public String resolve(Product product) {
        if (isGenericOrLocal(product)) {
            return iconFor(product);
        }
        String realPhoto = lookupOpenFoodFacts(product);
        return realPhoto != null ? realPhoto : iconFor(product);
    }

    // Now case-insensitive
    public String iconFor(Product product) {
        if (product.getCategory() == null) {
            return "/icons/grocery.svg";
        }
        String normalizedCategory = product.getCategory().trim().toLowerCase();
        return CATEGORY_ICONS.getOrDefault(normalizedCategory, "/icons/grocery.svg");
    }

    // Handled safely regardless of incoming string casing styles
    private boolean isGenericOrLocal(Product product) {
        if (Boolean.TRUE.equals(product.getPriceControlled())) return true;

        String brand = product.getBrand();
        if (brand == null) return true;

        String normalizedBrand = brand.trim().toLowerCase();
        return normalizedBrand.equals("local produce")
                || normalizedBrand.equals("local brand")
                || normalizedBrand.equals("local farm")
                || normalizedBrand.equals("local poultry")
                || normalizedBrand.equals("local catch")
                || normalizedBrand.equals("local bakery")
                || normalizedBrand.equals("imported");
    }

    private String lookupOpenFoodFacts(Product product) {
        HttpClient client = getHttpClient();
        ObjectMapper mapper = getObjectMapper();

        if (client == null || mapper == null) {
            return null;
        }

        try {
            // Clean and merge text criteria to ensure safe URL parameters
            String brandStr = product.getBrand() != null ? product.getBrand().trim() : "";
            String nameStr = product.getName() != null ? product.getName().trim() : "";

            String combinedQuery = (brandStr + " " + nameStr).trim().toLowerCase();
            if (combinedQuery.isEmpty()) return null;

            String query = URLEncoder.encode(combinedQuery, StandardCharsets.UTF_8);
            String url = "https://world.openfoodfacts.org/cgi/search.pl?search_terms=" + query
                    + "&search_simple=1&action=process&json=1&page_size=1";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.debug("Open Food Facts returned {} for '{}'", response.statusCode(), product.getName());
                return null;
            }

            var root = mapper.readTree(response.body());
            var products = root.path("products");
            if (!products.isArray() || products.isEmpty()) return null;

            var first = products.get(0);
            String imageUrl = first.path("image_front_url").asText(null);
            if (imageUrl == null || imageUrl.isBlank()) {
                imageUrl = first.path("image_url").asText(null);
            }
            return (imageUrl == null || imageUrl.isBlank()) ? null : imageUrl;

        } catch (Exception e) {
            log.debug("Open Food Facts lookup failed for '{}': {}", product.getName(), e.getMessage());
            return null;
        }
    }
}
