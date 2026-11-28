package app.api.catalog;

import app.api.catalog.contract.Tag;
import app.api.catalog.contract.TagRequest;
import app.api.catalog.mapping.TagMapper;
import app.api.catalog.persistence.TagRepository;
import app.shared.persistence.jooq.tables.records.TTagRecord;
import app.shared.exception.AppExceptionUtil;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository repository;
    private final PetService pets;
    private final TagMapper mapper;

    @Transactional(readOnly = true)
    public CursorPage<Tag> getTagsForPet(Long petId, CursorPageable pageable) {
        pets.requirePet(petId);
        return repository.listForPet(petId, pageable).map(mapper::toResponse);
    }

    @Transactional
    public Void addTagToPet(Long petId, Long id) {
        pets.requirePet(petId);
        requireTag(id);
        if (!repository.attach(petId, id)) {
            throw AppExceptionUtil.entityAlreadyAdded(Tag.class, id);
        }
        return null;
    }

    @Transactional
    public Void removeTagFromPet(Long petId, Long id) {
        pets.requirePet(petId);
        if (!repository.detach(petId, id)) {
            throw AppExceptionUtil.entityNotFound(Tag.class, id);
        }
        return null;
    }

    private TTagRecord requireTag(long id) {
        return repository.findById(id).orElseThrow(() -> AppExceptionUtil.entityNotFound(Tag.class, id));
    }

    @Transactional(readOnly = true)
    public CursorPage<Tag> getTags(CursorPageable pageable) {
        return repository.list(pageable).map(mapper::toResponse);
    }

    @Transactional
    public Tag createTag(TagRequest request) {
        return mapper.toResponse(repository.insert(request.name()));
    }

    @Transactional(readOnly = true)
    public Tag getTag(Long id) {
        return mapper.toResponse(requireTag(id));
    }

    @Transactional
    public Tag updateTag(Long id, TagRequest request) {
        return mapper.toResponse(repository.update(requireTag(id), request.name()));
    }

    @Transactional
    public Void deleteTag(Long id) {
        if (!repository.deleteById(id)) {
            throw AppExceptionUtil.entityNotFound(Tag.class, id);
        }
        return null;
    }
}
