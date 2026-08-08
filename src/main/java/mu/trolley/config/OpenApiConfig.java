package mu.trolley.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI trolleyMuOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Trolley-MU API")
                .description("Grocery price comparison across Mauritius supermarkets")
                .version("1.0.0")
                .contact(new Contact().name("Trolley-MU")));
    }
}
