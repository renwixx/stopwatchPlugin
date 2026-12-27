package org.renwixx.stopwatch;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchTaskTest {

	private static final NamespacedKey STOPWATCH_KEY = NamespacedKey.fromString("stopwatch:is_stopwatch");
	private static final int MESSAGE_RADIUS = 32;

	@Mock
	private StopwatchPlugin plugin;

	@Mock
	private BukkitAudiences audiences;

	@Mock
	private StopwatchSoundManager soundManager;

	@Mock
	private LocaleManager localeManager;

	@Mock
	private World world;

	@Mock
	private Block blockBelow;

	@Mock
	private Player player;

	@Mock
	private PlayerInventory inventory;

	@Mock
	private Audience playerAudience;

	@Mock
	private Player.Spigot playerSpigot;

	private UUID playerId;

	@BeforeAll
	static void initBukkit() {
		BukkitTestBootstrap.ensureInitialized();
	}

	@BeforeEach
	void setUp() {
		playerId = UUID.randomUUID();
		when(plugin.getAudiences()).thenReturn(audiences);
		when(plugin.getStopwatchIdKey()).thenReturn(STOPWATCH_KEY);
		when(plugin.getUpdateFrequency()).thenReturn(2);
		when(plugin.getSoundManager()).thenReturn(soundManager);
		when(plugin.getMessageRadius()).thenReturn(MESSAGE_RADIUS);
		when(plugin.getLocaleManager()).thenReturn(localeManager);
	}

	@Test
	void run_idleStopwatchAboveDiamondBlock_startsTimerUpdatesModelAndPlaysSound() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve§2 started");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(meta).setCustomModelData(2);
		verify(stopwatch).setItemMeta(meta);
		verify(soundManager).startTicking(player);
		verify(player).playSound(new Location(world, 0.5, 65.0, 0.5), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);
	}

	@Test
	void run_idleStopwatchAboveDiamondBlock_broadcastsStartMessageToPlayerAndNearbyPlayersOnly() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemStack stopwatch = mockStopwatchItem(mockStopwatchMeta(1));
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.getDisplayName()).thenReturn("Steve");

		Player nearbyPlayer = mock(Player.class);
		Audience nearbyAudience = mock(Audience.class);
		Entity nearbyMob = mock(Entity.class);
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS))
			.thenReturn(List.of(player, nearbyPlayer, nearbyMob));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(audiences.player(nearbyPlayer)).thenReturn(nearbyAudience);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve§2 started");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		ArgumentCaptor<Component> selfCaptor = ArgumentCaptor.forClass(Component.class);
		ArgumentCaptor<Component> nearbyCaptor = ArgumentCaptor.forClass(Component.class);
		verify(playerAudience, times(1)).sendMessage(selfCaptor.capture());
		verify(nearbyAudience, times(1)).sendMessage(nearbyCaptor.capture());

		String actualSelfText = LegacyComponentSerializer.legacySection().serialize(selfCaptor.getValue());
		String actualNearbyText = LegacyComponentSerializer.legacySection().serialize(nearbyCaptor.getValue());
		String expectedText = "Steve§2 started";
		assertThat(actualSelfText).isEqualTo(expectedText);
		assertThat(actualNearbyText).isEqualTo(expectedText);
	}

	@Test
	void run_idleStopwatchAboveNonDiamondBlock_doesNotStartTimer() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		stubOnlinePlayerBase(stopwatch);
		when(blockBelow.getType()).thenReturn(Material.STONE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(meta, never()).setCustomModelData(any());
		verify(soundManager, never()).startTicking(any());
		verify(audiences, never()).player(any(Player.class));
	}

	@Test
	void run_stopwatchWithNullItemMeta_skipsWithoutError() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemStack brokenItem = mock(ItemStack.class);
		when(brokenItem.getType()).thenReturn(Material.CLOCK);
		when(brokenItem.hasItemMeta()).thenReturn(false);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(brokenItem);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(soundManager, never()).startTicking(any());
		verify(audiences, never()).player(any(Player.class));
	}

	@Test
	void run_activeTimer_sendsFormattedActionBarOnlyOnUpdateFrequencyTicks() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve started");
		when(player.spigot()).thenReturn(playerSpigot);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// Tick 1: starts on diamond block (ticks increments 0 -> 1, not divisible by 2)
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// Tick 2: running on stone (ticks increments 1 -> 2, divisible by 2 -> 100ms)
			when(meta.getCustomModelData()).thenReturn(2);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			task.run();

			// Tick 3: running on stone (ticks increments 2 -> 3, not divisible by 2)
			task.run();
		}

		// Then
		ArgumentCaptor<BaseComponent[]> actionBarCaptor = ArgumentCaptor.forClass(BaseComponent[].class);
		verify(playerSpigot, times(1)).sendMessage(eq(ChatMessageType.ACTION_BAR), actionBarCaptor.capture());

		String actualActionBar = BaseComponent.toLegacyText(actionBarCaptor.getValue());
		String expectedActionBar = "§a00:00:00.100";
		assertThat(actualActionBar).isEqualTo(expectedActionBar);
	}

	@Test
	void run_activeStopwatchAboveEmeraldBlock_finishesTimerResetsModelAndBroadcastsFormattedTime() {
		// Given
		when(plugin.getUpdateFrequency()).thenReturn(100);
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Alex");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Alex")).thenReturn("Alex started");
		when(localeManager.getString(
			"stopwatch.stop",
			"%player_name%", "Alex",
			"%time%", "00:00:01.000",
			"%ticks%", "20"
		)).thenReturn("Alex stopped at 00:00:01.000 (20 ticks)");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// Tick 1: start on diamond block
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// Ticks 2..20: running on stone (19 more ticks -> total 20 ticks = 1.000s)
			when(meta.getCustomModelData()).thenReturn(2);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			for (int i = 0; i < 19; i++)
				task.run();

			// When: player reaches emerald block on tick 21
			when(blockBelow.getType()).thenReturn(Material.EMERALD_BLOCK);
			task.run();
		}

		// Then
		verify(meta).setCustomModelData(1);
		verify(soundManager).stopTicking(player);
		verify(player, times(2)).playSound(new Location(world, 0.5, 65.0, 0.5), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);

		ArgumentCaptor<Component> messageCaptor = ArgumentCaptor.forClass(Component.class);
		verify(playerAudience, times(2)).sendMessage(messageCaptor.capture());
		String actualFinishMessage = LegacyComponentSerializer.legacySection().serialize(messageCaptor.getAllValues().get(1));
		String expectedFinishMessage = "Alex stopped at 00:00:01.000 (20 ticks)";
		assertThat(actualFinishMessage).isEqualTo(expectedFinishMessage);
	}

	@Test
	void run_activeStopwatchWithoutActiveTimerAboveEmeraldBlock_doesNotFinish() {
		// Given
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(2);
		ItemStack stopwatch = mockStopwatchItem(meta);
		stubOnlinePlayerBase(stopwatch);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(meta, never()).setCustomModelData(any());
		verify(soundManager, never()).stopTicking(any());
		verify(player, never()).playSound(any(Location.class), any(Sound.class), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void run_activeTimerAndActiveStopwatchMissingFromInventory_triggersExtraFinishAndBroadcastsBroke() {
		// Given
		when(plugin.getUpdateFrequency()).thenReturn(1);
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		ItemStack emptyHand = mock(ItemStack.class);
		when(emptyHand.getType()).thenReturn(Material.AIR);

		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(player.spigot()).thenReturn(playerSpigot);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve started");
		when(localeManager.getString("stopwatch.broke", "%player_name%", "Steve")).thenReturn("§4Steve§c broke the stopwatch!");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When: stopwatch was removed from hand and inventory
			when(inventory.getItemInMainHand()).thenReturn(emptyHand);
			when(inventory.getContents()).thenReturn(new ItemStack[] { emptyHand });
			task.run();
		}

		// Then
		verify(soundManager).stopTicking(player);
		// Action bar was sent only on tick 1 (start tick), not after breaking on tick 2
		verify(playerSpigot, times(1)).sendMessage(eq(ChatMessageType.ACTION_BAR), any(BaseComponent[].class));

		ArgumentCaptor<Component> messageCaptor = ArgumentCaptor.forClass(Component.class);
		verify(playerAudience, times(2)).sendMessage(messageCaptor.capture());
		String actualBrokeMessage = LegacyComponentSerializer.legacySection().serialize(messageCaptor.getAllValues().get(1));
		String expectedBrokeMessage = "§4Steve§c broke the stopwatch!";
		assertThat(actualBrokeMessage).isEqualTo(expectedBrokeMessage);
	}

	@Test
	void run_activeTimerAndMainHandSwitchedWhileActiveStopwatchInInventory_keepsTimerRunning() {
		// Given
		when(plugin.getUpdateFrequency()).thenReturn(1);
		StopwatchTask task = new StopwatchTask(plugin);
		ItemMeta meta = mockStopwatchMeta(1);
		ItemStack stopwatch = mockStopwatchItem(meta);
		ItemStack otherHandItem = mock(ItemStack.class);
		when(otherHandItem.getType()).thenReturn(Material.STONE);

		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(player.spigot()).thenReturn(playerSpigot);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve started");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When: player switches hotbar slot while active stopwatch stays in inventory
			when(meta.hasCustomModelData()).thenReturn(true);
			when(meta.getCustomModelData()).thenReturn(2);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			task.run();
		}

		// Then
		// NOTE: current behavior may be a bug — lore says "Must be held in the main hand" and handleExtraFinish contains unreachable removal code
		verify(soundManager, never()).stopTicking(any());
		verify(playerSpigot, times(2)).sendMessage(eq(ChatMessageType.ACTION_BAR), any(BaseComponent[].class));
	}

	@Test
	void run_activePlayerDisconnects_cleansUpTimerWithoutSendingActionBar() {
		// Given
		when(plugin.getUpdateFrequency()).thenReturn(1);
		StopwatchTask task = new StopwatchTask(plugin);
		ItemStack stopwatch = mockStopwatchItem(mockStopwatchMeta(1));
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getNearbyEntities(MESSAGE_RADIUS, MESSAGE_RADIUS, MESSAGE_RADIUS)).thenReturn(Collections.emptyList());
		when(audiences.player(player)).thenReturn(playerAudience);
		when(player.spigot()).thenReturn(playerSpigot);
		when(localeManager.getString("stopwatch.start", "%player_name%", "Steve")).thenReturn("Steve started");

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When: player disconnects before next tick
			stubOnlinePlayers(bukkit, Collections.emptyList());
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(null);
			task.run();
			task.run();
		}

		// Then
		verify(playerSpigot, times(1)).sendMessage(eq(ChatMessageType.ACTION_BAR), any(BaseComponent[].class));
	}

	private void stubOnlinePlayerBase(ItemStack mainHand) {
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(mainHand);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 65.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 63.5, 0.5))).thenReturn(blockBelow);
	}

	private ItemMeta mockStopwatchMeta(int customModelData) {
		ItemMeta meta = mock(ItemMeta.class);
		PersistentDataContainer pdc = mock(PersistentDataContainer.class);
		when(meta.getPersistentDataContainer()).thenReturn(pdc);
		when(pdc.has(STOPWATCH_KEY, PersistentDataType.BYTE)).thenReturn(true);
		when(meta.getCustomModelData()).thenReturn(customModelData);

		return meta;
	}

	private ItemStack mockStopwatchItem(ItemMeta meta) {
		ItemStack item = mock(ItemStack.class);
		when(item.getType()).thenReturn(Material.CLOCK);
		when(item.hasItemMeta()).thenReturn(true);
		when(item.getItemMeta()).thenReturn(meta);

		return item;
	}

	private void stubOnlinePlayers(MockedStatic<Bukkit> bukkit, Collection<? extends Player> players) {
		bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> players);
	}
}
