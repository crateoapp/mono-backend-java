package com.crateo.storage.core;

import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_JPEG;
import static com.crateo.storage.core.constant.FileConstants.IMAGEIO_FORMAT_PNG;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.crateo.platform.contracts.error.CommonErrorCode;
import com.crateo.platform.contracts.error.CrateoException;
import com.crateo.platform.contracts.error.ErrorCode;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.idempotency.IdempotencyKey;
import com.crateo.storage.api.dto.command.StoreFileCommand;
import com.crateo.storage.api.enums.FilePurpose;
import com.crateo.platform.core.util.Sha256;
import com.crateo.storage.core.config.StorageProperties;
import com.crateo.storage.core.model.FileRecord;
import com.crateo.storage.core.model.StoreFileFingerprint;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jspecify.annotations.Nullable;

/**
 * Values, builders and assertions shared by storage-core's tests.
 */
public final class StorageTestFixtures {

    public static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");
    public static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    public static final UUID BUSINESS_ID = Ids.newId();
    public static final UUID STORED_BY = Ids.newId();
    public static final IdempotencyKey KEY = IdempotencyKey.of(Ids.newId());
    public static final FilePurpose PURPOSE = FilePurpose.BUSINESS_LOGO;
    public static final String BUCKET = "crateo-files";
    public static final String REGION = "af-south-1";
    public static final String EMULATOR_ENDPOINT = "http://localhost:9090";
    public static final Duration PRESIGN_TTL = Duration.ofMinutes(15);
    public static final int LOGO_SIDE = 128;
    public static final String BLANK = "   ";

    /* ---------- Setting names, for name=value properties ---------- */
    public static final String BUCKET_PROPERTY = "crateo.storage.s3.bucket";
    public static final String REGION_PROPERTY = "crateo.storage.s3.region";
    public static final String ENDPOINT_PROPERTY = "crateo.storage.s3.endpoint";
    public static final String PRESIGN_TTL_PROPERTY = "crateo.storage.s3.presign-ttl";
    private static final String PROPERTY_FORMAT = "%s=%s";

    /**
     * Not instantiable.
     */
    private StorageTestFixtures() {
    }

    /**
     * Returns a PNG image {@code width} by {@code height} pixels.
     *
     * @param width  the width
     * @param height the height
     * @return the file's bytes
     */
    public static byte[] png(int width, int height) {
        return image(IMAGEIO_FORMAT_PNG, width, height);
    }

    /**
     * Returns a JPEG image {@code width} by {@code height} pixels.
     *
     * @param width  the width
     * @param height the height
     * @return the file's bytes
     */
    public static byte[] jpeg(int width, int height) {
        return image(IMAGEIO_FORMAT_JPEG, width, height);
    }

    /**
     * Encodes a blank RGB image {@code width} by {@code height} pixels as {@code format}.
     *
     * @param format the ImageIO format name
     * @param width  the width
     * @param height the height
     * @return the file's bytes
     */
    private static byte[] image(String format, int width, int height) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), format, out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * Builds a logo command for {@code BUSINESS_ID} with {@code content}.
     *
     * @param content the file's bytes
     * @return the command
     */
    public static StoreFileCommand storeCommand(byte[] content) {
        return new StoreFileCommand(KEY, BUSINESS_ID, PURPOSE, STORED_BY, content);
    }

    /**
     * Builds the record of file {@code fileId}, a logo of {@code BUSINESS_ID} with {@code content}, fingerprinted with
     * the content's real digest.
     *
     * @param fileId      the file
     * @param contentType the type its check read
     * @param content     the file's bytes
     * @return the record
     */
    public static FileRecord fileRecord(UUID fileId, String contentType, byte[] content) {
        StoreFileCommand command = storeCommand(content);
        return new FileRecord(fileId, contentType, StoreFileFingerprint.of(command, Sha256.digest(content)), command);
    }

    /**
     * Builds storage settings for {@code BUCKET} in {@code REGION}.
     *
     * @param endpoint      the emulator's URL, or {@code null} for AWS
     * @param publicBaseUrl the public files' base URL, or {@code null} to derive it
     * @return the settings
     */
    public static StorageProperties properties(@Nullable String endpoint, @Nullable String publicBaseUrl) {
        return new StorageProperties(new StorageProperties.S3(BUCKET, REGION, endpoint, PRESIGN_TTL, publicBaseUrl));
    }

    /**
     * Formats a {@code name=value} property for an {@code ApplicationContextRunner}.
     *
     * @param name  the property name
     * @param value its value
     * @return the property
     */
    public static String property(String name, String value) {
        return String.format(PROPERTY_FORMAT, name, value);
    }

    /**
     * Asserts {@code call} fails with {@code COMMON_VALIDATION_FAILED} and {@code detail}.
     *
     * @param call   the call expected to fail
     * @param detail the expected message
     */
    public static void assertValidationFailure(ThrowingCallable call, String detail) {
        assertCrateoFailure(call, CommonErrorCode.VALIDATION_FAILED, detail);
    }

    /**
     * Asserts {@code call} fails with a {@code CrateoException} carrying {@code errorCode} and {@code detail}.
     *
     * @param call      the call expected to fail
     * @param errorCode the expected code
     * @param detail    the expected message
     */
    public static void assertCrateoFailure(ThrowingCallable call, ErrorCode errorCode, String detail) {
        Throwable thrown = catchThrowable(call);
        assertThat(thrown).isInstanceOf(CrateoException.class).hasMessage(detail);
        assertThat(((CrateoException) thrown).errorCode()).isEqualTo(errorCode);
    }
}
