package org.renwixx.stopwatch;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Server;
import org.bukkit.Sound;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Spigot 1.21+ resolves Sound constants via Bukkit.getRegistry() in Sound.<clinit>.
final class BukkitTestBootstrap {

	private static boolean initialized;

	private BukkitTestBootstrap() {
	}

	static synchronized void ensureInitialized() {
		if (initialized)
			return;

		if (Bukkit.getServer() == null) {
			Server server = mock(Server.class);
			when(server.getLogger()).thenReturn(Logger.getLogger("BukkitTest"));
			when(server.getName()).thenReturn("TestServer");
			when(server.getVersion()).thenReturn("1.21.4");
			when(server.getBukkitVersion()).thenReturn("1.21.4");
			when(server.getRegistry(any())).thenAnswer(inv -> createStubRegistry(inv.getArgument(0)));
			Bukkit.setServer(server);
		}

		// Force Sound.<clinit> before any test activates MockedStatic<Bukkit>.
		if (Sound.ENTITY_ITEM_BREAK == null)
			throw new IllegalStateException("Failed to initialize Sound registry");
		initialized = true;
	}

	@SuppressWarnings("unchecked")
	private static <T extends Keyed> Registry<T> createStubRegistry(Class<T> type) {
		Map<NamespacedKey, T> entries = new ConcurrentHashMap<>();

		return new Registry<>() {
			@Override
			public @Nullable T get(@NotNull NamespacedKey key) {
				if (!type.isInterface())
					return null;

				return entries.computeIfAbsent(key, k -> createProxy(type, k));
			}

			@Override
			public @NotNull T getOrThrow(@NotNull NamespacedKey key) {
				T value = get(key);
				if (value == null)
					throw new IllegalArgumentException("No registry entry for " + key);

				return value;
			}

			@Override
			public @NotNull Stream<T> stream() {
				return entries.values().stream();
			}

			@Override
			public @NotNull Iterator<T> iterator() {
				return Collections.unmodifiableCollection(entries.values()).iterator();
			}
		};
	}

	@SuppressWarnings("unchecked")
	private static <T extends Keyed> T createProxy(Class<T> type, NamespacedKey key) {
		return (T) Proxy.newProxyInstance(
			type.getClassLoader(),
			new Class<?>[] { type },
			(proxy, method, args) -> switch (method.getName()) {
				case "getKey", "getKeyOrThrow" -> key;
				case "toString" -> type.getSimpleName() + "[" + key + "]";
				case "hashCode" -> key.hashCode();
				case "equals" -> proxy == args[0];
				default -> null;
			}
		);
	}
}
