package app.api.media.persistence;

import static app.shared.persistence.jooq.Tables.T_PET_MEDIA;

import app.shared.persistence.jooq.tables.records.TPetMediaRecord;
import app.api.media.mapping.PetMediaMapper;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
public class PetMediaRepository {

    private final VersionedTable<TPetMediaRecord> rows;
    private final PetMediaMapper mapper;

    public PetMediaRepository(DSLContext db, PetMediaMapper mapper) {
        this.mapper = mapper;
        rows = new VersionedTable<>(db, T_PET_MEDIA, T_PET_MEDIA.ID, T_PET_MEDIA.UID, T_PET_MEDIA.IV,
                T_PET_MEDIA.CREATION_DATE, T_PET_MEDIA.MODIFICATION_DATE);
    }

    public TPetMediaRecord insert(long petId, String mediaType, String filename, String storageKey) {
        return rows.insert(mapper.toRecord(petId, mediaType, filename, storageKey));
    }

    public List<TPetMediaRecord> listForPet(long petId) {
        return rows.page(T_PET_MEDIA.PET_ID.eq(petId), new CursorPageable(null, Integer.MAX_VALUE, false)).items();
    }

    public Optional<TPetMediaRecord> findById(long id) {
        return rows.find(T_PET_MEDIA.ID.eq(id));
    }

    public void deleteById(long id) {
        rows.delete(T_PET_MEDIA.ID.eq(id));
    }
}
