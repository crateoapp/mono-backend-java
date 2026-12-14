package com.crateo.storage.core.repo;

import static com.crateo.storage.core.constant.StorageConstants.STORAGE_CORE_PACKAGE;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_MODULE;

import com.crateo.platform.test.persistence.ModuleDatabase;
import com.crateo.storage.core.entity.StoredFile;
import java.util.List;

/**
 * The one storage {@code ModuleDatabase} every storage repository integration test shares, started on first use.
 */
final class StorageDatabase {

    private static final List<Class<?>> ENTITIES_CHILDREN_FIRST = List.of(StoredFile.class);

    private static final ModuleDatabase INSTANCE =
            ModuleDatabase.start(STORAGE_MODULE, STORAGE_CORE_PACKAGE, ENTITIES_CHILDREN_FIRST);

    /**
     * Not instantiable.
     */
    private StorageDatabase() {
    }

    /**
     * Returns the shared storage database, starting it on first use.
     *
     * @return the database
     */
    static ModuleDatabase get() {
        return INSTANCE;
    }
}
