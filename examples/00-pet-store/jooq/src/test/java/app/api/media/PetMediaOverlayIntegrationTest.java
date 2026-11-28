package app.api.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.AbstractIntegrationTest;
import app.api.catalog.PetService;
import app.api.catalog.contract.Pet;
import app.api.catalog.contract.PetRequest;
import app.api.general.contract.Address;
import app.api.media.contract.PetMedia;
import app.api.media.persistence.PetMediaRepository;
import app.api.order.contract.Order;
import app.api.order.contract.OrderRequest;
import app.api.order.contract.UpdateOrderStatusRequest;
import app.shared.constants.OrderStatus;
import app.shared.constants.PetStatus;
import app.shared.util.JsonUtil;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

@AutoConfigureMockMvc
@Transactional
class PetMediaOverlayIntegrationTest extends AbstractIntegrationTest {

    @TempDir
    static Path storageDir;

    @DynamicPropertySource
    static void configureStorage(DynamicPropertyRegistry registry) {
        registry.add("pet-media.storage-directory", () -> storageDir.toString());
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    PetService petService;

    @Autowired
    PetMediaRepository petMediaRepository;

    @Test
    void uploadListAndDownloadPetMedia() throws Exception {
        Pet pet = petService.createPet(new PetRequest("Buddy", PetStatus.AVAILABLE, null, null, null));
        byte[] payload = "pet-photo-bytes".getBytes(StandardCharsets.UTF_8);
        PetMedia uploaded = upload(pet.id(), "photo.jpg", payload);
        PetMedia other = upload(pet.id(), "other.jpg", payload);
        assertThat(uploaded.id()).isNotNull().isNotEqualTo(other.id());
        assertThat(uploaded.pet().id()).isEqualTo(pet.id());
        assertThat(other.pet().id()).isEqualTo(pet.id());

        String listJson = mockMvc.perform(get("/api/v1/pets/media")
                        .param("pet_id", String.valueOf(pet.id())))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(listJson).contains("photo.jpg", "other.jpg");
        assertThat(JsonUtil.fromJson(listJson, PetMedia[].class))
                .extracting(media -> media.pet().id())
                .containsExactly(pet.id(), pet.id());

        mockMvc.perform(get("/api/v1/pets/media/download")
                        .param("pet_id", String.valueOf(pet.id()))
                        .param("media_id", String.valueOf(uploaded.id())))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(content().bytes(payload));

        petMediaRepository.deleteById(uploaded.id());
        assertThat(petMediaRepository.findById(uploaded.id())).isEmpty();
        assertThat(petMediaRepository.findById(other.id())).isPresent();
        assertThat(petService.getPet(pet.id()).id()).isEqualTo(pet.id());
    }

    @Test
    void existingMediaForeignKeyBlocksDeletingPetWithoutRemovingFiles() throws Exception {
        Pet pet = petService.createPet(new PetRequest("Buddy", PetStatus.AVAILABLE, null, null, null));
        byte[] payload = "pet-photo-bytes".getBytes(StandardCharsets.UTF_8);
        PetMedia media = upload(pet.id(), "photo.jpg", payload);
        Path file = storageDir.resolve(media.storageKey());
        assertThat(file).exists();
        var download = get("/api/v1/pets/media/download")
                .param("pet_id", String.valueOf(pet.id()))
                .param("media_id", String.valueOf(media.id()));
        mockMvc.perform(download).andExpect(status().isOk()).andExpect(content().bytes(payload));

        // Keep the fixture outside the transaction that fails on the FK so we can inspect it afterwards.
        TestTransaction.flagForCommit();
        TestTransaction.end();
        try {
            mockMvc.perform(delete("/api/v1/pets/{id}", pet.id())).andExpect(status().isInternalServerError());
            mockMvc.perform(download).andExpect(status().isOk()).andExpect(content().bytes(payload));
            assertThat(petMediaRepository.findById(media.id())).isPresent();
            assertThat(file).exists();
        } finally {
            petMediaRepository.deleteById(media.id());
            petService.deletePet(pet.id());
        }
    }

    private PetMedia upload(Long petId, String filename, byte[] payload) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", filename, "image/jpeg", payload);
        String uploadJson = mockMvc.perform(multipart("/api/v1/pets/media/upload")
                        .file(file)
                        .param("pet_id", String.valueOf(petId))
                        .param("media_type", "image/jpeg")
                        .param("filename", filename))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonUtil.fromJson(uploadJson, PetMedia.class);
    }

    @Test
    void servesBundledOpenApiAndKeepsPetSearchUnimplemented() throws Exception {
        String bundled = new ClassPathResource("openapi.yaml").getContentAsString(StandardCharsets.UTF_8);
        mockMvc.perform(get("/api/docs/openapi.yaml"))
                .andExpect(status().isOk()).andExpect(content().string(bundled));
        mockMvc.perform(get("/api/v1/pets/search"))
                .andExpect(status().isNotImplemented()).andExpect(content().string(""));
    }

    @Test
    void placeOrderAndUpdateOrderStatus() throws Exception {
        OrderRequest placeRequest = new OrderRequest(null, new Address("Main St 1", "Berlin", "10115"));

        String placedJson = mockMvc.perform(post("/api/v1/orders/place")
                        .content(JsonUtil.toString(placeRequest))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Order placed = JsonUtil.fromJson(placedJson, Order.class);
        assertThat(placed.id()).isNotNull();
        assertThat(placed.status()).isEqualTo(OrderStatus.PLACED);
        assertThat(placed.createdAt()).isNotNull();

        String updatedJson = mockMvc.perform(patch("/api/v1/orders/" + placed.id() + "/status")
                        .content(JsonUtil.toString(new UpdateOrderStatusRequest(OrderStatus.DELIVERED)))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Order updated = JsonUtil.fromJson(updatedJson, Order.class);
        assertThat(updated.status()).isEqualTo(OrderStatus.DELIVERED);
    }
}
