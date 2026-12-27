package org.renwixx.stopwatch;

import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
	private CommandSender sender;

	@Mock
	private Command command;

	private StopwatchCommand stopwatchCommand;

	@BeforeEach
	void setUp() {
		stopwatchCommand = new StopwatchCommand(localeManager, reloadAction);
	}

	@Test
	void onCommand_withoutAdminPermission_sendsNoPermissionWithoutReloading() {
		// Given
		Component noPerm = Component.text("No permission");
		when(sender.hasPermission("stopwatch.admin")).thenReturn(false);
		when(localeManager.getComponent(sender, "command.no-permission")).thenReturn(noPerm);

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "reload" });

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage(noPerm);
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_missingArguments_sendsUsageWithoutReloading() {
		// Given
		Component usage = Component.text("Usage: /stopwatch reload");
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(sender, "command.usage")).thenReturn(usage);

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[0]);

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage(usage);
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_unknownSubcommand_sendsUsageWithoutReloading() {
		// Given
		Component usage = Component.text("Usage: /stopwatch reload");
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(sender, "command.usage")).thenReturn(usage);

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "status" });

		// Then
		assertThat(actual).isTrue();
		verify(sender).sendMessage(usage);
		verify(reloadAction, never()).run();
	}

	@Test
	void onCommand_reloadWithAdminPermission_runsReloadAndSendsConfirmation() {
		// Given
		Component reloaded = Component.text("Reloaded!");
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);
		when(localeManager.getComponent(sender, "command.reload")).thenReturn(reloaded);

		// When
		boolean actual = stopwatchCommand.onCommand(sender, command, "stopwatch", new String[] { "RELOAD" });

		// Then
		assertThat(actual).isTrue();
		verify(reloadAction).run();
		verify(sender).sendMessage(reloaded);
	}

	@Test
	void onTabComplete_adminWithPartialPrefix_returnsReloadSuggestion() {
		when(sender.hasPermission("stopwatch.admin")).thenReturn(true);

		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "re" });

		assertThat(actual).containsExactly("reload");
	}

	@Test
	void onTabComplete_withoutPermission_returnsEmptyList() {
		when(sender.hasPermission("stopwatch.admin")).thenReturn(false);

		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "re" });

		assertThat(actual).isEmpty();
	}

	@Test
	void onTabComplete_moreThanOneArgument_returnsEmptyList() {
		List<String> actual = stopwatchCommand.onTabComplete(sender, command, "stopwatch", new String[] { "reload", "" });

		assertThat(actual).isEmpty();
	}
}
