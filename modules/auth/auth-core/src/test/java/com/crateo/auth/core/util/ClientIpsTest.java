package com.crateo.auth.core.util;

import static com.crateo.auth.core.AuthTestFixtures.CLIENT_IP;
import static com.crateo.auth.core.AuthTestFixtures.assertValidationFailure;
import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IPV6_NETWORK_KEY_FORMAT;
import static com.crateo.platform.contracts.Constants.MSG_BLANK;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@code ClientIps.limitKey}: IPv4 kept as is, IPv6 reduced to its /64 network, IPv4-mapped IPv6
 * reduced to the IPv4 address, and an unparseable value kept as is.
 */
class ClientIpsTest {

    private static final String IPV6 = "2001:db8:85a3:1:8a2e:370:7334:1";
    private static final String SAME_NETWORK_IPV6 = "2001:db8:85a3:1:ffff:ffff:ffff:ffff";
    private static final String IPV6_NETWORK_HEX = "20010db885a30001";
    private static final String IPV4_MAPPED_IPV6 = "::ffff:" + CLIENT_IP;
    private static final String NOT_AN_ADDRESS = "zz:not:an:address";
    private static final String BLANK = " ";

    /**
     * Verifies an IPv4 address is its own key.
     */
    @Test
    void keepsIpv4() {
        assertThat(ClientIps.limitKey(CLIENT_IP)).isEqualTo(CLIENT_IP);
    }

    /**
     * Verifies an IPv6 address is keyed by its /64 network, so one client can't rotate through its own network.
     */
    @Test
    void keysIpv6ByNetwork() {
        String key = ClientIps.limitKey(IPV6);

        assertThat(key).isEqualTo(String.format(IPV6_NETWORK_KEY_FORMAT, IPV6_NETWORK_HEX));
        assertThat(ClientIps.limitKey(SAME_NETWORK_IPV6)).isEqualTo(key);
    }

    /**
     * Verifies an IPv4-mapped IPv6 address is keyed like the IPv4 address it carries.
     */
    @Test
    void keysIpv4MappedIpv6AsIpv4() {
        assertThat(ClientIps.limitKey(IPV4_MAPPED_IPV6)).isEqualTo(CLIENT_IP);
    }

    /**
     * Verifies a value with a colon that is not an address is used as it is, without a lookup.
     */
    @Test
    void keepsUnparseableValue() {
        assertThat(ClientIps.limitKey(NOT_AN_ADDRESS)).isEqualTo(NOT_AN_ADDRESS);
    }

    /**
     * Verifies a blank IP is rejected with {@code MSG_BLANK}.
     */
    @Test
    void rejectsBlank() {
        assertValidationFailure(() -> ClientIps.limitKey(BLANK), String.format(MSG_BLANK, FIELD_CLIENT_IP));
    }
}
