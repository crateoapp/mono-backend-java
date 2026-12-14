package com.crateo.storage.core.util;

import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.constant.FileConstants.KEY_PREFIX_PRIVATE;
import static com.crateo.storage.core.constant.FileConstants.KEY_PREFIX_PUBLIC;
import static com.crateo.storage.core.constant.FileConstants.OBJECT_KEY_FORMAT;
import static org.assertj.core.api.Assertions.assertThat;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.storage.core.enums.FileVisibility;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ObjectKeys}: a key is the visibility's prefix, then the business, then the file.
 */
class ObjectKeysTest {

    private static final UUID FILE_ID = Ids.newId();

    /**
     * Verifies public and private files get their own prefix.
     */
    @Test
    void prefixesByVisibility() {
        assertThat(ObjectKeys.of(FileVisibility.PUBLIC, BUSINESS_ID, FILE_ID))
                .isEqualTo(String.format(OBJECT_KEY_FORMAT, KEY_PREFIX_PUBLIC, BUSINESS_ID, FILE_ID));
        assertThat(ObjectKeys.of(FileVisibility.PRIVATE, BUSINESS_ID, FILE_ID))
                .isEqualTo(String.format(OBJECT_KEY_FORMAT, KEY_PREFIX_PRIVATE, BUSINESS_ID, FILE_ID));
    }
}
