package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StopwatchCommandTest {

	@Mock
	private LocaleManager localeManager;

	@Mock
	private Runnable reloadAction;

	@Mock
	private Consumer<Player> giveAction;

	@Mock
	private Consumer<Player> openMenuAction;

	@Mock
	private CommandSender consoleSender;

	@Mock
	private Player playerSender;

	@Mock
	private Command command;

	private StopwatchCommand stopwatchCommand;

	@BeforeEach
	void setUp() {
		stopwatchCommand = new StopwatchCommand(localeManager, reloadAction, giveAction, openMenuAction);
	}

	@Test
	void onCommand_noArgsAsPlayerWithUsePermission_opensMenu() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[0]);

		assertThat(actual).isTrue();
		verify(openMenuAction).accept(playerSender);
	}

	@Test
	void onCommand_menuSubcommandWithoutUsePermission_sendsNoPermission() {
		Component noPerm = Component.text("No permission");
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(false);
		when(localeManager.getComponent(playerSender, "command.no-permission")).thenReturn(noPerm);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "menu" });

		assertThat(actual).isTrue();
		verify(playerSender).sendMessage(noPerm);
		verify(openMenuAction, never()).accept(any());
	}

	@Test
	void onCommand_infoAsConsole_sendsPlayerOnlyMessage() {
		Component playerOnly = Component.text("Player only");
		when(localeManager.getComponent(consoleSender, "command.player-only")).thenReturn(playerOnly);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "info" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(playerOnly);
		verify(openMenuAction, never()).accept(any());
	}

	@Test
	void onCommand_reloadWithoutAdminPermission_sendsNoPermissionWithoutReloading() {
		Component noPerm = Component.text("No permission");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(false);
		when(localeManager.getComponent(consoleSender, "command.no-permission")).thenReturn(noPerm);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "reload" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(noPerm);
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_reloadWithAdminPermission_runsReloadAndSendsConfirmation() {
		Component reloaded = Component.text("Reloaded!");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(consoleSender, "command.reload")).thenReturn(reloaded);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "RELOAD" });

		assertThat(actual).isTrue();
		verify(reloadAction).run();
		verify(consoleSender).sendMessage(reloaded);
	}

	@Test
	void onCommand_giveSelfAsAdminPlayer_givesToSelfAndSendsConfirmation() {
		Component msg = Component.text("Gave self");
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(playerSender, "command.give-self")).thenReturn(msg);

		boolean actual = stopwatchCommand.onCommand(playerSender, command, "stopwatch", new String[] { "give" });

		assertThat(actual).isTrue();
		verify(giveAction).accept(playerSender);
		verify(playerSender).sendMessage(msg);
	}

	@Test
	void onCommand_giveOtherOnlinePlayer_givesToTargetAndNotifiesBoth() {
		Player target = mock(Player.class);
		Component targetName = Component.text("Alex");
		Component adminMsg = Component.text("Gave to Alex");
		Component targetMsg = Component.text("Received stopwatch");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(target.displayName()).thenReturn(targetName);
		when(localeManager.getComponent(consoleSender, "command.give-other", Map.of("%player_name%", targetName)))
			.thenReturn(adminMsg);
		when(localeManager.getComponent(target, "command.received")).thenReturn(targetMsg);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Alex")).thenReturn(target);

			boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Alex" });

			assertThat(actual).isTrue();
		}

		verify(giveAction).accept(target);
		verify(consoleSender).sendMessage(adminMsg);
		verify(target).sendMessage(targetMsg);
	}

	@Test
	void onCommand_giveUnknownPlayer_sendsPlayerNotFound() {
		Component notFound = Component.text("Not found");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(consoleSender, "command.player-not-found", Map.of("%player_name%", Component.text("Ghost"))))
			.thenReturn(notFound);

		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(() -> Bukkit.getPlayerExact("Ghost")).thenReturn(null);
			bukkit.when(() -> Bukkit.getPlayer("Ghost")).thenReturn(null);

			boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "give", "Ghost" });

			assertThat(actual).isTrue();
		}

		verify(giveAction, never()).accept(any());
		verify(consoleSender).sendMessage(notFound);
	}

	@Test
	void onCommand_unknownSubcommand_sendsUsage() {
		Component usage = Component.text("Usage");
		when(localeManager.getComponent(consoleSender, "command.usage")).thenReturn(usage);

		boolean actual = stopwatchCommand.onCommand(consoleSender, command, "stopwatch", new String[] { "status" });

		assertThat(actual).isTrue();
		verify(consoleSender).sendMessage(usage);
	}

	@Test
	void onTabComplete_firstArgAsAdminWithUse_returnsAllSubcommands() {
		when(playerSender.hasPermission("stopwatch.use")).thenReturn(true);
		when(playerSender.hasPermission("stopwatch.admin")).thenReturn(true);

		List<String> actual = stopwatchCommand.onTabComplete(playerSender, command, "stopwatch", new String[] { "" });

		assertThat(actual).containsExactly("menu", "info", "give", "reload");
	}

	@Test
	void onTabComplete_giveSecondArgAsAdmin_returnsMatchingOnlinePlayers() {
		Player steve = mock(Player.class);
		Player alex = mock(Player.class);
		when(steve.getName()).thenReturn("Steve");
		when(alex.getName()).thenReturn("Alex");
		when(consoleSender.hasPermission("stopwatch.admin")).thenReturn(true);

		Collection<? extends Player> online = List.of(steve, alex);
		try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
			bukkit.when(Bukkit::getOnlinePlayers).thenAnswer(inv -> online);

			List<String> actual = stopwatchCommand.onTabComplete(consoleSender, command, "stopwatch", new String[] { "give", "st" });

			assertThat(actual).containsExactly("Steve");
		}
	}
}
