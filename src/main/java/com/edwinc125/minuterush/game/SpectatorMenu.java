package com.edwinc125.minuterush.game;

import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.server.level.ServerPlayer;

/**
 * The list of match players a spectator can jump to. It is a dialog rather than a hotbar item because the vanilla
 * client hides the hotbar in spectator mode and never sends item clicks from it.
 */
final class SpectatorMenu {
	static final String COMMAND = "/minute-rush spectate";
	private static final int BUTTON_WIDTH = 150;

	/** A player to watch, best placed first. */
	record Target(String name, int place, String score) {}

	private SpectatorMenu() {}

	static void open(ServerPlayer player, List<Target> targets) {
		player.openDialog(Holder.direct(dialog(targets)));
	}

	static Dialog dialog(List<Target> targets) {
		CommonDialogData common = new CommonDialogData(Component.literal("Watch a player"), Optional.empty(), true,
			false, DialogAction.CLOSE, List.of(), List.of());
		List<ActionButton> buttons = targets.stream().map(SpectatorMenu::button).toList();
		return new MultiActionDialog(common, buttons, Optional.empty(), buttons.size() > 6 ? 2 : 1);
	}

	private static ActionButton button(Target target) {
		Component label = Component.literal(target.place() + ". " + target.name())
			.withStyle(target.place() == 1 ? ChatFormatting.GOLD : ChatFormatting.WHITE)
			.append(Component.literal("  " + target.score()).withStyle(ChatFormatting.AQUA));
		return new ActionButton(new CommonButtonData(label, BUTTON_WIDTH),
			Optional.of(new StaticAction(new ClickEvent.RunCommand(COMMAND + " " + target.name()))));
	}

	/** The chat line spectators get: a button, and the key that opens the same menu. */
	static Component hint() {
		return Component.literal("[Watch a player]").withStyle(style -> style.withColor(ChatFormatting.GREEN)
				.withBold(true).withClickEvent(new ClickEvent.RunCommand(COMMAND))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("Choose a player to jump to"))))
			.append(Component.literal(" or press ").withStyle(style -> style.withColor(ChatFormatting.GRAY)
				.withBold(false)))
			.append(Component.keybind("key.quickActions").withStyle(style -> style.withColor(ChatFormatting.YELLOW)
				.withBold(false)))
			.append(Component.literal(" at any time.").withStyle(style -> style.withColor(ChatFormatting.GRAY)
				.withBold(false)));
	}
}
