package app.api.catalog.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.AbstractIntegrationTest;
import app.api.catalog.contract.Pet;
import app.shared.util.JsonUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@AutoConfigureMockMvc
@Transactional
class PetContractIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc http;

    @Test
    void createsListsPatchesAndDeletesPetsUsingExistingJsonContract() throws Exception {
        var first = createPet("""
                {"name":"Buddy","category":{"name":"dogs"},"metadata":{"postal_code":"01234"}}
                """);
        var second = createPet("""
                {"name":"Buddy","status":"PENDING"}
                """);
        createPet("""
                {"name":"Buddy","status":"SOLD"}
                """);
        createPet("""
                {"name":"Buddy Jr.","status":"PENDING"}
                """);

        http.perform(get("/api/v1/pets").param("name", "Buddy").param("status", "AVAILABLE", "PENDING")
                        .param("limit", "1").param("count", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(second.id().intValue()))
                .andExpect(jsonPath("$.total_count").value(2))
                .andExpect(jsonPath("$.next_cursor").isString());

        http.perform(get("/api/v1/pets/{id}", first.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.metadata.postal_code").value("01234"));
        http.perform(patch("/api/v1/pets/{id}", first.id()).contentType("application/merge-patch+json")
                        .content("""
                                {"name":"Buddy II","category":null,"metadata":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Buddy II"))
                .andExpect(jsonPath("$.category").doesNotExist());
        http.perform(get("/api/v1/pets/{id}", first.id()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.metadata").doesNotExist());
        http.perform(delete("/api/v1/pets/{id}", first.id())).andExpect(status().isOk());
        http.perform(get("/api/v1/pets/{id}", first.id()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("1000"));
    }

    private Pet createPet(String json) throws Exception {
        return JsonUtil.fromJson(http.perform(post("/api/v1/pets").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), Pet.class);
    }
}
