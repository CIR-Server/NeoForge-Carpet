package neoforge_carpet.compat.kubejs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventTargetType;
import dev.latvian.mods.kubejs.event.KubeEvent;
import dev.latvian.mods.kubejs.event.TargetedEventHandler;
import dev.latvian.mods.kubejs.script.KubeJSContext;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.NativeJSON;
import dev.latvian.mods.rhino.json.JsonParser;
import neoforge_carpet.player.CarpetPlayer;
import neoforge_carpet.script.CarpetContext;
import neoforge_carpet.script.CarpetExpression;
import neoforge_carpet.script.annotation.ScarpetFunction;
import neoforge_carpet.script.api.Auxiliary;
import neoforge_carpet.script.exception.InternalExpressionException;
import neoforge_carpet.script.external.Vanilla;
import neoforge_carpet.script.value.Value;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class ScarpetKubeJsBridge {
    static final EventGroup EVENTS = EventGroup.of("ScarpetEvents");
    private static final TargetedEventHandler<ResourceLocation> CALL = EVENTS.server("call", () -> Call.class)
            .requiredTarget(EventTargetType.ID).hasResult()
            .exceptionHandler((event, listener, failure) -> {
                ((Call) event).failed = true;
                return failure;
            });


    private ScarpetKubeJsBridge() {
    }

    @ScarpetFunction(functionName = "kubejs_call", maxParams = ScarpetFunction.UNLIMITED_PARAMS)
    public static Value call(neoforge_carpet.script.Context context, String function, Value... arguments) {
        CarpetContext call = (CarpetContext) context;
        if (!Vanilla.ServerPlayer_canScriptGeneral(call.source()) || !Vanilla.ServerPlayer_canScriptACE(call.source())) {
            throw new InternalExpressionException("kubejs_call requires permission to execute Scarpet code");
        }
        if (!call.server().isSameThread()) {
            throw new InternalExpressionException("kubejs_call must run on the server thread");
        }
        ResourceLocation id = ResourceLocation.tryParse(function);
        if (id == null || !CALL.hasListeners(id)) {
            throw new InternalExpressionException("No KubeJS Scarpet function is registered for '" + function + "'");
        }

        Call event = new Call(call, arguments);
        try {
            Object result = CALL.post(event, id).value();
            if (event.failed) {
                throw new InternalExpressionException("KubeJS Scarpet function '" + id + "' failed. See the KubeJS server log");
            }
            return result instanceof Value value ? value : Value.NULL;
        } finally {
            event.caller = null;
        }
    }

    static void notifyOnLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof CarpetPlayer) && !player.isFakePlayer()) {
            var server = player.server;
            var profile = player.getGameProfile();
            if (server.isSingleplayerOwner(profile) || server.getPlayerList().getOps().get(profile) != null) {
                player.sendSystemMessage(Component.literal("[Carpet]KubeJS已安装，允许JavaScript脚本替代Scarpet"));
            }
        }
    }

    private static Object toJavaScript(Context context, JsonElement data) {
        try {
            return new JsonParser(((KubeJSContext) context).topLevelScope).parseValue(context, data.toString());
        } catch (JsonParser.ParseException error) {
            throw new IllegalArgumentException("Cannot represent this Scarpet value in JavaScript", error);
        }
    }

    public static final class Call implements KubeEvent {
        private final JsonArray arguments = new JsonArray();
        private CarpetContext caller;
        private boolean failed;

        private Call(CarpetContext caller, Value[] args) {
            this.caller = caller;
            for (Value arg : args) {
                arguments.add(arg.toJson());
            }
        }

        public Object args(Context context) {
            return toJavaScript(context, arguments);
        }

        public MinecraftServer getServer() {
            return activeCaller().server();
        }

        public ServerLevel getLevel() {
            return activeCaller().level();
        }

        public ServerPlayer getPlayer() {
            return activeCaller().source().getPlayer();
        }

        public Object evaluate(Context context, String expression) {
            CarpetContext active = activeCaller();
            var source = active.source();
            Value value = new CarpetExpression(active.host.main, expression, source, active.origin())
                    .scriptRunCommand(active.host, BlockPos.containing(source.getPosition()));
            return toJavaScript(context, value.toJson());
        }

        @Override
        public Value mapExitValue(Context context, Object result) {
            String json = NativeJSON.stringify(result, null, null, context);
            Value value = Auxiliary.GSON.fromJson(json, Value.class);
            return value == null ? Value.NULL : value;
        }

        private CarpetContext activeCaller() {
            if (caller == null || !caller.server().isSameThread()) {
                throw new IllegalStateException("The Scarpet call is no longer active");
            }
            return caller;
        }
    }
}
