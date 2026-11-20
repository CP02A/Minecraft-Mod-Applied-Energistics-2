package appeng.fabric.shim.client;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.RedirectModifier;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;

import appeng.shim.neoforged.neoforge.client.ClientCommandSourceStack;
import appeng.shim.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import appeng.shim.neoforged.neoforge.common.NeoForge;

/**
 * Fires NeoForge's {@link RegisterClientCommandsEvent} whenever Fabric's client commands are (re)registered (on every command tree the
 * server sends, like NeoForge) and registers the commands with Fabric's client command dispatcher.
 * <p>
 * NeoForge client commands use {@link CommandSourceStack} sources, Fabric's use {@link FabricClientCommandSource}. The commands are
 * collected in a {@code CommandSourceStack} dispatcher and copied node by node into Fabric's dispatcher; every command, requirement,
 * suggestion provider and redirect modifier of the copy runs the original with a {@link ClientCommandSourceStack} for the local player
 * (NeoForge's {@code ClientCommandHandler.getSource()}).
 */
public final class ClientCommandBridge {

    private ClientCommandBridge() {
    }

    public static void register() {
        ClientCommandRegistrationCallback.EVENT.register((fabricDispatcher, buildContext) -> {
            CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
            NeoForge.EVENT_BUS.post(new RegisterClientCommandsEvent(dispatcher, buildContext));
            Map<CommandNode<CommandSourceStack>, CommandNode<FabricClientCommandSource>> copies = new IdentityHashMap<>();
            copies.put(dispatcher.getRoot(), fabricDispatcher.getRoot());
            for (CommandNode<CommandSourceStack> child : dispatcher.getRoot().getChildren()) {
                fabricDispatcher.getRoot().addChild(copy(child, copies));
            }
        });
    }

    /**
     * Creates the {@link CommandSourceStack} for client commands run by the local player (NeoForge's
     * {@code ClientCommandHandler.getSource()}).
     */
    public static ClientCommandSourceStack createSource() {
        LocalPlayer player = Minecraft.getInstance().player;
        CommandSource commandSource = new CommandSource() {
            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return true;
            }

            @Override
            public void sendSystemMessage(Component message) {
                Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(message);
            }
        };
        return new ClientCommandSourceStack(commandSource, player.position(), player.getRotationVector(), player.permissions(), player);
    }

    private static CommandNode<FabricClientCommandSource> copy(CommandNode<CommandSourceStack> node,
          Map<CommandNode<CommandSourceStack>, CommandNode<FabricClientCommandSource>> copies) {
        CommandNode<FabricClientCommandSource> existing = copies.get(node);
        if (existing != null) {
            return existing;
        }
        if (copies.containsKey(node)) {
            throw new UnsupportedOperationException("Cyclic client command redirects are not supported: " + node);
        }
        ArgumentBuilder<FabricClientCommandSource, ?> builder;
        if (node instanceof LiteralCommandNode<CommandSourceStack> literal) {
            builder = LiteralArgumentBuilder.literal(literal.getLiteral());
        } else if (node instanceof ArgumentCommandNode<CommandSourceStack, ?> argument) {
            builder = copyArgument(argument);
        } else {
            throw new IllegalArgumentException("Unsupported client command node: " + node);
        }
        Predicate<CommandSourceStack> requirement = node.getRequirement();
        builder.requires(source -> requirement.test(createSource()));
        Command<CommandSourceStack> command = node.getCommand();
        if (command != null) {
            builder.executes(context -> command.run(convert(context)));
        }
        if (node.getRedirect() != null) {
            RedirectModifier<CommandSourceStack> modifier = node.getRedirectModifier();
            // Redirects to the root and to ancestors resolve to their copies (built before their children); a redirect cycle between
            // nodes that are still being built (e.g. a node redirecting to itself) can't be copied and fails
            CommandNode<FabricClientCommandSource> target = copies.get(node.getRedirect());
            if (target == null) {
                if (copies.containsKey(node)) {
                    throw new UnsupportedOperationException("Cyclic client command redirects are not supported: " + node);
                }
                copies.put(node, null); // marks the node as being copied
                target = copy(node.getRedirect(), copies);
            }
            builder.forward(target, modifier == null ? null : context -> {
                // The modifier's sources would only become the sources of the child contexts, which this bridge replaces anyway
                modifier.apply(convert(context));
                return List.of(context.getSource());
            }, node.isFork());
        }
        CommandNode<FabricClientCommandSource> copy = builder.build();
        copies.put(node, copy);
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            copy.addChild(copy(child, copies));
        }
        return copy;
    }

    private static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> copyArgument(ArgumentCommandNode<CommandSourceStack, T> node) {
        RequiredArgumentBuilder<FabricClientCommandSource, T> builder = RequiredArgumentBuilder.argument(node.getName(), node.getType());
        SuggestionProvider<CommandSourceStack> suggestions = node.getCustomSuggestions();
        if (suggestions != null) {
            builder.suggests((context, suggestionsBuilder) -> suggestions.getSuggestions(convert(context), suggestionsBuilder));
        }
        return builder;
    }

    /**
     * Replaces the Fabric source of a command context with a {@link ClientCommandSourceStack}. Brigadier's contexts are generic over the
     * source only, so the copy is otherwise identical (arguments, nodes, range, child).
     */
    @SuppressWarnings("unchecked")
    private static CommandContext<CommandSourceStack> convert(CommandContext<FabricClientCommandSource> context) {
        return ((CommandContext<CommandSourceStack>) (CommandContext<?>) context).copyFor(createSource());
    }
}
