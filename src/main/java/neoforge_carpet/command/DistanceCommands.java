package neoforge_carpet.command;

import com.mojang.brigadier.CommandDispatcher;
import neoforge_carpet.NeoForgeCarpet;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

// Command forms and distance calculations follow Fabric Carpet's DistanceCommand and DistanceCalculator.
final class DistanceCommands {
    private final Map<Object, Vec3> startPoints = new HashMap<>();

    void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("distance")
                .requires(source -> NeoForgeCarpet.permits(source, NeoForgeCarpet.distanceCommandPermission()))
                .then(literal("from")
                        .executes(c -> setStart(c.getSource(), c.getSource().getPosition()))
                        .then(argument("from", Vec3Argument.vec3())
                                .executes(c -> setStart(c.getSource(), Vec3Argument.getVec3(c, "from")))
                                .then(literal("to")
                                        .executes(c -> measure(c.getSource(), Vec3Argument.getVec3(c, "from"),
                                                c.getSource().getPosition()))
                                        .then(argument("to", Vec3Argument.vec3())
                                                .executes(c -> measure(c.getSource(), Vec3Argument.getVec3(c, "from"),
                                                        Vec3Argument.getVec3(c, "to")))))))
                .then(literal("to")
                        .executes(c -> setEnd(c.getSource(), c.getSource().getPosition()))
                        .then(argument("to", Vec3Argument.vec3())
                                .executes(c -> setEnd(c.getSource(), Vec3Argument.getVec3(c, "to"))))));
    }

    private static Object sourceKey(CommandSourceStack source) {
        return source.getEntity() == null ? source.getTextName() : source.getEntity().getUUID();
    }

    private int setStart(CommandSourceStack source, Vec3 position) {
        startPoints.put(sourceKey(source), position);
        return CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("distance.start", format(position)));
    }

    private int setEnd(CommandSourceStack source, Vec3 position) {
        Vec3 start = startPoints.get(sourceKey(source));
        if (start != null) {
            return measure(source, start, position);
        }
        CarpetCommands.reply(source, CarpetLanguage.forSource(source).text("distance.no_start"));
        setStart(source, position);
        return 0;
    }

    private static int measure(CommandSourceStack source, Vec3 start, Vec3 end) {
        double dx = Math.abs(end.x - start.x);
        double dy = Math.abs(end.y - start.y);
        double dz = Math.abs(end.z - start.z);
        CarpetLanguage language = CarpetLanguage.forSource(source);
        CarpetCommands.reply(source, language.text("distance.between", format(start), format(end)));
        CarpetCommands.reply(source, language.text("distance.spherical", number(Math.sqrt(dx * dx + dy * dy + dz * dz))));
        CarpetCommands.reply(source, language.text("distance.cylindrical", number(Math.hypot(dx, dz))));
        CarpetCommands.reply(source, language.text("distance.manhattan", String.format(Locale.ROOT, "%.1f", dx + dy + dz)));
        return 1;
    }

    private static String format(Vec3 position) {
        return String.format(Locale.ROOT, "[%.2f, %.2f, %.2f]", position.x, position.y, position.z);
    }

    private static String number(double distance) {
        return String.format(Locale.ROOT, "%.2f", distance);
    }
}
