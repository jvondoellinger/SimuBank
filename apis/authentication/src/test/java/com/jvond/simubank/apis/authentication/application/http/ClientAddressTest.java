package com.jvond.simubank.apis.authentication.application.http;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import java.net.InetSocketAddress;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientAddressTest {
    private final ClientAddress addresses = new ClientAddress("10.1.0.0/16", "CF-Connecting-IP");

    @Test
    void untrustedPeerCannotSupplyItsOwnClientAddress() {
        var request = MockServerHttpRequest.get("/")
            .remoteAddress(new InetSocketAddress("10.2.0.1", 1234))
            .header("CF-Connecting-IP", "203.0.113.8")
            .build();
        assertEquals("10.2.0.1", addresses.resolve(request));
    }

    @Test
    void onlySingleNumericAddressFromTrustedPeerIsAccepted() {
        var trusted = new InetSocketAddress("10.1.0.1", 1234);
        var valid = MockServerHttpRequest.get("/")
            .remoteAddress(trusted)
            .header("CF-Connecting-IP", "203.0.113.8")
            .build();
        assertEquals("203.0.113.8", addresses.resolve(valid));
        var forged = MockServerHttpRequest.get("/")
            .remoteAddress(trusted)
            .header("CF-Connecting-IP", "203.0.113.8, 198.51.100.7")
            .build();
        assertEquals("10.1.0.1", addresses.resolve(forged));
    }
}
