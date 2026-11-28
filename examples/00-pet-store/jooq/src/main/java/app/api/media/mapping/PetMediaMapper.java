package app.api.media.mapping;

import app.api.catalog.contract.Pet;
import app.api.media.contract.PetMedia;
import app.shared.persistence.jooq.tables.pojos.TPetMedia;
import app.shared.persistence.jooq.tables.records.TPetMediaRecord;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface PetMediaMapper {
    @Mapping(target = "id", source = "row.id")
    @Mapping(target = "pet", source = "pet")
    PetMedia toResponse(TPetMediaRecord row, Pet pet);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uid", ignore = true)
    @Mapping(target = "iv", ignore = true)
    @Mapping(target = "creationDate", ignore = true)
    @Mapping(target = "modificationDate", ignore = true)
    @Mapping(target = "petId", source = "petId")
    @Mapping(target = "mediaType", source = "mediaType")
    @Mapping(target = "filename", source = "filename")
    @Mapping(target = "storageKey", source = "storageKey")
    TPetMedia toRecordValues(long petId, String mediaType, String filename, String storageKey);

    default TPetMediaRecord toRecord(long petId, String mediaType, String filename, String storageKey) {
        TPetMedia values = toRecordValues(petId, mediaType, filename, storageKey);
        if (values == null) {
            return null;
        }

        TPetMediaRecord record = new TPetMediaRecord();
        record.setPetId(values.getPetId());
        record.setMediaType(values.getMediaType());
        record.setFilename(values.getFilename());
        record.setStorageKey(values.getStorageKey());
        return record;
    }
}
