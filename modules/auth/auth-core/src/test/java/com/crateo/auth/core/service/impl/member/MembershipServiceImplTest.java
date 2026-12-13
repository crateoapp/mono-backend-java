package com.crateo.auth.core.service.impl.member;

import static com.crateo.auth.core.AuthTestFixtures.AUTH_VERSION;
import static com.crateo.auth.core.AuthTestFixtures.EMAIL;
import static com.crateo.auth.core.AuthTestFixtures.FIRST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.LAST_NAME;
import static com.crateo.auth.core.AuthTestFixtures.identity;
import static com.crateo.auth.core.constant.AuthConstants.AUTH_MODULE;
import static com.crateo.auth.core.constant.user.UserConstants.ACCESS_CACHE_KEY_FORMAT;
import static com.crateo.auth.core.constant.user.UserConstants.ALL_LOCATIONS_ID;
import static com.crateo.platform.core.cache.CacheConstants.CACHE_KEY_PREFIX;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_KEY_FORMAT;
import static com.crateo.platform.core.cache.CacheConstants.GENERATIONAL_SEGMENT;
import static com.crateo.platform.security.SecurityConstants.ALL_LOCATIONS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.crateo.auth.core.config.AuthProperties;
import com.crateo.auth.core.enums.MembershipStatus;
import com.crateo.auth.core.model.member.MembershipGrant;
import com.crateo.auth.core.model.session.SessionAccess;
import com.crateo.auth.core.model.session.SessionUser;
import com.crateo.auth.core.repo.AppUserRepo;
import com.crateo.auth.core.repo.MembershipRepo;
import com.crateo.platform.contracts.id.Ids;
import com.crateo.platform.contracts.security.Role;
import com.crateo.platform.contracts.tenant.TenantId;
import com.crateo.platform.core.cache.GenerationalCachingTemplateService;
import com.crateo.platform.core.cache.GenerationalKey;
import com.crateo.platform.core.cache.GenerationalRead;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;

/**
 * Unit tests for {@code MembershipServiceImpl} over stubbed repositories and a stubbed generational cache: grouping
 * grants into the {@code acl} shape, each cache outcome (disabled, hit, miss with or without a write-back,
 * unavailable), the session access read with the user's authorization version and identity, and eviction.
 */
class MembershipServiceImplTest {

    private static final String ACTIVE = MembershipStatus.ACTIVE.name();
    private static final Duration TTL = Duration.ofHours(24);
    private static final Duration TIMEOUT = Duration.ofMillis(50);
    private static final long GENERATION = 4L;

    private final MembershipRepo membershipRepo = mock(MembershipRepo.class);
    private final AppUserRepo appUserRepo = mock(AppUserRepo.class);
    private final GenerationalCachingTemplateService generationalCachingTemplateService =
            mock(GenerationalCachingTemplateService.class);
    private final UUID userId = Ids.newId();
    private final UUID businessId = Ids.newId();
    private final UUID otherBusinessId = Ids.newId();
    private final UUID locationId = Ids.newId();
    private final UUID otherLocationId = Ids.newId();
    private final TenantId tenantId = TenantId.of(businessId);
    private final GenerationalKey key = new GenerationalKey(String.format(GENERATIONAL_KEY_FORMAT, CACHE_KEY_PREFIX,
            AUTH_MODULE, GENERATIONAL_SEGMENT, String.format(ACCESS_CACHE_KEY_FORMAT, userId)));
    private final Map<UUID, Map<String, Role>> access = Map.of(
            businessId, Map.of(ALL_LOCATIONS, Role.OWNER, locationId.toString(), Role.SALES),
            otherBusinessId, Map.of(otherLocationId.toString(), Role.MANAGER));

