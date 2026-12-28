package dev.blockwright.agent;

import com.google.common.net.InetAddresses;

import net.minecraft.client.multiplayer.resolver.AddressCheck;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.util.function.Supplier;

/**
 * Lets a client join a server on this machine without Mojang's list of blocked servers. Vanilla downloads that list
 * before the first connection to any address, and a download that never answers leaves the client connecting for good.
 * The list is still fetched, once, for the first address that is not loopback.
 */
public final class ClientAddressCheck implements AddressCheck {
    private final Supplier<AddressCheck> service;
    private AddressCheck remote;

    public ClientAddressCheck(Supplier<AddressCheck> service) {
        this.service = service;
    }

    @Override
    public boolean isAllowed(ResolvedServerAddress address) {
        return address.asInetSocketAddress().getAddress().isLoopbackAddress() || remote().isAllowed(address);
    }

    @Override
    public boolean isAllowed(ServerAddress address) {
        return isLoopback(address.getHost()) || remote().isAllowed(address);
    }

    // The name as typed: looking up any other one here could block just as the download does.
    private static boolean isLoopback(String host) {
        return host.equalsIgnoreCase("localhost")
            || InetAddresses.isInetAddress(host) && InetAddresses.forString(host).isLoopbackAddress();
    }

    private synchronized AddressCheck remote() {
        if (remote == null) {
            remote = service.get();
        }
        return remote;
    }
}
