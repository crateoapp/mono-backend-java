package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.user.UserConstants.ACCESS_CACHE_KEY_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.MembershipGrant;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.SessionUser;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.auth.core.service.member.MembershipService;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.cache.GenerationalCachingTemplateService;
import com.crateo.platform.core.cache.GenerationalKey;
import com.crateo.platform.core.cache.GenerationalRead.Hit;
import com.crateo.platform.core.cache.GenerationalRead.Miss;
import com.crateo.platform.core.cache.GenerationalRead.Unavailable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.collections4.MapUtils;
import org.springframework.stereotype.Service;
import tools.jackson.core.type.TypeReference;

/**
 * The {@code MembershipService} implementation; its behaviour, constraints and method documentation live on the
 * interface.
 *
 * <p>A miss loads from MySQL and writes back with {@code GenerationalCachingTemplateService.setIfGeneration}, so a
 * load that raced {@code evictAccess} never stores the old access. The methods open no transaction of their own: each
 * repository query runs in its own read-only one, so a cache hit touches no database.
 */
@Service
public class MembershipServiceImpl implements MembershipService {

    private static final TypeReference<Map<UUID, Map<String, Role>>> ACCESS_TYPE = new TypeReference<>() {
    };

    private final MembershipRepo membershipRepo;
    private final AppUserRepo appUserRepo;
    private final GenerationalCachingTemplateService generationalCachingTemplateService;
    private final AuthProperties.AccessCache accessCache;

    /**
     * Creates the service.
     *
     * @param appUserRepo                        the user rows, for the authorization version and identity
     * @param properties                         the auth settings, for the access cache
     * @param membershipRepo                     the membership rows
     * @param generationalCachingTemplateService the Redis read-through cache
     */
    public MembershipServiceImpl(
            AppUserRepo appUserRepo,
            AuthProperties properties,
            MembershipRepo membershipRepo,
            GenerationalCachingTemplateService generationalCachingTemplateService
    ) {
        this.membershipRepo = membershipRepo;
        this.appUserRepo = appUserRepo;
        this.generationalCachingTemplateService = generationalCachingTemplateService;
        this.accessCache = properties.accessCache();
    }

    @Override
    public Map<UUID, Map<String, Role>> activeAccess(UUID userId) {
        if (!accessCache.enabled()) {
            return loadAccess(userId);
        }
        GenerationalKey key = accessKey(userId);
        return switch (generationalCachingTemplateService.getWithGeneration(key, ACCESS_TYPE, accessCache.timeout())) {
            case Hit(var access) -> immutable(access);
            case Miss(long generation) -> loadAndCache(userId, key, generation);
            case Unavailable() -> loadAccess(userId);
        };
    }

    @Override
    public Optional<SessionAccess> sessionAccess(UUID userId, TenantId tenantId) {
        Optional<SessionUser> user = appUserRepo.findSessionUserById(userId);
        if (user.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Role> acl = activeAccess(userId).getOrDefault(tenantId.value(), Map.of());
        if (MapUtils.isEmpty(acl)) {
            return Optional.empty();
        }
        return Optional.of(new SessionAccess(userId, tenantId, acl, user.get().authVersion(), user.get().identity()));
    }

    @Override
    public boolean evictAccess(UUID userId) {
        return generationalCachingTemplateService.invalidate(
                accessKey(userId), accessCache.ttl(), accessCache.timeout());
    }

    /**
     * Loads {@code userId}'s access from MySQL and, when it is not empty, writes it back in the background under
     * {@code key}, provided the key's generation is still {@code generation}.
     *
     * @param userId     the user
     * @param key        the cache key
     * @param generation the generation read with the miss
     * @return the access
     */
    private Map<UUID, Map<String, Role>> loadAndCache(UUID userId, GenerationalKey key, long generation) {
        Map<UUID, Map<String, Role>> access = loadAccess(userId);
        if (MapUtils.isNotEmpty(access)) {
            generationalCachingTemplateService.setIfGeneration(
                    true, access, key, generation, accessCache.ttl(), accessCache.timeout());
        }
        return access;
    }

    /**
     * Loads the access of every active membership of {@code userId} from MySQL in one query, grouped by business, then
     * by location key: {@code "*"} for every location, otherwise the location ID as text.
     *
     * @param userId the user
     * @return unmodifiable maps of role per location, keyed by business
     */
    private Map<UUID, Map<String, Role>> loadAccess(UUID userId) {
        List<MembershipGrant> grants = membershipRepo.findGrants(userId, MembershipStatus.ACTIVE.name());
        Map<UUID, Map<String, Role>> access = HashMap.newHashMap(grants.size());
        grants.forEach(grant -> {
            UUID locationId = grant.locationId();
            String location = ALL_LOCATIONS_ID.equals(locationId) ? ALL_LOCATIONS : locationId.toString();
            access.computeIfAbsent(grant.businessId(), business -> new HashMap<>()).put(location, grant.role());
        });
        return immutable(access);
    }

    /**
     * Returns the cache key of {@code userId}'s access.
     *
     * @param userId the user
     * @return {@code crateo:auth:cache:access:<userId>}
     */
    private GenerationalKey accessKey(UUID userId) {
        return generationalCachingTemplateService.getGenerationalKey(
                AUTH_MODULE, String.format(ACCESS_CACHE_KEY_FORMAT, userId));
    }

    /**
     * Returns an unmodifiable copy of {@code access}, inner maps included.
     *
     * @param access the role per location, keyed by business
     * @return the copy
     */
    private static Map<UUID, Map<String, Role>> immutable(Map<UUID, Map<String, Role>> access) {
        Map<UUID, Map<String, Role>> copy = HashMap.newHashMap(access.size());
        access.forEach((business, roles) -> copy.put(business, Map.copyOf(roles)));
        return Map.copyOf(copy);
    }
}
