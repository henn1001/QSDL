package app.api.catalog.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import app.AbstractIntegrationTest;
import app.api.catalog.PetService;
import app.api.catalog.TagService;
import app.api.catalog.contract.PetRequest;
import app.api.catalog.contract.Tag;
import app.api.catalog.contract.TagRequest;
import app.shared.exception.AppException;
import app.shared.model.CursorPageable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class TagRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    PetService pets;

    @Autowired
    TagService tags;

    @Test
    void listAndCountAreScopedAndDuplicateAttachReportsExistingError() {
        var one = pets.createPet(new PetRequest("one", null, null, null, null));
        var two = pets.createPet(new PetRequest("two", null, null, null, null));
        var first = tags.createTag(new TagRequest("first"));
        var second = tags.createTag(new TagRequest("second"));
        tags.addTagToPet(one.id(), first.id());
        tags.addTagToPet(two.id(), second.id());
        var error = catchThrowableOfType(() -> tags.addTagToPet(one.id(), first.id()), AppException.class);
        assertThat(error.getAppError().status()).isEqualTo(400);
        assertThat(error.getAppError().details()).containsExactly("Entity Tag with id " + first.id() + " already added!");

        var page = tags.getTagsForPet(one.id(), new CursorPageable(null, 1, true));
        assertThat(page.items()).extracting(Tag::id).containsExactly(first.id());
        assertThat(page.totalCount()).isEqualTo(1L);
        assertThat(page.nextCursor()).isNull();

        tags.removeTagFromPet(one.id(), first.id());
        assertThat(tags.getTagsForPet(one.id(), new CursorPageable(null, 1, true)).items()).isEmpty();
        assertThat(tags.getTag(first.id())).isEqualTo(first);
        assertThat(pets.getPet(one.id()).id()).isEqualTo(one.id());
    }

    @Test
    void deletingEitherEndpointRemovesLinksButLeavesTheOtherEndpoint() {
        var pet = pets.createPet(new PetRequest("pet", null, null, null, null));
        var tag = tags.createTag(new TagRequest("tag"));
        var otherTag = tags.createTag(new TagRequest("other tag"));
        tags.addTagToPet(pet.id(), tag.id());
        tags.deleteTag(tag.id());
        assertThat(tags.getTagsForPet(pet.id(), new CursorPageable(null, 1, true)).totalCount()).isZero();

        tags.addTagToPet(pet.id(), otherTag.id());
        pets.deletePet(pet.id());
        assertThat(tags.getTag(otherTag.id())).isEqualTo(otherTag);
    }
}
