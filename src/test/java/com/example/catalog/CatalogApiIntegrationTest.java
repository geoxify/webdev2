package com.example.catalog;

import com.example.catalog.dto.CategoryRequestDTO;
import com.example.catalog.dto.ProductRequestDTO;
import com.example.catalog.model.Category;
import com.example.catalog.model.Product;
import com.example.catalog.model.ProductStatus;
import com.example.catalog.repository.CategoryRepository;
import com.example.catalog.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    void categoryCrudLifecycleWorksWithSemanticStatusCodes() throws Exception {
        CategoryRequestDTO createRequest = new CategoryRequestDTO("Electronics", "Devices and gadgets");

        MvcResult createResult = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/categories/")))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("Electronics")))
                .andExpect(jsonPath("$.description", is("Devices and gadgets")))
                .andExpect(jsonPath("$.productCount", is(0)))
                .andReturn();

        long categoryId = readId(createResult);

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name", is("Electronics")));

        mockMvc.perform(get("/api/categories/{id}", categoryId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) categoryId)))
                .andExpect(jsonPath("$.name", is("Electronics")));

        CategoryRequestDTO updateRequest = new CategoryRequestDTO("Home Electronics", "Updated description");
        mockMvc.perform(put("/api/categories/{id}", categoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Home Electronics")))
                .andExpect(jsonPath("$.description", is("Updated description")));

        mockMvc.perform(delete("/api/categories/{id}", categoryId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/categories/{id}", categoryId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)));
    }

    @Test
    void productCrudDefaultsToActiveAndPersistsDefaultEnumOrdinalMapping() throws Exception {
        Category category = categoryRepository.save(new Category("Peripherals", "Keyboards and mice"));

        ProductRequestDTO createRequest = new ProductRequestDTO(
                "Mechanical Keyboard",
                "PROD-101",
                new BigDecimal("89.99"),
                25,
                null,
                category.getId()
        );

        MvcResult createResult = mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/products/")))
                .andExpect(jsonPath("$.id", notNullValue()))
                .andExpect(jsonPath("$.name", is("Mechanical Keyboard")))
                .andExpect(jsonPath("$.sku", is("PROD-101")))
                .andExpect(jsonPath("$.price", is(89.99)))
                .andExpect(jsonPath("$.stockQuantity", is(25)))
                .andExpect(jsonPath("$.status", is("ACTIVE")))
                .andExpect(jsonPath("$.categoryId", is(category.getId().intValue())))
                .andExpect(jsonPath("$.categoryName", is("Peripherals")))
                .andReturn();

        long productId = readId(createResult);

        // Verify JPA default enum mapping (ORDINAL: ACTIVE == 0) in DB
        Integer storedStatusOrdinal = jdbcTemplate.queryForObject(
                "SELECT status FROM products WHERE id = ?",
                Integer.class,
                productId
        );
        assertThat(storedStatusOrdinal).isZero();

        mockMvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku", is("PROD-101")));

        mockMvc.perform(get("/api/products/sku/{sku}", "PROD-101"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is((int) productId)));

        ProductRequestDTO updateRequest = new ProductRequestDTO(
                "Mechanical Keyboard Pro",
                "PROD-101",
                new BigDecimal("109.50"),
                10,
                ProductStatus.DISCONTINUED,
                category.getId()
        );

        mockMvc.perform(put("/api/products/{id}", productId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Mechanical Keyboard Pro")))
                .andExpect(jsonPath("$.status", is("DISCONTINUED")));

        mockMvc.perform(delete("/api/products/{id}", productId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/products/{id}", productId))
                .andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsReturn400WithFieldErrors() throws Exception {
        CategoryRequestDTO badCategory = new CategoryRequestDTO("A", "");
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badCategory)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()));

        ProductRequestDTO badProduct = new ProductRequestDTO(
                " ",
                "invalid sku",
                new BigDecimal("0.99"),
                -1,
                null,
                null
        );

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badProduct)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.fieldErrors.name", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.sku", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.price", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.stockQuantity", notNullValue()))
                .andExpect(jsonPath("$.fieldErrors.categoryId", notNullValue()));
    }

    @Test
    void missingResourcesReturn404() throws Exception {
        mockMvc.perform(get("/api/categories/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("Category not found")));

        mockMvc.perform(get("/api/products/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("Product not found")));

        ProductRequestDTO orphanProduct = new ProductRequestDTO(
                "USB-C Hub",
                "PROD-404",
                new BigDecimal("35.00"),
                12,
                ProductStatus.ACTIVE,
                99999L
        );

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orphanProduct)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status", is(404)))
                .andExpect(jsonPath("$.message", containsString("Category not found")));
    }

    @Test
    void conflictsReturn409ForDuplicatesAndNonEmptyCategoryDeletion() throws Exception {
        Category electronics = categoryRepository.save(new Category("Electronics", "Tech"));
        productRepository.save(new Product(
                "Monitor",
                "PROD-200",
                new BigDecimal("249.00"),
                8,
                ProductStatus.ACTIVE,
                electronics
        ));

        CategoryRequestDTO duplicateCategory = new CategoryRequestDTO("Electronics", "Duplicate");
        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateCategory)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", containsString("category")));

        ProductRequestDTO duplicateSkuProduct = new ProductRequestDTO(
                "Another Monitor",
                "PROD-200",
                new BigDecimal("299.00"),
                5,
                ProductStatus.ACTIVE,
                electronics.getId()
        );
        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicateSkuProduct)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", containsString("SKU")));

        mockMvc.perform(delete("/api/categories/{id}", electronics.getId()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status", is(409)))
                .andExpect(jsonPath("$.message", containsString("cannot be deleted")));
    }

    @Test
    void paginationSortingFilteringAndPageSizeCapWorkAsSpecified() throws Exception {
        Category electronics = categoryRepository.save(new Category("Electronics", "Tech"));
        Category books = categoryRepository.save(new Category("Books", "Printed media"));

        productRepository.saveAll(List.of(
                new Product("Zebra Speaker", "EL-003", new BigDecimal("59.00"), 10, ProductStatus.ACTIVE, electronics),
                new Product("Alpha Webcam", "EL-001", new BigDecimal("79.00"), 5, ProductStatus.ACTIVE, electronics),
                new Product("Beta Mouse", "EL-002", new BigDecimal("29.00"), 20, ProductStatus.DISCONTINUED, electronics),
                new Product("Clean Code", "BK-001", new BigDecimal("42.00"), 15, ProductStatus.ACTIVE, books)
        ));

        mockMvc.perform(get("/api/products")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].name", is("Alpha Webcam")))
                .andExpect(jsonPath("$.content[1].name", is("Beta Mouse")))
                .andExpect(jsonPath("$.totalElements", is(4)))
                .andExpect(jsonPath("$.totalPages", is(2)))
                .andExpect(jsonPath("$.first", is(true)))
                .andExpect(jsonPath("$.last", is(false)));

        // Filter by categoryId
        mockMvc.perform(get("/api/products")
                        .param("categoryId", electronics.getId().toString())
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements", is(3)));

        // Filter by categoryId + status
        mockMvc.perform(get("/api/products")
                        .param("categoryId", electronics.getId().toString())
                        .param("status", "ACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements", is(2)));

        // Page size cap at 20
        mockMvc.perform(get("/api/products")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size", is(20)));

        // Invalid sort property returns 400
        mockMvc.perform(get("/api/products")
                        .param("sort", "nonExistentField,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void repositoryDerivedAndCustomQueriesReturnExpectedResults() {
        Category electronics = categoryRepository.save(new Category("Electronics", "Tech"));
        productRepository.saveAll(List.of(
                new Product("Router", "NET-100", new BigDecimal("65.00"), 12, ProductStatus.ACTIVE, electronics),
                new Product("Legacy Modem", "NET-099", new BigDecimal("25.00"), 0, ProductStatus.DISCONTINUED, electronics)
        ));

        assertThat(productRepository.findByCategoryId(electronics.getId())).hasSize(2);
        assertThat(productRepository.findBySku("NET-100")).isPresent();
        assertThat(productRepository.findByStatus(ProductStatus.ACTIVE)).hasSize(1);
        assertThat(productRepository.findByStatus(ProductStatus.DISCONTINUED)).hasSize(1);
    }

    private long readId(MvcResult result) throws Exception {
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
