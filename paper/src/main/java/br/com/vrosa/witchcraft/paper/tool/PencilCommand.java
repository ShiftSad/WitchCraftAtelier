package br.com.vrosa.witchcraft.paper.tool;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PencilCommand {

    private PencilCommand() {
    }

    public static @NotNull LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("witchcraft")
                .then(Commands.literal("pencil")
                        .then(Commands.argument("thickness", FloatArgumentType.floatArg(0.01f, 0.5f))
                                .executes(context -> give(context, Pencil.BLACK))
                                .then(Commands.argument("color", StringArgumentType.greedyString())
                                        .executes(PencilCommand::giveColored))))
                .build();
    }

    private static int giveColored(@NotNull CommandContext<CommandSourceStack> context) {
        final Integer color = parseHex(StringArgumentType.getString(context, "color").trim());
        if (color == null) {
            context.getSource().getSender().sendMessage(
                    Component.text("Cor hexadecimal inválida. Ex.: #FF0000", NamedTextColor.RED));
            return 0;
        }
        return give(context, color);
    }

    private static int give(@NotNull CommandContext<CommandSourceStack> context, int color) {
        if (!(context.getSource().getSender() instanceof Player player)) {
            context.getSource().getSender().sendMessage(Component.text("Apenas jogadores.", NamedTextColor.RED));
            return 0;
        }
        final float thickness = FloatArgumentType.getFloat(context, "thickness");
        player.getInventory().addItem(Pencil.create(thickness, color));
        player.sendMessage(Component.text("Caneta entregue.", NamedTextColor.GREEN));
        return Command.SINGLE_SUCCESS;
    }

    private static @Nullable Integer parseHex(@NotNull String input) {
        var hex = input.startsWith("#") ? input.substring(1) : input;
        if (hex.length() == 3) {
            final var sb = new StringBuilder(6);
            for (int i = 0; i < 3; i++) sb.append(hex.charAt(i)).append(hex.charAt(i));
            hex = sb.toString();
        }
        if (hex.length() != 6) return null;
        try {
            return Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
