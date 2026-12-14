package com.crateo.inventory.core.dto.request.category;

import static com.crateo.inventory.core.constant.category.CategoryConstants.MAX_CATEGORY_NAME_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /categories}.
 *
 * @param name the name, unique in the business ignoring case and accents; stored trimmed, with single spaces
 */
public record CategoryReq(
        @NotBlank @Size(max = MAX_CATEGORY_NAME_LENGTH) String name
) {
}
