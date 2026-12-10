/**
 * Caching and other key-value operations on Redis: the {@code CachingTemplateService} contract and its Redis
 * implementation, which never throws, so a Redis outage only costs a cache miss.
 */
@NullMarked
package com.crateo.platform.core.cache;

import org.jspecify.annotations.NullMarked;
