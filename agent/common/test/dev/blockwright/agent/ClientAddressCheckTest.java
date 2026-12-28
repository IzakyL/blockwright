package dev.blockwright.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.multiplayer.resolver.AddressCheck;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

class ClientAddressCheckTest {
    private final AtomicInteger downloads = new AtomicInteger();
    private final ClientAddressCheck check = new ClientAddressCheck(() -> {
        downloads.incrementAndGet();
        return new AddressCheck() {
            @Override
            public boolean isAllowed(ResolvedServerAddress address) {
                return false;
            }

            @Override
            public boolean isAllowed(ServerAddress address) {
                return false;
            }
        };
    });

    // ServerAddress opens the game's log files when it initialises, so host names are checked as strings.
    @Test
    void knowsThisMachineByName() {
        for (String host : new String[] {"127.0.0.1", "127.0.0.2", "localhost", "LOCALHOST", "::1"}) {
            assertTrue(ClientAddressCheck.isLoopback(host), host);
        }
        for (String host : new String[] {"203.0.113.7", "localhost.example.com", "example.com", ""}) {
            assertFalse(ClientAddressCheck.isLoopback(host), host);
        }
    }

    @Test
    void joinsThisMachineWithoutTheBlockList() throws Exception {
        assertTrue(check.isAllowed(resolved("127.0.0.1")));
        assertTrue(check.isAllowed(resolved("::1")));
        assertEquals(0, downloads.get());
    }

    @Test
    void appliesTheBlockListToOtherServers() throws Exception {
        assertFalse(check.isAllowed(resolved("203.0.113.7")));
        assertFalse(check.isAllowed(resolved("203.0.113.8")));
        assertEquals(1, downloads.get());
    }

    private static ResolvedServerAddress resolved(String host) throws Exception {
        return ResolvedServerAddress.from(new InetSocketAddress(InetAddress.getByName(host), 25565));
    }
}
