package com.jvond.simubank.apis.authentication.application.http;

import io.netty.util.NetUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

@Component
public final class ClientAddress {
    private final List<Network> trustedProxies;
    private final String trustedHeader;

    public ClientAddress(
        @Value("${authentication.http.trusted-proxy-cidrs:}") String cidrs,
        @Value("${authentication.http.trusted-client-ip-header:CF-Connecting-IP}") String trustedHeader) {
        this.trustedProxies = parseNetworks(cidrs);
        if (!trustedHeader.matches("[A-Za-z0-9-]+"))
            throw new IllegalArgumentException("Invalid trusted client IP header.");
        this.trustedHeader = trustedHeader;
    }

    public String resolve(ServerHttpRequest request) {
        var remote = request.getRemoteAddress();
        if (remote == null || remote.getAddress() == null)
            return "unknown";
        InetAddress peer = remote.getAddress();
        if (trustedProxies.stream().noneMatch(network -> network.contains(peer.getAddress())))
            return peer.getHostAddress();
        List<String> values = request.getHeaders().get(trustedHeader);
        if (values == null || values.size() != 1)
            return peer.getHostAddress();
        byte[] client = numericAddress(values.getFirst());
        if (client == null)
            return peer.getHostAddress();
        try {
            return InetAddress.getByAddress(client).getHostAddress();
        } catch (UnknownHostException error) {
            return peer.getHostAddress();
        }
    }

    public static Predicate<String> matchesAnyNetwork(String cidrs) {
        List<Network> networks = parseNetworks(cidrs);
        return value -> {
            byte[] address = numericAddress(value);
            return address != null && networks.stream().anyMatch(network -> network.contains(address));
        };
    }

    private static List<Network> parseNetworks(String cidrs) {
        return Arrays.stream(cidrs.split(",", -1))
            .map(String::strip)
            .filter(value -> !value.isEmpty())
            .map(Network::parse)
            .toList();
    }

    private static byte[] numericAddress(String value) {
        if (!NetUtil.isValidIpV4Address(value) && !NetUtil.isValidIpV6Address(value))
            return null;
        if (value.contains("%") || value.contains("[") || value.contains("]"))
            return null;
        return NetUtil.createByteArrayFromIpAddressString(value);
    }

    private record Network(byte[] address, int prefix) {
        private static Network parse(String cidr) {
            String[] parts = cidr.split("/", -1);
            if (parts.length != 2)
                throw new IllegalArgumentException("Expected an IP address and CIDR prefix.");
            byte[] address = numericAddress(parts[0]);
            int prefix = Integer.parseInt(parts[1]);
            if (address == null || prefix <= 0 || prefix > address.length * 8)
                throw new IllegalArgumentException("Invalid CIDR block.");
            return new Network(address, prefix);
        }

        private boolean contains(byte[] candidate) {
            if (candidate.length != address.length)
                return false;
            int wholeBytes = prefix / 8;
            for (int i = 0; i < wholeBytes; i++)
                if (candidate[i] != address[i])
                    return false;
            int remaining = prefix % 8;
            if (remaining == 0)
                return true;
            int mask = 0xff << (8 - remaining);
            return (candidate[wholeBytes] & mask) == (address[wholeBytes] & mask);
        }
    }
}
