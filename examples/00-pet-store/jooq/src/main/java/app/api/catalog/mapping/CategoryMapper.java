package app.api.catalog.mapping;

import app.api.catalog.contract.Category;
import app.api.catalog.contract.CategoryRequest;
import app.shared.persistence.jooq.tables.records.TCategoryRecord;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CategoryMapper {

    CategoryRequest toRequest(Category dto);

    Category toResponse(TCategoryRecord row);
}
