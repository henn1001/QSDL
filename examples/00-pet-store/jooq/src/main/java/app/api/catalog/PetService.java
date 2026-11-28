package app.api.catalog;

import app.api.catalog.contract.GetPetsFilter;
import app.api.catalog.contract.Pet;
import app.api.catalog.contract.PetRequest;
import app.api.catalog.mapping.PetMapper;
import app.api.catalog.persistence.PetRepository;
import app.shared.persistence.jooq.tables.records.TPetRecord;
import app.shared.exception.AppExceptionUtil;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PetService {

    private final PetRepository pets;
    private final CategoryService categories;
    private final PetMapper mapper;

    TPetRecord requirePet(long id) {
        return pets.findById(id).orElseThrow(() -> AppExceptionUtil.entityNotFound(Pet.class, id));
    }

    @Transactional(readOnly = true)
    public CursorPage<Pet> getPets(GetPetsFilter filter, CursorPageable pageable) {
        return pets.list(filter, pageable).map(this::response);
    }

    @Transactional
    public Pet createPet(PetRequest request) {
        return response(pets.insert(request));
    }

    @Transactional(readOnly = true)
    public Pet getPet(Long id) {
        return response(requirePet(id));
    }

    @Transactional
    public Pet updatePet(Long id, PetRequest request) {
        return response(pets.update(requirePet(id), request));
    }

    @Transactional
    public Void deletePet(Long id) {
        if (!pets.deleteById(id)) {
            throw AppExceptionUtil.entityNotFound(Pet.class, id);
        }
        return null;
    }

    private Pet response(TPetRecord row) {
        return mapper.toResponse(row, row.getCategoryCategoryId() == null
                ? null : categories.getCategory(row.getCategoryCategoryId()));
    }
}
