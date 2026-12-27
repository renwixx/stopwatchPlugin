package org.renwixx.stopwatch;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchTaskTest {

	private static final int MESSAGE_RADIUS = 10;

	@Mock
	private BukkitAudiences audiences;

	@Mock
	private StopwatchSoundManager soundManager;

	@Mock
	private LocaleManager localeManager;

	@Mock
	private StopwatchItem stopwatchItem;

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

	private UUID playerId;

	@BeforeAll
	static void initBukkit() {
		BukkitTestBootstrap.ensureInitialized();
	}

	@BeforeEach
	void setUp() {
		playerId = UUID.randomUUID();
	}

	@Test
	void run_idleStopwatchAboveDiamondBlock_startsTimerSetsActiveAndPlaysSound() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve"))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, true);
		verify(soundManager).startTicking(player);
		verify(player).playSound(new Location(world, 0.5, 65.0, 0.5), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);
	}

	@Test
	void run_idleStopwatchAboveDiamondBlock_broadcastsOnlyWithinSphericalRadius() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);

		Player insidePlayer = mock(Player.class);
		Audience insideAudience = mock(Audience.class);
		// Distance = sqrt(6^2 + 8^2) = 10.0 (exact spherical boundary)
		when(insidePlayer.getLocation()).thenReturn(new Location(world, 6.5, 65.0, 8.5));

		Player cornerOutsidePlayer = mock(Player.class);
		// Inside 10x10 cube, but outside sphere of radius 10: sqrt(8^2 + 8^2) = 11.31 > 10
		when(cornerOutsidePlayer.getLocation()).thenReturn(new Location(world, 8.5, 65.0, 8.5));

		when(world.getPlayers()).thenReturn(List.of(player, insidePlayer, cornerOutsidePlayer));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(audiences.player(insidePlayer)).thenReturn(insideAudience);

		Component expectedMessage = Component.text("Steve started");
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve")).thenReturn(expectedMessage);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// When
			task.run();
		}

		// Then
		verify(playerAudience, times(1)).sendMessage(expectedMessage);
		verify(insideAudience, times(1)).sendMessage(expectedMessage);
		verify(audiences, never()).player(cornerOutsidePlayer);
	}

	@Test
	void run_idleStopwatchAboveNonDiamondBlock_doesNotStartTimer() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
		when(blockBelow.getType()).thenReturn(Material.STONE);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), any(Boolean.class));
		verify(soundManager, never()).startTicking(any());
		verify(audiences, never()).player(any(Player.class));
	}

	@Test
	void run_activeTimer_sendsAdventureActionBarOnlyOnUpdateFrequencyTicks() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve"))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			// Tick 1: starts (ticks = 1, not divisible by 2)
			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// Tick 2: running (ticks = 2 -> 00:00:00.100)
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			task.run();

			// Tick 3: running (ticks = 3, not divisible by 2)
			task.run();
		}

		// Then
		ArgumentCaptor<Component> actionBarCaptor = ArgumentCaptor.forClass(Component.class);
		verify(playerAudience, times(1)).sendActionBar(actionBarCaptor.capture());

		Component actualComponent = actionBarCaptor.getValue();
		assertThat(actualComponent).isEqualTo(Component.text("00:00:00.100", NamedTextColor.GREEN));
	}

	@Test
	void run_activeStopwatchAboveEmeraldBlock_finishesTimerResetsActiveAndBroadcastsExactTime() {
		// Given
		StopwatchTask task = createTask(100, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Alex");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		Component startComponent = Component.text("Alex started");
		Component finishComponent = LegacyComponentSerializer.legacySection().deserialize("Alex stopped at §a00:00:01.000");
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Alex")).thenReturn(startComponent);
		when(localeManager.getComponent(
			"stopwatch.stop",
			"%player_name%", "Alex",
			"%time%", "00:00:01.000",
			"%ticks%", "20"
		)).thenReturn(finishComponent);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(blockBelow.getType()).thenReturn(Material.STONE);
			for (int i = 0; i < 19; i++)
				task.run();

			// When: reaches emerald block on tick 21
			when(blockBelow.getType()).thenReturn(Material.EMERALD_BLOCK);
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(soundManager).stopTicking(player);
		verify(player, times(2)).playSound(new Location(world, 0.5, 65.0, 0.5), Sound.BLOCK_NOTE_BLOCK_HAT, SoundCategory.MASTER, 1f, 2f);
		verify(playerAudience).sendMessage(finishComponent);
	}

	@Test
	void run_activeStopwatchWithoutActiveTimerAboveEmeraldBlock_doesNotFinish() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(stopwatch);
		when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
		when(stopwatchItem.isActive(stopwatch)).thenReturn(true);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));

			// When
			task.run();
		}

		// Then
		verify(stopwatchItem, never()).setActive(any(), any(Boolean.class));
		verify(soundManager, never()).stopTicking(any());
		verify(player, never()).playSound(any(Location.class), any(Sound.class), any(SoundCategory.class), anyFloat(), anyFloat());
	}

	@Test
	void run_activeTimerAndMainHandSwitchedAway_removesActiveStopwatchFromInventoryAndBreaks() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		ItemStack otherHandItem = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		Component brokeMessage = Component.text("Steve broke the stopwatch!");
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve"))
			.thenReturn(Component.text("Steve started"));
		when(localeManager.getComponent("stopwatch.broke", "%player_name%", "Steve"))
			.thenReturn(brokeMessage);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When: player switches hotbar slot so active stopwatch sits in slot 1 while main hand holds other item
			when(stopwatchItem.isActive(otherHandItem)).thenReturn(false);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(inventory.getItemInMainHand()).thenReturn(otherHandItem);
			when(inventory.getContents()).thenReturn(new ItemStack[] { otherHandItem, stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(otherHandItem);
			task.run();
		}

		// Then
		verify(inventory).setItem(1, null);
		verify(soundManager).stopTicking(player);
		verify(world).playSound(new Location(world, 0.5, 65.0, 0.5), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 0.5, 66.0, 0.5), 30, 0.3, 0.3, 0.3, 0.05);
		verify(playerAudience).sendMessage(brokeMessage);
		verify(playerAudience, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void breakStopwatch_playerNotActive_playsEffectsWithoutBroadcastingBroke() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getWorld()).thenReturn(world);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 1.0, 64.0, 2.0));

		// When
		task.breakStopwatch(player);

		// Then
		verify(world).playSound(new Location(world, 1.0, 64.0, 2.0), Sound.ENTITY_ITEM_BREAK, SoundCategory.PLAYERS, 1f, 1f);
		verify(world).spawnParticle(Particle.CRIT, new Location(world, 1.0, 65.0, 2.0), 30, 0.3, 0.3, 0.3, 0.05);
		verify(soundManager, never()).stopTicking(any());
		verify(audiences, never()).player(any(Player.class));
	}

	@Test
	void resetPlayer_activeStopwatchInInventoryAndOffhand_resetsItemsToIdleAndStopsSound() {
		// Given
		StopwatchTask task = createTask(2, MESSAGE_RADIUS);
		ItemStack activeMain = mock(ItemStack.class);
		ItemStack activeOff = mock(ItemStack.class);
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getContents()).thenReturn(new ItemStack[] { activeMain });
		when(inventory.getItemInOffHand()).thenReturn(activeOff);
		when(stopwatchItem.isActive(activeMain)).thenReturn(true);
		when(stopwatchItem.isActive(activeOff)).thenReturn(true);

		// When
		task.resetPlayer(player);

		// Then
		verify(soundManager).stopTicking(player);
		verify(stopwatchItem).setActive(activeMain, false);
		verify(stopwatchItem).setActive(activeOff, false);
	}

	@Test
	void stopAll_activePlayersRunning_resetsOnlinePlayersAndStopsAllSounds() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve"))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When
			when(stopwatchItem.isActive(stopwatch)).thenReturn(true);
			when(inventory.getContents()).thenReturn(new ItemStack[] { stopwatch });
			when(inventory.getItemInOffHand()).thenReturn(null);
			when(stopwatchItem.isActive(null)).thenReturn(false);
			task.stopAll();

			// Verify timer no longer ticks on subsequent run
			stubOnlinePlayers(bukkit, Collections.emptyList());
			task.run();
		}

		// Then
		verify(stopwatchItem).setActive(stopwatch, false);
		verify(soundManager).stopAll();
		verify(playerAudience, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void run_activePlayerDisconnects_cleansUpTimerWithoutSendingActionBar() {
		// Given
		StopwatchTask task = createTask(1, MESSAGE_RADIUS);
		ItemStack stopwatch = mock(ItemStack.class);
		stubOnlinePlayerBase(stopwatch);
		when(player.isOnline()).thenReturn(true);
		when(player.getDisplayName()).thenReturn("Steve");
		when(player.getWorld()).thenReturn(world);
		when(world.getPlayers()).thenReturn(List.of(player));
		when(audiences.player(player)).thenReturn(playerAudience);
		when(localeManager.getComponent("stopwatch.start", "%player_name%", "Steve"))
			.thenReturn(Component.text("Steve started"));

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			stubOnlinePlayers(bukkit, List.of(player));
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);

			when(stopwatchItem.isStopwatch(stopwatch)).thenReturn(true);
			when(stopwatchItem.isActive(stopwatch)).thenReturn(false);
			when(blockBelow.getType()).thenReturn(Material.DIAMOND_BLOCK);
			task.run();

			// When
			stubOnlinePlayers(bukkit, Collections.emptyList());
			bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(null);
			task.run();
			task.run();
		}

		// Then
		verify(playerAudience, times(1)).sendActionBar(any(Component.class));
	}

	@Test
	void formatTime_hoursMinutesSecondsMillis_formatsZeroPaddedTimestamp() {
		// 1h 2m 3s 450ms = 3,723,450ms = 74,469 ticks
		String actual = StopwatchTask.formatTime(74_469);

		assertThat(actual).isEqualTo("01:02:03.450");
	}

	private StopwatchTask createTask(int updateFrequency, int messageRadius) {
		return new StopwatchTask(audiences, soundManager, localeManager, stopwatchItem, updateFrequency, messageRadius);
	}

	private void stubOnlinePlayerBase(ItemStack mainHand) {
		when(player.getUniqueId()).thenReturn(playerId);
		when(player.getInventory()).thenReturn(inventory);
		when(inventory.getItemInMainHand()).thenReturn(mainHand);
		when(player.getLocation()).thenAnswer(inv -> new Location(world, 0.5, 65.0, 0.5));
		when(world.getBlockAt(new Location(world, 0.5, 63.5, 0.5))).thenReturn(blockBelow);
	}

	private void stubOnlinePlayers(MockedStatic<Bukkit> bukkit, Collection<? extends Player> players) {
		bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> players);
	}
}
