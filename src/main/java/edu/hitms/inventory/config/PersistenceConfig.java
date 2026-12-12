package edu.hitms.inventory.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import edu.hitms.inventory.service.InventoryService;
import edu.hitms.inventory.service.PersistenceService;

/**
 * Configuration for JSON file persistence.
 * Wires PersistenceService with InventoryService and loads state on startup.
 */
@Configuration
public class PersistenceConfig {

    private static final Logger log = LoggerFactory.getLogger(PersistenceConfig.class);

    /**
     * Connects PersistenceService to InventoryService after both are constructed.
     * This breaks the circular dependency: InventoryService needs PersistenceService
     * for save-after-mutation, PersistenceService needs InventoryService for state access.
     */
    @Bean
    CommandLineRunner persistenceInitializer(InventoryService inventoryService, PersistenceService persistenceService) {
        return args -> {
            // Wire the services together
            inventoryService.setPersistenceService(persistenceService);

            // Load persisted state on startup
            try {
                inventoryService.loadPersistedState();
            } catch (Exception e) {
                log.error("Failed to load persisted state on startup: {}", e.getMessage(), e);
                // Application continues with empty inventory; admin can investigate
            }
        };
    }
}