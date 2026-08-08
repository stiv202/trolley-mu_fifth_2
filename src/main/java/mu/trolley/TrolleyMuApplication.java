package mu.trolley;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Trolley-MU: a grocery price comparison app for Mauritius.
 * Lets users search products, compare prices across supermarkets,
 * and build a basket to see which supermarket is cheapest overall —
 * conceptually similar to trolley.co.uk / the government's Mopri app,
 * built independently on Spring Boot.
 */
@SpringBootApplication
@EnableScheduling
@ComponentScan(basePackages = "mu.trolley")
@EnableJpaRepositories(basePackages = "mu.trolley.repository")
public class TrolleyMuApplication {
    public static void main(String[] args) {
        SpringApplication.run(TrolleyMuApplication.class, args);
    }
}
