package edu.hitms.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import edu.hitms.inventory.model.InventorySettings;
import edu.hitms.inventory.model.Product;
import edu.hitms.inventory.service.InventoryService;

/** Malformed + invalid API requests: meaningful errors, no state change, no server crash. */
@SpringBootTest
@AutoConfigureMockMvc
class MalformedApiRequestTest {

    @TempDir
    static Path tempDataDirectory;

    @DynamicPropertySource
    static void testDataDirectory(DynamicPropertyRegistry registry) {
        registry.add("inventory.data-directory", () -> tempDataDirectory.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InventoryService inventoryService;

    @BeforeEach
    void reset() {
        while (inventoryService.getPendingRestockRequestCount() > 0) {
            inventoryService.removeNextRestockRequest();
        }
        for (Product product : inventoryService.getProductList()) {
            inventoryService.deleteProduct(product.getProductId());
        }
        inventoryService.setInventorySettings(new InventorySettings(10, 30));
    }

    private void expectBadRequest(String url, String json) throws Exception {
        mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    private int productCount() {
        return inventoryService.getProductList().size();
    }

    // --------------------------- malformed JSON ---------------------------

    @Test
    void malformedJsonSyntax_rejected_noStateChange() throws Exception {
        expectBadRequest("/api/products", "{ this is not json");
        assertEquals(0, productCount());
    }

    @Test
    void malformedJsonSyntax_returnsJsonError() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{ bad"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void emptyBody_rejected() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isBadRequest());
        assertEquals(0, productCount());
    }

    @Test
    void wrongJsonType_rejected() throws Exception {
        expectBadRequest("/api/products", "[]");   // array instead of object
        expectBadRequest("/api/products", "\"hello\""); // string instead of object
        expectBadRequest("/api/products", "123");   // number instead of object
        assertEquals(0, productCount());
    }

    @Test
    void wrongFieldType_rejected() throws Exception {
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":"many","unitPrice":10,"expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":"1","unitPrice":10,"expiryDate":"2027-01-01"}
            """); // numeric string rejected
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1.5,"unitPrice":10,"expiryDate":"2027-01-01"}
            """); // fractional rejected
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":"abc","expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"not-a-date"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2025-13-45"}
            """); // invalid calendar date
        expectBadRequest("/api/products", """
            {"productId":123,"productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """); // productId not string
        assertEquals(0, productCount());
    }

    // --------------------------- invalid fields ---------------------------

    @Test
    void missingRequiredFields_rejected() throws Exception {
        expectBadRequest("/api/products", "{}");
        expectBadRequest("/api/products", """
            {"productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """); // no productId
        expectBadRequest("/api/products", """
            {"productId":"P1","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """); // no name
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """); // no category
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","unitPrice":10,"expiryDate":"2027-01-01"}
            """); // no quantity
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"expiryDate":"2027-01-01"}
            """); // no price
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10}
            """); // no expiry
        assertEquals(0, productCount());
    }

    @Test
    void blankAndInvalidValues_rejected() throws Exception {
        expectBadRequest("/api/products", """
            {"productId":"","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":-1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """);
        expectBadRequest("/api/products", """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":-5,"expiryDate":"2027-01-01"}
            """);
        assertEquals(0, productCount());
    }

    @Test
    void duplicateProductId_conflict() throws Exception {
        String json = """
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """;
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").isNotEmpty());
        assertEquals(1, productCount());
    }

    @Test
    void invalidUpdate_rejected_noPartialChanges() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isCreated());

        // negative quantity
        mockMvc.perform(put("/api/products/P1").contentType(MediaType.APPLICATION_JSON).content("""
            {"productName":"X","category":"C","quantity":-1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isBadRequest());

        // blank name
        mockMvc.perform(put("/api/products/P1").contentType(MediaType.APPLICATION_JSON).content("""
            {"productName":"","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isBadRequest());

        // id mismatch
        mockMvc.perform(put("/api/products/P1").contentType(MediaType.APPLICATION_JSON).content("""
            {"productId":"P2","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isBadRequest());

        // nothing changed
        Product current = inventoryService.findProductById("P1");
        assertEquals("X", current.getProductName());
        assertEquals(1, current.getQuantity());
    }

    // --------------------------- not found ---------------------------

    @Test
    void nonexistentProduct_404() throws Exception {
        mockMvc.perform(get("/api/products/NOPE")).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/products/NOPE").contentType(MediaType.APPLICATION_JSON).content("""
            {"productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/products/NOPE")).andExpect(status().isNotFound());
    }

    @Test
    void missingSearchName_400() throws Exception {
        mockMvc.perform(get("/api/products/search")).andExpect(status().isBadRequest());
    }

    // --------------------------- restock malformed ---------------------------

    @Test
    void malformedRestockRequests_rejected() throws Exception {
        // Need a product to test restock validation against
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
            {"productId":"P1","productName":"X","category":"C","quantity":1,"unitPrice":10,"expiryDate":"2027-01-01"}
            """)).andExpect(status().isCreated());

        // malformed JSON
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON).content("{ nope"))
                .andExpect(status().isBadRequest());
        // missing fields
        expectBadRequest("/api/restock", "{}");
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1"}
            """); // no quantity
        expectBadRequest("/api/restock", """
            {"requestId":"","productId":"P1","requestedQuantity":1}
            """); // blank requestId
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"","requestedQuantity":1}
            """); // blank productId
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":0}
            """); // zero
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":-3}
            """); // negative
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":1.5}
            """); // fractional
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":"many"}
            """); // non-numeric
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":"1"}
            """); // numeric string

        // unknown product
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON).content("""
            {"requestId":"R1","productId":"NOPE","requestedQuantity":1}
            """)).andExpect(status().isNotFound());

        // duplicate request id
        mockMvc.perform(post("/api/restock").contentType(MediaType.APPLICATION_JSON).content("""
            {"requestId":"R1","productId":"P1","requestedQuantity":1}
            """)).andExpect(status().isCreated());
        expectBadRequest("/api/restock", """
            {"requestId":"R1","productId":"P1","requestedQuantity":2}
            """);

        assertEquals(1, inventoryService.getPendingRestockRequestCount());
        inventoryService.ensureConsistency();
    }

    // --------------------------- settings malformed ---------------------------

    @Test
    void malformedSettings_rejected_unchanged() throws Exception {
        inventoryService.setInventorySettings(new InventorySettings(10, 30));

        String[] invalidBodies = {
            "{ bad",                                     // malformed JSON
            "{}",                                        // missing
            "{\"lowStockThreshold\":5}",                  // missing expiryWarningDays
            "{\"expiryWarningDays\":5}",                  // missing lowStockThreshold
            "{\"lowStockThreshold\":-1,\"expiryWarningDays\":30}",   // negative
            "{\"lowStockThreshold\":10,\"expiryWarningDays\":-1}",   // negative
            "{\"lowStockThreshold\":1.5,\"expiryWarningDays\":30}",  // fractional
            "{\"lowStockThreshold\":\"1\",\"expiryWarningDays\":30}", // numeric string
            "{\"lowStockThreshold\":\"many\",\"expiryWarningDays\":30}", // non-numeric
            "{\"lowStockThreshold\":10,\"expiryWarningDays\":30.5}",
            "{\"lowStockThreshold\":null,\"expiryWarningDays\":30}",
            "{\"lowStockThreshold\":10,\"expiryWarningDays\":null}"
        };
        for (String body : invalidBodies) {
            mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        // unchanged
        InventorySettings current = inventoryService.getInventorySettings();
        assertEquals(10, current.getLowStockThreshold());
        assertEquals(30, current.getExpiryWarningDays());
    }

    @Test
    void validSettings_accepted_zeroBoundary() throws Exception {
        mockMvc.perform(put("/api/settings").contentType(MediaType.APPLICATION_JSON).content("""
            {"lowStockThreshold":0,"expiryWarningDays":0}
            """)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStockThreshold").value(0))
                .andExpect(jsonPath("$.expiryWarningDays").value(0));
    }

    // --------------------------- route-level malformed ---------------------------

    @Test
    void unknownEndpoint_404_andWrongMethod_405() throws Exception {
        mockMvc.perform(get("/api/no-such-endpoint")).andExpect(status().isNotFound());
        // PUT /api/products (without /{id}) has no handler → 405
        mockMvc.perform(put("/api/products").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void wrongContentType_415() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.TEXT_PLAIN).content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }
}
