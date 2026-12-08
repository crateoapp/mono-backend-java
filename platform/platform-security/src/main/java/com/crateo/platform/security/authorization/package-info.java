/**
 * Decides what the signed-in user may do, and where: the role-to-permission matrix of PRD §5 and the {@code authz}
 * bean that {@code @PreAuthorize} expressions call. Non-null by default, exceptions marked {@code @Nullable}.
 */
@NullMarked
package com.crateo.platform.security.authorization;

import org.jspecify.annotations.NullMarked;
