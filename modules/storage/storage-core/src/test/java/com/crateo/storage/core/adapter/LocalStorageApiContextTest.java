package com.crateo.storage.core.adapter;

import static com.crateo.platform.core.CoreConstants.MODE_LOCAL;
import static com.crateo.storage.core.StorageTestFixtures.BLANK;
import static com.crateo.storage.core.StorageTestFixtures.BUSINESS_ID;
import static com.crateo.storage.core.StorageTestFixtures.CLOCK;
import static com.crateo.storage.core.StorageTestFixtures.PURPOSE;
import static com.crateo.storage.core.StorageTestFixtures.properties;
import static com.crateo.storage.core.StorageTestFixtures.property;
import static com.crateo.storage.core.constant.FileConstants.CONTENT_TYPE_PNG;
import static com.crateo.storage.core.constant.StorageConstants.STORAGE_MODE_PROPERTY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.core.idempotency.CommandIdempotency;
import com.crateo.storage.api.StorageApi;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.storage.core.component.BusinessLogoCheck;
import com.crateo.storage.core.component.FileCheck;
import com.crateo.storage.core.component.ObjectStore;
import com.crateo.storage.core.enums.FileVisibility;
import com.crateo.storage.core.model.CheckedFile;
import com.crateo.storage.core.repo.StoredFileRepo;
import com.crateo.storage.core.service.StoredFileRecordService;
import com.crateo.storage.core.service.StoredFileService;
import com.crateo.storage.core.service.impl.StoredFileRecordServiceImpl;
import com.crateo.storage.core.service.impl.StoredFileServiceImpl;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * Tests StorageModule's validated beans as Spring builds them: the adapter is registered only in {@code local} mode,
 * and the adapter, both services, {@code ObjectStore} and {@code BusinessLogoCheck} reject invalid arguments through
 * method validation before doing any work.
 */
class LocalStorageApiContextTest {

    private static final String MODE_REMOTE = "remote";
    private static final byte[] CONTENT = {1, 2, 3};

    private final ApplicationContextRunner runner = validatedContext()
            .withUserConfiguration(LocalStorageApi.class)
            .withBean(StoredFileService.class, () -> mock(StoredFileService.class));

    /**
     * Verifies the adapter is the {@code StorageApi} when no mode is set, and is a CGLIB proxy, which
     * {@code @Validated} needs.
     */
    @Test
    void registeredByDefault() {
        runner.run(context -> assertThat(AopUtils.isCglibProxy(context.getBean(StorageApi.class))).isTrue());
    }

    /**
     * Verifies the adapter is registered in {@code local} mode and absent in any other.
     */
    @Test
    void registeredOnlyInLocalMode() {
        runner.withPropertyValues(property(STORAGE_MODE_PROPERTY, MODE_LOCAL))
                .run(context -> assertThat(context).hasSingleBean(StorageApi.class));
        runner.withPropertyValues(property(STORAGE_MODE_PROPERTY, MODE_REMOTE))
                .run(context -> assertThat(context).doesNotHaveBean(StorageApi.class));
    }

    /**
     * Verifies every adapter call rejects a {@code null} argument.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void adapterRejectsNullArguments() {
        runner.run(context -> {
            StorageApi storageApi = context.getBean(StorageApi.class);
            assertThatThrownBy(() -> storageApi.store(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> storageApi.fileUrl(null)).isInstanceOf(ConstraintViolationException.class);
            assertThatThrownBy(() -> storageApi.delete(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Verifies every {@code StoredFileServiceImpl} call rejects a {@code null} argument.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void storedFileServiceRejectsNullArguments() {
        validatedContext().withBean(StoredFileServiceImpl.class, () -> new StoredFileServiceImpl(
                mock(ObjectStore.class), mock(StoredFileRecordService.class), List.of(logoCheck()))).run(context -> {
                    StoredFileService storedFileService = context.getBean(StoredFileService.class);
                    assertThatThrownBy(() -> storedFileService.store(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> storedFileService.fileUrl(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> storedFileService.delete(null))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }

    /**
     * Verifies every {@code StoredFileRecordServiceImpl} call rejects a {@code null} argument.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void storedFileRecordServiceRejectsNullArguments() {
        UUID fileId = Ids.newId();
        validatedContext().withBean(StoredFileRecordServiceImpl.class, () -> new StoredFileRecordServiceImpl(CLOCK,
                mock(StoredFileRepo.class), mock(CommandIdempotency.class))).run(context -> {
                    StoredFileRecordService storedFileRecordService = context.getBean(StoredFileRecordService.class);
                    assertThatThrownBy(() -> storedFileRecordService.save(null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> storedFileRecordService.markDeleted(null, fileId, PURPOSE))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> storedFileRecordService.markDeleted(BUSINESS_ID, null, PURPOSE))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> storedFileRecordService.markDeleted(BUSINESS_ID, fileId, null))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }

    /**
     * Verifies every {@code ObjectStore} call rejects a blank key, and {@code put} a {@code null} file or content.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void objectStoreRejectsInvalidArguments() {
        CheckedFile checked = new CheckedFile(CONTENT_TYPE_PNG, FileVisibility.PUBLIC);
        String key = BUSINESS_ID.toString();
        validatedContext().withBean(ObjectStore.class, () -> new ObjectStore(mock(S3Client.class),
                mock(S3Presigner.class), properties(null, null))).run(context -> {
                    ObjectStore objectStore = context.getBean(ObjectStore.class);
                    assertThatThrownBy(() -> objectStore.put(BLANK, checked, CONTENT))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> objectStore.put(key, null, CONTENT))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> objectStore.put(key, checked, null))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> objectStore.delete(BLANK))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> objectStore.publicUrl(BLANK))
                            .isInstanceOf(ConstraintViolationException.class);
                    assertThatThrownBy(() -> objectStore.presignGet(BLANK))
                            .isInstanceOf(ConstraintViolationException.class);
                });
    }

    /**
     * Verifies {@code BusinessLogoCheck} rejects {@code null} content.
     */
    @Test
    @SuppressWarnings("DataFlowIssue")
    void logoCheckRejectsNullContent() {
        validatedContext().withUserConfiguration(BusinessLogoCheck.class).run(context -> {
            FileCheck fileCheck = context.getBean(FileCheck.class);
            assertThatThrownBy(() -> fileCheck.check(null)).isInstanceOf(ConstraintViolationException.class);
        });
    }

    /**
     * Builds an empty context with method validation.
     *
     * @return the runner
     */
    private static ApplicationContextRunner validatedContext() {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class));
    }

    /**
     * Builds a mocked check for the logo purpose.
     *
     * @return the check
     */
    private static FileCheck logoCheck() {
        FileCheck fileCheck = mock(FileCheck.class);
        when(fileCheck.purpose()).thenReturn(FilePurpose.BUSINESS_LOGO);
        return fileCheck;
    }
}
