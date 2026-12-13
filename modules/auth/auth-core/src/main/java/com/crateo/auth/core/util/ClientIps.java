package com.crateo.auth.core.util;

import static com.crateo.auth.core.constant.security.RateLimitConstants.FIELD_CLIENT_IP;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IPV6_NETWORK_BYTES;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IPV6_NETWORK_KEY_FORMAT;
import static com.crateo.auth.core.constant.security.RateLimitConstants.IPV6_SEPARATOR;

import com.crateo.platform.contracts.Guards;
import jakarta.validation.constraints.NotBlank;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import org.apache.commons.lang3.Strings;

/**
 * Turns a client IP address into the key its rate limits are counted under: an IPv4 address as it is, an IPv6 address
 * as its /64 network.
 */
public final class ClientIps {

    /**
     * Not instantiable.
     */
    private ClientIps() {
    }

    /**
     * Returns the rate-limit key of {@code clientIp}. An IPv6 address counts under its /64 network, since one
     * subscriber usually holds a whole /64; an IPv4-mapped IPv6 address counts as its IPv4 address. Text that is not a
     * valid IPv6 address, which the servlet container never passes, is returned unchanged.
     *
     * @param clientIp the request's remote address
     * @return the key
     * @throws com.crateo.platform.contracts.error.CrateoException with {@code COMMON_VALIDATION_FAILED} when
     *                                                             {@code clientIp} is blank
     */
    public static String limitKey(@NotBlank String clientIp) {
        Guards.requireNotBlank(clientIp, FIELD_CLIENT_IP);
        if (!Strings.CS.contains(clientIp, IPV6_SEPARATOR)) {
            return clientIp;
        }
        return ipv6Key(clientIp).orElse(clientIp);
    }

    /**
     * Parses {@code clientIp} as an IPv6 literal, without any DNS lookup (text with a colon is never a host name),
     * and returns its /64 network key, or the IPv4 address it maps to.
     *
     * @param clientIp text containing a colon
     * @return the key, or empty when the text is not a valid IPv6 address
     */
    private static Optional<String> ipv6Key(String clientIp) {
        try {
            InetAddress address = InetAddress.getByName(clientIp);
            if (!(address instanceof Inet6Address)) {
                return Optional.of(address.getHostAddress());
            }
            byte[] network = Arrays.copyOf(address.getAddress(), IPV6_NETWORK_BYTES);
            return Optional.of(String.format(IPV6_NETWORK_KEY_FORMAT, HexFormat.of().formatHex(network)));
        } catch (UnknownHostException e) {
            return Optional.empty();
        }
    }
}
