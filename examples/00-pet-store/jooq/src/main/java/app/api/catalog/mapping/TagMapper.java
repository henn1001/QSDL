package app.api.catalog.mapping;

import app.api.catalog.contract.Tag;
import app.api.catalog.contract.TagRequest;
import app.shared.persistence.jooq.tables.records.TTagRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface TagMapper {

    TagRequest toRequest(Tag dto);

    Tag toResponse(TTagRecord row);
}
