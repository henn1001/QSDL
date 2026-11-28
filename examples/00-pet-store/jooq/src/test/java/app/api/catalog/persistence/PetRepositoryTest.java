package app.api.catalog.persistence;

import static app.shared.persistence.jooq.Tables.T_PET;
import static org.assertj.core.api.Assertions.assertThat;

import app.AbstractIntegrationTest;
import app.api.catalog.PetService;
import app.api.catalog.contract.CategoryRequest;
import app.api.catalog.contract.GetPetsFilter;
import app.api.catalog.contract.Pet;
import app.api.catalog.contract.PetRequest;
import app.api.general.contract.Address;
import app.shared.constants.PetStatus;
import app.shared.model.CursorPageable;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class PetRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    DSLContext db;

    @Autowired
    PetService pets;

    @Autowired
    PetRepository repository;

    @Autowired
    CategoryRepository categories;

    @Test
    void exactNameAndStatusListRestrictEachPageButCursorDoesNotRestrictCount() {
        var older = create("Buddy", PetStatus.AVAILABLE);
        create("Buddy", PetStatus.SOLD);
        var middle = create("Buddy", PetStatus.PENDING);
        create("Buddy Jr.", PetStatus.PENDING);
        var newer = create("Buddy", PetStatus.AVAILABLE);
        var filter = new GetPetsFilter("Buddy", List.of(PetStatus.AVAILABLE, PetStatus.PENDING));

        var first = pets.getPets(filter, new CursorPageable(null, 2, true));
        assertThat(first.items()).extracting(Pet::id).containsExactly(newer.id(), middle.id());
        assertThat(first.totalCount()).isEqualTo(3L);
        assertThat(new String(Base64.getDecoder().decode(first.nextCursor()))).isEqualTo(older.id().toString());

        var second = pets.getPets(filter, new CursorPageable(first.nextCursor(), 2, true));
        assertThat(second.items()).extracting(Pet::id).containsExactly(older.id());
        assertThat(second.totalCount()).isEqualTo(3L);
        assertThat(second.nextCursor()).isNull();

        var uncounted = pets.getPets(new GetPetsFilter("Buddy", List.of()), new CursorPageable(null, 10, false));
        assertThat(uncounted.items()).hasSize(4);
        assertThat(uncounted.totalCount()).isNull();
    }

    @Test
    void persistsDefaultsAndJsonbAndClearsExplicitNulls() {
        var address = new Address("Main", "Berlin", "10115");
        var metadata = new Address("Kreuzstraße", null, "01234");
        var created = pets.createPet(new PetRequest("Buddy", null, new CategoryRequest("dogs"), address, metadata));
        var row = repository.findById(created.id()).orElseThrow();
        assertThat(row.getStatus()).isEqualTo("AVAILABLE");
        assertThat(db.fetchValue("select status from t_pet where id = ?", created.id())).isEqualTo("AVAILABLE");
        assertThat(row.getMetadata().data()).contains("postal_code", "01234");
        assertThat(row.getCreationDate()).isNotNull();
        assertThat(created.createdAt()).isNull();
        assertThat(created.updatedAt()).isNull();
        assertThat(pets.getPet(created.id()).metadata()).isEqualTo(metadata);
        assertThat(pets.getPet(created.id()).address()).isEqualTo(address);

        var timestamp = LocalDateTime.parse("2025-09-14T14:23:15.123456");
        db.update(T_PET).set(T_PET.CREATED_AT, timestamp).set(T_PET.UPDATED_AT, timestamp)
                .where(T_PET.ID.eq(created.id())).execute();
        assertThat(pets.getPet(created.id()).createdAt()).isEqualTo(OffsetDateTime.of(timestamp, ZoneOffset.UTC));

        var revised = pets.updatePet(created.id(),
                new PetRequest("Buddy II", PetStatus.PENDING, new CategoryRequest("hounds"), null, null));
        assertThat(revised.category().id()).isEqualTo(created.category().id());
        assertThat(revised.category().name()).isEqualTo("hounds");
        assertThat(revised.updatedAt()).isEqualTo(OffsetDateTime.of(timestamp, ZoneOffset.UTC));
        var updated = pets.updatePet(created.id(), new PetRequest("Buddy III", PetStatus.SOLD, null, null, null));
        assertThat(updated.category()).isNull();
        assertThat(categories.findById(created.category().id())).isEmpty();
        assertThat(pets.getPet(created.id()).metadata()).isNull();
        var stored = repository.findById(created.id()).orElseThrow();
        assertThat(stored.getAddressStreet()).isNull();
        assertThat(stored.getAddressCity()).isNull();
        assertThat(stored.getAddressPostalCode()).isNull();
        assertThat(stored.getMetadata()).isNull();
        assertThat(stored.getIv()).isEqualTo(2);
        assertThat(stored.getStatus()).isEqualTo("SOLD");

        db.update(T_PET).setNull(T_PET.STATUS).where(T_PET.ID.eq(created.id())).execute();
        assertThat(repository.findById(created.id()).orElseThrow().getStatus()).isNull();
        assertThat(pets.getPet(created.id()).status()).isEqualTo(PetStatus.AVAILABLE);
    }

    private Pet create(String name, PetStatus status) {
        return pets.createPet(new PetRequest(name, status, null, null, null));
    }
}
