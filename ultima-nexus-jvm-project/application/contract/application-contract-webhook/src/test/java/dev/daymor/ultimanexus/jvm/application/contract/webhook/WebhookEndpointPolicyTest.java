/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the address classification and the endpoint policy.
 *
 * <p>
 * The addresses under test live in resource files beside this class, one per line, so a case is added without
 * touching the code and the code holds no address literal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookEndpointPolicyTest {

    /** The only scheme of the strict policy. */
    private static final String HTTPS = "https";

    /** The host name the staged resolver answers for. */
    private static final String STAGED_HOST = "rebind.example.test";

    /** The endpoint on the staged host. */
    private static final URI STAGED_ENDPOINT = URI.create("https://rebind.example.test/h");

    /** The message part of a host that does not resolve. */
    private static final String DOES_NOT_RESOLVE = "does not resolve";

    /** A public address. */
    private static final byte[] PUBLIC = {
        93, (byte) 184, (byte) 216, 34
    };

    /** The cloud metadata address. */
    private static final byte[] METADATA = {
        (byte) 169, (byte) 254, (byte) 169, (byte) 254
    };

    /** An IPv4-mapped private address. */
    private static final byte[] MAPPED_PRIVATE = {
        0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xFF, (byte) 0xFF, 10, 0, 0, 1
    };

    /** A private address. */
    private static final byte[] PRIVATE = {
        10, 0, 0, 7
    };

    static Stream<String> refusedIpv4() throws IOException {

        return lines("refused-ipv4.txt");
    }

    static Stream<String> acceptedIpv4() throws IOException {

        return lines("accepted-ipv4.txt");
    }

    static Stream<String> refusedIpv6() throws IOException {

        return lines("refused-ipv6.txt");
    }

    static Stream<String> acceptedIpv6() throws IOException {

        return lines("accepted-ipv6.txt");
    }

    @ParameterizedTest
    @MethodSource({
        "refusedIpv4", "refusedIpv6"
    })
    void shouldRefuseEveryNonPublicAddressAndTheIpv4TheyEmbed(final String address) throws UnknownHostException {

        assertThat(EndpointAddresses.isRefused(InetAddress.getByName(address))).as(address).isTrue();
    }

    @ParameterizedTest
    @MethodSource({
        "acceptedIpv4", "acceptedIpv6"
    })
    void shouldAcceptPublicAddressesNextToTheRefusedRanges(final String address) throws UnknownHostException {

        assertThat(EndpointAddresses.isRefused(InetAddress.getByName(address))).as(address).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://127.0.0.1/hook", "https://localhost/hook", "https://[::1]/hook", "https://[::ffff:127.0.0.1]/hook",
        "https://169.254.169.254/latest/meta-data", "https://[fd00::1]/hook", "https://10.0.0.5:8443/hook",
        "https://2130706433/hook", "https://127.1/hook", "https://0.0.0.0/hook"
    })
    void shouldRefuseRegistrationOfEndpointOnPrivateAddress(final String endpoint) {

        assertThatThrownBy(() -> WebhookEndpointPolicy.strict().requireAcceptable(URI.create(endpoint)))
            .isInstanceOf(WebhookEndpointRejectedException.class)
            .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://93.184.216.34/hook", "ftp://93.184.216.34/hook", "file:///etc/passwd", "gopher://93.184.216.34/",
        "//93.184.216.34/hook", "https://user:secret@93.184.216.34/hook", "https:///hook", "https:opaque"
    })
    void shouldRefuseRegistrationOfUnsafeSchemeOrShape(final String endpoint) {

        assertThatThrownBy(() -> WebhookEndpointPolicy.strict().requireAcceptable(URI.create(endpoint)))
            .isInstanceOf(WebhookEndpointRejectedException.class);
    }

    @Test
    void shouldAcceptHttpsEndpointOnPublicAddress() {

        assertThatCode(() -> WebhookEndpointPolicy.strict()
            .requireAcceptable(URI.create("https://93.184.216.34:8443/hooks/orders?x=1"))).doesNotThrowAnyException();
        assertThatCode(
            () -> WebhookEndpointPolicy.strict().requireAcceptable(URI.create("HTTPS://[2606:4700:4700::1111]/h")))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseHostWithAnyPrivateAddressAmongPublicOnes() throws UnknownHostException {

        final WebhookEndpointPolicy policy = staged(new AtomicReference<>(List.of(PUBLIC, PRIVATE)));

        assertThatThrownBy(() -> policy.requireAcceptable(STAGED_ENDPOINT))
            .isInstanceOf(WebhookEndpointRejectedException.class)
            .hasMessageContaining(InetAddress.getByAddress(PRIVATE).getHostAddress());
    }

    @Test
    void shouldAcceptHostThatDoesNotResolveYetAtRegistrationButRefuseItAtDelivery() {

        final WebhookEndpointPolicy policy = new WebhookEndpointPolicy(Set.of(HTTPS), false, false, host -> {

            throw new UnknownHostException(host);
        });

        assertThatCode(() -> policy.requireAcceptable(STAGED_ENDPOINT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> policy.requireDeliverable(STAGED_ENDPOINT))
            .isInstanceOf(WebhookEndpointRejectedException.class)
            .hasMessageContaining(DOES_NOT_RESOLVE);
    }

    // DNS rebinding: the name was public when registered and points at the metadata service when delivered.
    @Test
    void shouldRefuseDeliveryWhenHostResolvesToPrivateAddressAfterRegistration() throws UnknownHostException {

        final AtomicReference<List<byte[]>> answer = new AtomicReference<>(List.of(PUBLIC));
        final WebhookEndpointPolicy policy = staged(answer);

        assertThatCode(() -> policy.requireAcceptable(STAGED_ENDPOINT)).doesNotThrowAnyException();
        assertThatCode(() -> policy.requireDeliverable(STAGED_ENDPOINT)).doesNotThrowAnyException();
        answer.set(List.of(METADATA));
        assertThatThrownBy(() -> policy.requireDeliverable(STAGED_ENDPOINT))
            .isInstanceOf(WebhookEndpointRejectedException.class)
            .hasMessageContaining(InetAddress.getByAddress(METADATA).getHostAddress());
    }

    @Test
    void shouldAcceptPrivateAddressesAndHttpOnlyWhenConfiguredTo() {

        final WebhookEndpointPolicy open
            = new WebhookEndpointPolicy(Set.of("http", HTTPS), true, false, InetAddress::getAllByName);

        assertThatCode(() -> open.requireAcceptable(URI.create("http://127.0.0.1:8080/hook")))
            .doesNotThrowAnyException();
        assertThatCode(() -> open.requireDeliverable(URI.create("http://[::1]:8080/hook"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> open.requireAcceptable(URI.create("ftp://127.0.0.1/hook")))
            .isInstanceOf(WebhookEndpointRejectedException.class);
        assertThat(open.permitsAddress(InetAddress.getLoopbackAddress())).isTrue();
    }

    @Test
    void shouldFollowNoRedirectsAndPermitNoRefusedAddressByDefault() throws UnknownHostException {

        final WebhookEndpointPolicy strict = WebhookEndpointPolicy.strict();

        assertThat(strict.followRedirects()).isFalse();
        assertThat(strict.allowedSchemes()).containsExactly(HTTPS);
        assertThat(strict.permitsAddress(InetAddress.getByAddress(METADATA))).isFalse();
        assertThat(strict.permitsAddress(InetAddress.getByAddress(MAPPED_PRIVATE))).isFalse();
        assertThat(strict.permitsAddress(InetAddress.getByAddress(PUBLIC))).isTrue();
    }

    private static WebhookEndpointPolicy staged(final AtomicReference<List<byte[]>> answer) {

        return new WebhookEndpointPolicy(Set.of(HTTPS), false, false, host -> {

            final List<byte[]> current = answer.get();
            final InetAddress[] resolved = new InetAddress[current.size()];

            for (int index = 0; index < resolved.length; index++) {

                resolved[index] = InetAddress.getByAddress(STAGED_HOST, current.get(index));
            }
            return resolved;
        });
    }

    private static Stream<String> lines(final String resource) throws IOException {

        try (InputStream input = WebhookEndpointPolicyTest.class.getResourceAsStream(resource)) {

            return new String(input.readAllBytes(), StandardCharsets.UTF_8).lines().filter(line -> !line.isBlank());
        }
    }
}
