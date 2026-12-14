package com.crateo.customer.core.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.web.multipart.MultipartFile;

/**
 * Multipart body of {@code PUT /business/logo}. StorageModule checks the image: a PNG or JPEG of at most 1 MB, 64 to
 * 2048 pixels on each side.
 *
 * @param version the settings version the caller last read; an upload on top of a newer one is refused
 * @param file    the logo image
 */
public record BusinessLogoReq(
        @NotNull @PositiveOrZero Long version,
        @NotNull MultipartFile file
) {
}
