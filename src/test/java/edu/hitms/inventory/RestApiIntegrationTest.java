package edu.hitms.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;

import edu.hitms.inventory.dto.ProductRequest;
import edu.hitms.inventory.dto.RestockRequestCreate;
import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.service.InventoryService;

/** Full MockMvc integration coverage for every required REST API + static root. */
@SpringBootTest
@AutoConfigureMockMvc
class RestApiIntegrationTest {

    /**
     * Persistence in an isolated temporary directory; tests never read or
     * modify the real project data directory.
     */
    @TempDir
    static Path tempDataDirectory;

    @DynamicPropertySource
    static void testDataDirectory(DynamicPropertyRegistry registry) {
        registry.add("inventory.data-directory", () -> tempDataDirectory.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InventoryService inventoryService;

    @BeforeEach
    void resetInventoryAndSettings() {
        // Cancel pending restocks first; then remove products; reset real service state.
        while (inventoryService.getPendingRestockRequestCount() > 0) {
            inventoryService.removeNextRestockRequest();
        }
        List<Product> products = inventoryService.getProductList();
        for (Product product : products) {
            inventoryService.deleteProduct(product.getProductId());
        }
        inventoryService.setInventorySettings(new InventorySettings(10, 30));
    }

    // ------------------------------ Products ------------------------------

    @Test
    void productManagementAllEndpointsJsonAndSuccessfulStatusCodes() throws Exception {
        ProductRequest createRequest = productRequest(
                "P1", "Rice", "Food", 5, "12.50", "Local Supplier", LocalDate.now().plusDays(10));
        ProductRequest updateRequest = productRequest(
                "P1", "Rice", "Groceries", 8, "13.75", null, LocalDate.now().plusDays(10));

        // POST /api/products
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.productId").value("P1"))
                .andExpect(jsonPath("$.productName").value("Rice"))
                .andExpect(jsonPath("$.category").value("Food"))
                .andExpect(jsonPath("$.quantity").value(5))
                .andExpect(jsonPath("$.unitPrice").value(12.50))
                .andExpect(jsonPath("$.supplierName").value("Local Supplier"))
                .andExpect(jsonPath("$.expiryDate").exists())
                .andExpect(jsonPath("$.expiryStatus").exists())
                .andExpect(jsonPath("$.stockStatus").exists())
                .andExpect(jsonPath("$.remainingDays").exists())
                .andExpect(jsonPath("$.expired").exists());

        // GET /api/products
        mockMvc.perform(get("/api/products").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("P1"));

        // GET /api/products/{id}
        mockMvc.perform(get("/api/products/P1").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value("P1"))
                .andExpect(jsonPath("$.productName").value("Rice"));

        // GET /api/products/search?name=
        mockMvc.perform(get("/api/products/search").param("name", "rI").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("P1"));
        mockMvc.perform(get("/api/products/search").param("name", "not found").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // PUT /api/products/{id}; immutable id matching path.
        mockMvc.perform(put("/api/products/P1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value("P1"))
                .andExpect(jsonPath("$.productName").value("Rice"))
                .andExpect(jsonPath("$.category").value("Groceries"))
                .andExpect(jsonPath("$.quantity").value(8))
                .andExpect(jsonPath("$.unitPrice").value(13.75))
                .andExpect(jsonPath("$.supplierName").value(org.hamcrest.Matchers.nullValue()));

        // Verify backend state follows response.
        assertEquals(8, inventoryService.findProductById("P1").getQuantity());
        assertEquals("Groceries", inventoryService.findProductById("P1").getCategory());
        assertEquals(new BigDecimal("13.75"), inventoryService.findProductById("P1").getUnitPrice());

        // DELETE /api/products/{id}
        mockMvc.perform(delete("/api/products/P1").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.message").value(
                        "Product deleted: P1; associated pending restock requests removed"));
        mockMvc.perform(get("/api/products/P1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("product not found: P1"));
    }

    @Test
    void productValidationDuplicateMissingAndConflictStatusCodes() throws Exception {
        ProductRequest valid = productRequest(
                "P1", "Rice", "Food", 5, "10", null, LocalDate.now().plusDays(3));
        postProduct(valid).andExpect(status().isCreated());

        // Duplicate product ID => 409, original remains unchanged.
        ProductRequest duplicate = productRequest(
                "P1", "Duplicate", "Other", 999, "1", null, LocalDate.now().plusDays(1));
        postProduct(duplicate)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("productId already exists: P1"));
        assertEquals("Rice", inventoryService.findProductById("P1").getProductName());
        assertEquals(5, inventoryService.findProductById("P1").getQuantity());

        // Invalid fields => 400 + meaningful JSON error; no bad product inserted.
        ProductRequest invalidBlank = productRequest(
                "BAD", " ", "Food", 1, "10", null, LocalDate.now());
        postProduct(invalidBlank).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("productName must not be null or blank"));

        ProductRequest invalidNegativeQuantity = productRequest(
                "BAD", "Name", "Food", -1, "10", null, LocalDate.now());
        postProduct(invalidNegativeQuantity).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("quantity must not be negative"));

        ProductRequest invalidPrice = productRequest(
                "BAD", "Name", "Food", 1, "-0.01", null, LocalDate.now());
        postProduct(invalidPrice).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("unitPrice must not be negative"));

        ProductRequest invalidExpiry = productRequest(
                "BAD", "Name", "Food", 1, "10", null, null);
        postProduct(invalidExpiry).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("expiryDate must not be null"));

        // Invalid update validates all fields before modifying existing product.
        ProductRequest invalidUpdate = productRequest(
                "P1", "Changed", "Changed", 1, "1", null, LocalDate.now().plusDays(1));
        // Construct invalid JSON directly to force service rejection before mutation.
        String invalidJson = json(invalidUpdate).replace("\"quantity\":1", "\"quantity\":-1");
        mockMvc.perform(put("/api/products/P1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());
        assertEquals("Rice", inventoryService.findProductById("P1").getProductName());

        // Missing product checks.
        mockMvc.perform(get("/api/products/MISSING")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/products/MISSING")).andExpect(status().isNotFound());
        ProductRequest missingUpdate = productRequest(
                "MISSING", "Name", "Food", 1, "1", null, LocalDate.now());
        mockMvc.perform(put("/api/products/MISSING")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(missingUpdate)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("product not found: MISSING"));
    }

    @Test
    void invalidJsonInvalidDatesInvalidIntegersAndMissingRequiredInputReturn400() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists());

        String validJson = json(productRequest(
                "P1", "Name", "Food", 1, "1", null, LocalDate.now().plusDays(1)));
        String invalidDateJson = validJson.replace(
                "\"expiryDate\":\"" + LocalDate.now().plusDays(1) + "\"",
                "\"expiryDate\":\"not-a-date\"");
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(invalidDateJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        String invalidIntegerJson = validJson.replace("\"quantity\":1", "\"quantity\":1.5");
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(invalidIntegerJson))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        mockMvc.perform(get("/api/products/search").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());
    }

    // -------------------------------- Expiry --------------------------------

    @Test
    void allExpiryEndpointsUseBackendSharedClassificationAndExpiryOrder() throws Exception {
        LocalDate today = LocalDate.now();
        inventoryService.addProduct(product("SAFE", today.plusDays(31))); // expiryWarningDays=30
        inventoryService.addProduct(product("NEAR", today.plusDays(1)));
        inventoryService.addProduct(product("TODAY", today));
        inventoryService.addProduct(product("EXPIRED", today.minusDays(1)));

        // GET /api/expiry
        mockMvc.perform(get("/api/expiry").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].productId").value("EXPIRED"))
                .andExpect(jsonPath("$[0].expiryStatus").value("EXPIRED"))
                .andExpect(jsonPath("$[0].remainingDays").value(-1))
                .andExpect(jsonPath("$[0].expired").value(true))
                .andExpect(jsonPath("$[1].productId").value("TODAY")) // ID tie-breaker; ordered by productId within same date
                .andExpect(jsonPath("$[1].expiryStatus").value("EXPIRES_TODAY"))
                .andExpect(jsonPath("$[1].remainingDays").value(0))
                .andExpect(jsonPath("$[1].expired").value(false))
                .andExpect(jsonPath("$[2].productId").value("NEAR"))
                .andExpect(jsonPath("$[2].expiryStatus").value("NEAR_EXPIRY"))
                .andExpect(jsonPath("$[3].productId").value("SAFE"))
                .andExpect(jsonPath("$[3].expiryStatus").value("SAFE"));

        // GET /api/expiry/earliest uses PriorityQueue.peek; no removal.
        mockMvc.perform(get("/api/expiry/earliest").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productId").value("EXPIRED"))
                .andExpect(jsonPath("$.expiryStatus").value("EXPIRED"));
        assertEquals(4, inventoryService.getProductList().size()); // nothing polled

        // GET /api/expiry/expired
        mockMvc.perform(get("/api/expiry/expired").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("EXPIRED"))
                .andExpect(jsonPath("$[0].expiryStatus").value("EXPIRED"));

        // GET /api/expiry/near-expiry excludes expired/today/safe.
        mockMvc.perform(get("/api/expiry/near-expiry").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("NEAR"))
                .andExpect(jsonPath("$[0].expiryStatus").value("NEAR_EXPIRY"));
    }

    @Test
    void expiryEndpointsHandleEmptyInventoryGracefully() throws Exception {
        mockMvc.perform(get("/api/expiry")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/expiry/earliest"))
                .andExpect(status().isOk())
                .andExpect(content().string("null"));
        mockMvc.perform(get("/api/expiry/expired")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/expiry/near-expiry")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    // --------------------------------- Stock ---------------------------------

    @Test
    void stockEndpointsShareStockClassificationAndKeepOutOfStockSeparate() throws Exception {
        inventoryService.setLowStockThreshold(10);
        inventoryService.addProduct(productWithQuantity("OUT", 0));
        inventoryService.addProduct(productWithQuantity("LOW-1", 1));
        inventoryService.addProduct(productWithQuantity("LOW-10", 10));
        inventoryService.addProduct(productWithQuantity("IN-11", 11));

        mockMvc.perform(get("/api/stock/low").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].productId").value("LOW-1"))
                .andExpect(jsonPath("$[0].stockStatus").value("LOW_STOCK"))
                .andExpect(jsonPath("$[1].productId").value("LOW-10"))
                .andExpect(jsonPath("$[1].stockStatus").value("LOW_STOCK"));
        mockMvc.perform(get("/api/stock/out-of-stock").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productId").value("OUT"))
                .andExpect(jsonPath("$[0].stockStatus").value("OUT_OF_STOCK"));
        assertEquals(4, inventoryService.getProductList().size()); // read-only monitoring mutated nothing
    }

    @Test
    void stockEndpointsReturnEmptyListsForEmptyInventoryAndZeroThreshold() throws Exception {
        mockMvc.perform(get("/api/stock/low")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/stock/out-of-stock")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        inventoryService.setLowStockThreshold(0);
        inventoryService.addProduct(productWithQuantity("OUT", 0));
        inventoryService.addProduct(productWithQuantity("IN", 1));
        mockMvc.perform(get("/api/stock/low")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    // -------------------------------- Restock --------------------------------

    @Test
    void restockManagementEndpointsFifoCreationNextProcessingAndValidation() throws Exception {
        inventoryService.addProduct(productWithQuantity("P1", 1));
        inventoryService.addProduct(productWithQuantity("P2", 0));

        // POST /api/restock R1 then R2; FIFO received order, automatic requestDate.
        postRestock("R1", "P1", 2).andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.requestId").value("R1"))
                .andExpect(jsonPath("$.productId").value("P1"))
                .andExpect(jsonPath("$.requestedQuantity").value(2))
                .andExpect(jsonPath("$.requestDate").exists());
        postRestock("R2", "P2", 3).andExpect(status().isCreated());

        // GET /api/restock + /api/restock/next.
        mockMvc.perform(get("/api/restock").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].requestId").value("R1"))
                .andExpect(jsonPath("$[1].requestId").value("R2"));
        mockMvc.perform(get("/api/restock/next").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("R1"));
        assertEquals(2, inventoryService.getPendingRestockRequestCount()); // peek did not remove

        // POST /api/restock/process; oldest first; quantity increased + inventory refreshed.
        mockMvc.perform(post("/api/restock/process").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(true))
                .andExpect(jsonPath("$.restockRequest.requestId").value("R1"))
                .andExpect(jsonPath("$.message").value(
                        "Oldest restock request processed; product quantity increased; inventory/dashboard refreshed"));
        assertEquals(3, inventoryService.findProductById("P1").getQuantity());
        assertEquals("R2", inventoryService.peekRestockRequest().getRequestId());

        // Process second; no newer bypass; separate product receives quantity.
        mockMvc.perform(post("/api/restock/process")).andExpect(status().isOk())
                .andExpect(jsonPath("$.restockRequest.requestId").value("R2"));
        assertEquals(3, inventoryService.findProductById("P2").getQuantity());

        // Empty queue + invalid + duplicate + unknown product checks.
        mockMvc.perform(get("/api/restock/next")).andExpect(status().isOk()).andExpect(content().string("null"));
        mockMvc.perform(post("/api/restock/process"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(false))
                .andExpect(jsonPath("$.restockRequest").value(org.hamcrest.Matchers.nullValue()));

        postRestock("R3", "P1", 0).andExpect(status().isBadRequest());
        postRestock("R3", "P1", -1).andExpect(status().isBadRequest());
        postRestock("R3", "P1", Integer.MIN_VALUE).andExpect(status().isBadRequest());
        postRestock("R3", "MISSING", 1).andExpect(status().isNotFound());
        postRestock("R3", "P1", 1).andExpect(status().isCreated());
        postRestock("R3", "P1", 1).andExpect(status().isBadRequest()); // duplicate restock request ID
        // Product id missing check for restock product.
        postRestock("R4", " ", 1).andExpect(status().isBadRequest());
    }

    @Test
    void restockRejectsMalformedFractionalNonNumericAndMissingQuantity() throws Exception {
        inventoryService.addProduct(productWithQuantity("P1", 1));
        String valid = json(new RestockRequestCreate("R1", "P1", 1));

        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON)
                        .content(valid.replace("\"requestedQuantity\":1", "\"requestedQuantity\":1.5")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON)
                        .content(valid.replace("\"requestedQuantity\":1", "\"requestedQuantity\":\"many\"")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON)
                        .content(valid.replace("\"requestedQuantity\":1", "\"requestedQuantity\":\"1\"")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON)
                        .content(valid.replace("\"requestedQuantity\":1", "\"requestedQuantity\":null")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON)
                        .content(valid.replace(",\"requestedQuantity\":1", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void restockProcessingOverflowReturnsConflictWithoutChangingQuantityOrOrder() throws Exception {
        inventoryService.addProduct(productWithQuantity("P1", Integer.MAX_VALUE));
        inventoryService.addProduct(productWithQuantity("P2", 0));
        postRestock("OLDER-BLOCKED", "P1", 1).andExpect(status().isCreated());
        postRestock("NEWER-READY", "P2", 1).andExpect(status().isCreated());

        mockMvc.perform(post("/api/restock/process"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("would overflow integer quantity")));
        assertEquals(Integer.MAX_VALUE, inventoryService.findProductById("P1").getQuantity());
        assertEquals(List.of("OLDER-BLOCKED", "NEWER-READY"), inventoryService.getRestockRequests().stream()
                .map(request -> request.getRequestId()).toList());
    }

    // ------------------------------- Dashboard -------------------------------

    @Test
    void dashboardReturnsRealSeparateExpiryStockAndRestockCounts() throws Exception {
        LocalDate today = LocalDate.now();
        inventoryService.setLowStockThreshold(10);
        inventoryService.setExpiryWarningDays(30);

        inventoryService.addProduct(new Product("EXPIRED", "A", "C", 0, BigDecimal.ONE, null, today.minusDays(1)));
        inventoryService.addProduct(new Product("TODAY", "B", "C", 5, BigDecimal.ONE, null, today));
        inventoryService.addProduct(new Product("NEAR", "C", "C", 10, BigDecimal.ONE, null, today.plusDays(1)));
        inventoryService.addProduct(new Product("SAFE", "D", "C", 11, BigDecimal.ONE, null, today.plusDays(31)));
        inventoryService.createRestockRequest("R1", "EXPIRED", 1);

        mockMvc.perform(get("/api/dashboard").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").value(4))
                .andExpect(jsonPath("$.expired").value(1))
                .andExpect(jsonPath("$.expiresToday").value(1))
                .andExpect(jsonPath("$.nearExpiry").value(1))
                .andExpect(jsonPath("$.safe").value(1))
                .andExpect(jsonPath("$.outOfStock").value(1))
                .andExpect(jsonPath("$.lowStock").value(2))
                .andExpect(jsonPath("$.inStock").value(1))
                .andExpect(jsonPath("$.pendingRestockRequests").value(1));
    }

    @Test
    void dashboardEmptyInventoryReturnsRealZeroCounts() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").value(0))
                .andExpect(jsonPath("$.expired").value(0))
                .andExpect(jsonPath("$.expiresToday").value(0))
                .andExpect(jsonPath("$.nearExpiry").value(0))
                .andExpect(jsonPath("$.safe").value(0))
                .andExpect(jsonPath("$.outOfStock").value(0))
                .andExpect(jsonPath("$.lowStock").value(0))
                .andExpect(jsonPath("$.inStock").value(0))
                .andExpect(jsonPath("$.pendingRestockRequests").value(0));
    }

    // -------------------------------- Settings --------------------------------

    @Test
    void settingsEndpointsReadReplaceValidateAndAffectMonitoringCalculations() throws Exception {
        mockMvc.perform(get("/api/settings").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockThreshold").value(10))
                .andExpect(jsonPath("$.expiryWarningDays").value(30));

        mockMvc.perform(put("/api/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":4,\"expiryWarningDays\":12}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockThreshold").value(4))
                .andExpect(jsonPath("$.expiryWarningDays").value(12));
        mockMvc.perform(get("/api/settings"))
                .andExpect(jsonPath("$.lowStockThreshold").value(4))
                .andExpect(jsonPath("$.expiryWarningDays").value(12));

        // Configured thresholds really drive shared backend classification.
        inventoryService.addProduct(productWithQuantity("P1", 4));
        mockMvc.perform(get("/api/stock/low")).andExpect(jsonPath("$.length()").value(1));
        // With threshold 4, P1 is low; service inspect confirms boundary.
        assertEquals(InventoryService.StockStatus.LOW_STOCK, inventoryService.calculateStockStatus(
                inventoryService.findProductById("P1")));

        // Reject negative + fractional + non-numeric + missing; current valid settings remain unchanged.
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":-1,\"expiryWarningDays\":12}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":1.5,\"expiryWarningDays\":12}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":\"many\",\"expiryWarningDays\":12}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":4}"))
                .andExpect(status().isBadRequest());
        assertEquals(4, inventoryService.getInventorySettings().getLowStockThreshold());
        assertEquals(12, inventoryService.getInventorySettings().getExpiryWarningDays());
    }

    @Test
    void settingsRejectInvalidUpdateBeforeChangingEitherThreshold() throws Exception {
        inventoryService.setInventorySettings(new InventorySettings(4, 12));
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lowStockThreshold\":8,\"expiryWarningDays\":-1}"))
                .andExpect(status().isBadRequest());
        assertEquals(4, inventoryService.getInventorySettings().getLowStockThreshold());
        assertEquals(12, inventoryService.getInventorySettings().getExpiryWarningDays());
    }

    // ------------------------------- Frontend -------------------------------

    @Test
    void springBootServesFrontendFromStaticResourcesSameOrigin() throws Exception {
        // Spring's welcome-page handler forwards / to index.html. Verify both
        // stages; plain MockMvc does not automatically dispatch forwards.
        MvcResult welcomePage = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn();
        String forwardedUrl = welcomePage.getResponse().getForwardedUrl();
        assertEquals("index.html", forwardedUrl);

        String resourceUrl = forwardedUrl.startsWith("/") ? forwardedUrl : "/" + forwardedUrl;
        mockMvc.perform(get(resourceUrl))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Smart Inventory &amp; Expiry Management System")));

        // Shared stylesheet and router module must also be served from static resources.
        mockMvc.perform(get("/css/styles.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("--navy-900")));
        mockMvc.perform(get("/js/app.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("const ROUTES")));
    }

    // --------------------------------- Helpers ---------------------------------

    private org.springframework.test.web.servlet.ResultActions postProduct(ProductRequest request) throws Exception {
        return mockMvc.perform(post("/api/products")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(request)));
    }

    private org.springframework.test.web.servlet.ResultActions postRestock(
            String requestId, String productId, int requestedQuantity) throws Exception {
        return mockMvc.perform(post("/api/restock")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(new RestockRequestCreate(requestId, productId, requestedQuantity))));
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    private static ProductRequest productRequest(
            String productId,
            String productName,
            String category,
            int quantity,
            String unitPrice,
            String supplierName,
            LocalDate expiryDate) {
        return new ProductRequest(
                productId,
                productName,
                category,
                quantity,
                unitPrice == null ? null : new BigDecimal(unitPrice),
                supplierName,
                expiryDate);
    }

    private static Product product(String productId, LocalDate expiryDate) {
        return new Product(
                productId,
                "Product " + productId,
                "General",
                5,
                BigDecimal.ONE,
                null,
                expiryDate);
    }

    private static Product productWithQuantity(String productId, int quantity) {
        return new Product(
                productId,
                "Product " + productId,
                "General",
                quantity,
                BigDecimal.ONE,
                null,
                LocalDate.now().plusDays(10));
    }
}
