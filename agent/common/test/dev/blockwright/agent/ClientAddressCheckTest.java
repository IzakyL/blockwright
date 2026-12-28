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

    @Test
    void joinsThisMachineWithoutTheBlockList() throws Exception {
        for (String host : new String[] {"127.0.0.1", "127.0.0.2", "localhost", "LOCALHOST", "[::1]"}) {
            assertTrue(check.isAllowed(ServerAddress.parseString(host + ":25570")), host);
        }
        assertTrue(check.isAllowed(resolved("127.0.0.1")));
        assertTrue(check.isAllowed(resolved("::1")));
        assertEquals(0, downloads.get());
    }

    @Test
    void appliesTheBlockListToOtherServers() throws Exception {
        assertFalse(check.isAllowed(ServerAddress.parseString("203.0.113.7:25565")));
        assertFalse(check.isAllowed(ServerAddress.parseString("localhost.example.com")));
        assertFalse(check.isAllowed(resolved("203.0.113.7")));
        assertEquals(1, downloads.get());
    }

    private static ResolvedServerAddress resolved(String host) throws Exception {
        return ResolvedServerAddress.from(new InetSocketAddress(InetAddress.getByName(host), 25565));
    }
}