    /**
     * Verifies {@code activeAccess} groups roles by business, keys every-location roles as {@code "*"} and others by
     * location ID, and returns maps callers can't modify. With the cache disabled, Redis is never touched.
     */
    @Test
    void activeAccessGroupsByBusinessAndLocation() {
        stubGrants();

        Map<UUID, Map<String, Role>> loaded = membershipService(false).activeAccess(userId);
        Map<String, Role> businessAccess = loaded.get(businessId);

        assertThat(loaded).isEqualTo(access);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> loaded.remove(businessId));
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> businessAccess.remove(ALL_LOCATIONS));
        verifyNoInteractions(generationalCachingTemplateService);
    }

    /**
     * Verifies {@code activeAccess} is empty for a user with no active grant.
     */
    @Test
    void activeAccessEmptyWithoutGrants() {
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of());

        assertThat(membershipService(false).activeAccess(userId)).isEmpty();
    }

    /**
     * Verifies a cache hit is returned as an unmodifiable copy without reading MySQL.
     */
    @Test
    void activeAccessReturnsCacheHit() {
        Map<UUID, Map<String, Role>> cached = new HashMap<>();
        cached.put(businessId, new HashMap<>(access.get(businessId)));
        cachedRead(new GenerationalRead.Hit<>(cached));

        Map<UUID, Map<String, Role>> read = membershipService(true).activeAccess(userId);
        Map<String, Role> businessAccess = read.get(businessId);

        assertThat(read).isEqualTo(cached);
        assertThatExceptionOfType(UnsupportedOperationException.class).isThrownBy(() -> read.remove(businessId));
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> businessAccess.remove(ALL_LOCATIONS));
        verifyNoInteractions(membershipRepo);
    }

    /**
     * Verifies a miss loads from MySQL and writes the access back in the background, under the generation read with
     * the miss.
     */
    @Test
    void activeAccessLoadsAndCachesOnMiss() {
        stubGrants();
        cachedRead(new GenerationalRead.Miss<>(GENERATION));

        assertThat(membershipService(true).activeAccess(userId)).isEqualTo(access);
        verify(generationalCachingTemplateService).setIfGeneration(true, access, key, GENERATION, TTL, TIMEOUT);
    }

    /**
     * Verifies a miss for a user with no access caches nothing, so a membership granted later is seen at once.
     */
    @Test
    void activeAccessCachesNothingWhenEmpty() {
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of());
        cachedRead(new GenerationalRead.Miss<>(GENERATION));

        assertThat(membershipService(true).activeAccess(userId)).isEmpty();
        verify(generationalCachingTemplateService, never())
                .setIfGeneration(anyBoolean(), any(), any(), anyLong(), any(), any());
    }

    /**
     * Verifies an unavailable cache falls back to MySQL without trying to write back.
     */
    @Test
    void activeAccessLoadsWhenCacheUnavailable() {
        stubGrants();
        cachedRead(new GenerationalRead.Unavailable<>());

        assertThat(membershipService(true).activeAccess(userId)).isEqualTo(access);
        verify(generationalCachingTemplateService, never())
                .setIfGeneration(anyBoolean(), any(), any(), anyLong(), any(), any());
    }

    /**
     * Verifies {@code sessionAccess} builds the access token's content from the business's roles and the user's
     * authorization version and identity.
     */
    @Test
    void sessionAccessBuildsFromAccess() {
        when(appUserRepo.findSessionUserById(userId)).thenReturn(Optional.of(sessionUser()));
        stubGrants();

        Optional<SessionAccess> session = membershipService(false).sessionAccess(userId, tenantId);

        assertThat(session)
                .contains(new SessionAccess(userId, tenantId, access.get(businessId), AUTH_VERSION, identity()));
    }

    /**
     * Verifies {@code sessionAccess} is empty for an unknown user, without reading the access.
     */
    @Test
    void sessionAccessEmptyForUnknownUser() {
        when(appUserRepo.findSessionUserById(userId)).thenReturn(Optional.empty());

        assertThat(membershipService(false).sessionAccess(userId, tenantId)).isEmpty();
        verifyNoInteractions(membershipRepo);
    }

    /**
     * Verifies {@code sessionAccess} is empty when the user has no active role in the business.
     */
    @Test
    void sessionAccessEmptyWithoutRoleInBusiness() {
        when(appUserRepo.findSessionUserById(userId)).thenReturn(Optional.of(sessionUser()));
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of(
                new MembershipGrant(otherBusinessId, otherLocationId, Role.MANAGER.name())));

        assertThat(membershipService(false).sessionAccess(userId, tenantId)).isEmpty();
    }

    /**
     * Verifies {@code evictAccess} invalidates the user's key with the cache's TTL and timeout, returning the
     * outcome.
     */
    @Test
    void evictAccessInvalidatesKey() {
        when(generationalCachingTemplateService.invalidate(key, TTL, TIMEOUT)).thenReturn(true);

        assertThat(membershipService(true).evictAccess(userId)).isTrue();
    }

    /**
     * Builds the service with the access cache on or off; the cache's key helper runs for real.
     *
     * @param enabled whether the access cache is on
     * @return the service
     */
    private MembershipServiceImpl membershipService(boolean enabled) {
        AuthProperties properties = mock(AuthProperties.class);
        when(properties.accessCache()).thenReturn(new AuthProperties.AccessCache(enabled, TTL, TIMEOUT));
        doCallRealMethod().when(generationalCachingTemplateService).getGenerationalKey(anyString(), anyString());
        return new MembershipServiceImpl(appUserRepo, properties, membershipRepo, generationalCachingTemplateService);
    }

    /**
     * Stubs the grants behind {@code access}: an every-location and a location role in the business, and a location
     * role in the other business.
     */
    private void stubGrants() {
        when(membershipRepo.findGrants(userId, ACTIVE)).thenReturn(List.of(
                new MembershipGrant(businessId, ALL_LOCATIONS_ID, Role.OWNER.name()),
                new MembershipGrant(businessId, locationId, Role.SALES.name()),
                new MembershipGrant(otherBusinessId, otherLocationId, Role.MANAGER.name())));
    }

    /**
     * Returns the user as {@code AppUserRepo.findSessionUserById} reads them: {@code AUTH_VERSION} and
     * {@code identity()}.
     *
     * @return the session user
     */
    private static SessionUser sessionUser() {
        return new SessionUser(AUTH_VERSION, FIRST_NAME, LAST_NAME, null, EMAIL);
    }

    /**
     * Stubs the cache read of the user's key to return {@code read}.
     *
     * @param read the cache's answer
     */
    private void cachedRead(GenerationalRead<Map<UUID, Map<String, Role>>> read) {
        doReturn(read).when(generationalCachingTemplateService)
                .getWithGeneration(eq(key), anyAccessType(), eq(TIMEOUT));
    }

    /**
     * Matches any access type reference, picking the {@code TypeReference} overload of {@code getWithGeneration}.
     *
     * @return the matcher's placeholder
     */
    private static TypeReference<Map<UUID, Map<String, Role>>> anyAccessType() {
        return any();
    }
}
