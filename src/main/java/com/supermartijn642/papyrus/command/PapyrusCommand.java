package com.supermartijn642.papyrus.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.core.Messages;
import com.supermartijn642.papyrus.core.PapyrusConfig;
import com.supermartijn642.papyrus.core.remote.RemoteActor;
import com.supermartijn642.papyrus.core.remote.RemoteCommands;
import com.supermartijn642.papyrus.core.remote.RemoteProtocol;
import com.supermartijn642.papyrus.neoforge.PapyrusPermissions;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.ServerPlayerSuggestionContext;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The server's {@code /papyrus get|set|reset|file} and {@code /papyrus world set|reset} commands, for the console and
 * players who may change its configs.
 */
public class PapyrusCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher){
        // Every player sees the command: since 26.4 a requirement only gets the permission set, not the player. Running it
        // and its suggestions check the permission
        dispatcher.register(Commands.literal("papyrus")
            .then(Commands.literal("get").then(mod(false).then(path(false)
                .executes(context -> run(context, (modid, actor) -> RemoteCommands.get(modid, getPath(context)))))))
            .then(set(false))
            .then(reset(false))
            .then(Commands.literal("world").then(set(true)).then(reset(true)))
            .then(Commands.literal("file").then(mod(false)
                .executes(context -> run(context, (modid, actor) -> RemoteCommands.file(modid)))))
        );
    }

    /**
     * @param world whether it is for the open world only
     */
    private static LiteralArgumentBuilder<CommandSourceStack> set(boolean world){
        return Commands.literal("set").then(mod(world).then(path(world)
            .then(Commands.argument("value", StringArgument.greedyString())
                .suggests(SuggestionProviders.serverOnly((server, context, builder) -> {
                    String modid = getMod(context);
                    return SuggestionContext.suggest(canSuggest(server, context.getSource(), modid) ? RemoteCommands.getSuggestions(modid, getPath(context), world) : List.of(), builder);
                }))
                .executes(context -> run(context, (modid, actor) -> RemoteCommands.set(modid, getPath(context), world, StringArgumentType.getString(context, "value"), actor))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> reset(boolean world){
        return Commands.literal("reset").then(mod(world).then(path(world)
            .executes(context -> run(context, (modid, actor) -> RemoteCommands.reset(modid, getPath(context), world, actor)))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack,String> mod(boolean world){
        return Commands.argument("mod", StringArgument.word())
            .suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
                RemoteCommands.getMods(world).stream().filter(modid -> canSuggest(server, context.getSource(), modid)), builder)));
    }

    private static RequiredArgumentBuilder<CommandSourceStack,String> path(boolean world){
        return Commands.argument("path", StringArgument.string())
            .suggests(SuggestionProviders.serverOnly((server, context, builder) -> {
                String modid = getMod(context);
                if(!canSuggest(server, context.getSource(), modid))
                    return builder.buildFuture();
                // Also finds paths by a part of them, with or without the quotes
                String typed = builder.getRemainingLowerCase().replace("\"", "");
                Stream<String> paths = RemoteCommands.getValues(modid).entrySet().stream().filter(entry -> !world || entry.getValue().isWorldValue())
                    .map(Map.Entry::getKey).filter(path -> path.toLowerCase(Locale.ROOT).contains(typed));
                paths.map(StringArgumentType::escapeIfRequired).forEach(builder::suggest);
                return builder.buildFuture();
            }));
    }

    private static String getMod(CommandContext<?> context){
        return StringArgumentType.getString(context, "mod");
    }

    private static String getPath(CommandContext<?> context){
        return StringArgumentType.getString(context, "path");
    }

    /**
     * Only players ask the server for suggestions.
     */
    private static boolean canSuggest(MinecraftServer server, SuggestionContext source, String modid){
        return source instanceof ServerPlayerSuggestionContext context && context.entity() instanceof ServerPlayer player
            && PapyrusPermissions.canEdit(server, player, modid);
    }

    private static int run(CommandContext<CommandSourceStack> context, Action action){
        CommandSourceStack source = context.getSource();
        String modid = getMod(context);
        if(!canEdit(source, modid)){
            source.sendFailure(Messages.toComponent(Message.translatable("papyrus.command.not_allowed", "You may not change the config of '%s'", modid)));
            return 0;
        }
        ServerPlayer player = getSender(source);
        RemoteActor actor = player == null ? new RemoteActor(null, RemoteProtocol.shorten(source.getTextName(), 100)) : new RemoteActor(player.getUUID(), player.getGameProfile().name());
        try{
            // One message, since remote consoles get separate messages without anything between them
            MutableComponent answer = Component.empty();
            for(Message line : action.run(modid, actor)){
                if(!answer.getSiblings().isEmpty())
                    answer.append("\n");
                answer.append(Messages.toComponent(line));
            }
            source.sendSuccess(() -> answer, false);
            return 1;
        }catch(RemoteCommands.CommandProblem e){
            source.sendFailure(Messages.toComponent(e.getReason()));
            return 0;
        }
    }

    /**
     * Players need the same permission as in the config screens. Others, such as the console, command blocks and data
     * packs, need the operator level, or that of the console when remote editing is off.
     */
    private static boolean canEdit(CommandSourceStack source, String modid){
        ServerPlayer player = getSender(source);
        if(player != null)
            return PapyrusPermissions.canEdit(source.getServer(), player, modid);
        PermissionLevel level = PapyrusConfig.REMOTE_EDITING_ENABLED.get() ? PermissionLevel.byId(PapyrusConfig.REMOTE_EDITING_OP_LEVEL.get()) : PermissionLevel.OWNERS;
        return source.permissions().hasPermission(new Permission.HasCommandLevel(level));
    }

    /**
     * The player who sent the command, or null when it wasn't one. This isn't the source's entity, which
     * {@code /execute as} changes: that must not give the sender another player's permission or name.
     */
    private static ServerPlayer getSender(CommandSourceStack source){
        // While a player joins or respawns, the player list doesn't have them yet
        if(source.getEntity() instanceof ServerPlayer player && player.commandSource() == source.source)
            return player;
        for(ServerPlayer player : source.getServer().getPlayerList().getPlayers()){
            if(player.commandSource() == source.source)
                return player;
        }
        return null;
    }

    @FunctionalInterface
    private interface Action {

        List<Message> run(String modid, RemoteActor actor) throws RemoteCommands.CommandProblem;
    }
}
