package neoforge_carpet.player;

import java.util.Locale;
import neoforge_carpet.i18n.CarpetLanguage;
import net.minecraft.network.chat.Component;

import static neoforge_carpet.player.EntityPlayerActionPack.Action;
import static neoforge_carpet.player.EntityPlayerActionPack.ActionType;

public enum BotInventoryAction {
    ATTACK_ONCE, ATTACK_CONTINUOUS, ATTACK_INTERVAL, ATTACK_STOP,
    USE_ONCE, USE_CONTINUOUS, USE_INTERVAL, USE_STOP,
    MOVE_FORWARD, MOVE_BACKWARD, MOVE_LEFT, MOVE_RIGHT, MOVE_STOP,
    YAW_EAST, YAW_SOUTH, YAW_WEST, YAW_NORTH, YAW_ANGLE,
    PITCH_UP, PITCH_DOWN, PITCH_FORWARD, PITCH_ANGLE,
    SNEAK_ON, SNEAK_OFF, REFILL,
    JUMP_ONCE, JUMP_CONTINUOUS, JUMP_INTERVAL, JUMP_STOP,
    STOP_ALL;

    public static final int MAX_INTERVAL = 32767;
    private static final BotInventoryAction[] WIRE_VALUES = values();

    static BotInventoryAction byId(int id) {
        return id >= 0 && id < WIRE_VALUES.length ? WIRE_VALUES[id] : null;
    }

    boolean apply(CarpetPlayer bot, int ticks, float degrees) {
        if (this == ATTACK_INTERVAL || this == USE_INTERVAL || this == JUMP_INTERVAL) {
            if (ticks < 1 || ticks > MAX_INTERVAL) {
                return false;
            }
        }
        if ((this == YAW_ANGLE || this == PITCH_ANGLE) && !Float.isFinite(degrees)) {
            return false;
        }
        if (this == PITCH_ANGLE && (degrees < -90 || degrees > 90)) {
            return false;
        }
        EntityPlayerActionPack actions = bot.actions();
        switch (this) {
            case ATTACK_ONCE -> actions.start(ActionType.ATTACK, Action.once());
            case ATTACK_CONTINUOUS -> actions.start(ActionType.ATTACK, Action.continuous());
            case ATTACK_INTERVAL -> actions.start(ActionType.ATTACK, Action.interval(ticks));
            case ATTACK_STOP -> actions.start(ActionType.ATTACK, null);
            case USE_ONCE -> actions.start(ActionType.USE, Action.once());
            case USE_CONTINUOUS -> actions.start(ActionType.USE, Action.continuous());
            case USE_INTERVAL -> actions.start(ActionType.USE, Action.interval(ticks));
            case USE_STOP -> actions.start(ActionType.USE, null);
            case MOVE_FORWARD -> actions.stopWalking().setForward(1);
            case MOVE_BACKWARD -> actions.stopWalking().setForward(-1);
            case MOVE_LEFT -> actions.stopWalking().setStrafing(1);
            case MOVE_RIGHT -> actions.stopWalking().setStrafing(-1);
            case MOVE_STOP -> actions.stopWalking();
            case YAW_EAST -> actions.look(-90, bot.getXRot());
            case YAW_SOUTH -> actions.look(0, bot.getXRot());
            case YAW_WEST -> actions.look(90, bot.getXRot());
            case YAW_NORTH -> actions.look(180, bot.getXRot());
            case YAW_ANGLE -> actions.look(degrees, bot.getXRot());
            case PITCH_UP -> actions.look(bot.getYRot(), -90);
            case PITCH_DOWN -> actions.look(bot.getYRot(), 90);
            case PITCH_FORWARD -> actions.look(bot.getYRot(), 0);
            case PITCH_ANGLE -> actions.look(bot.getYRot(), degrees);
            case SNEAK_ON -> actions.setSneaking(true);
            case SNEAK_OFF -> actions.setSneaking(false);
            case REFILL -> bot.setRefillEnabled(!bot.refillEnabled());
            case JUMP_ONCE -> actions.start(ActionType.JUMP, Action.once());
            case JUMP_CONTINUOUS -> actions.start(ActionType.JUMP, Action.continuous());
            case JUMP_INTERVAL -> actions.start(ActionType.JUMP, Action.interval(ticks));
            case JUMP_STOP -> actions.start(ActionType.JUMP, null);
            case STOP_ALL -> actions.stopAll();
        }
        return true;
    }

    Component feedback(CarpetLanguage language, CarpetPlayer bot) {
        String key = this == REFILL ? (bot.refillEnabled() ? "refill_on" : "refill_off") : name().toLowerCase(Locale.ROOT);
        return BotInventoryUi.textWithFallback("action.done." + key, language);
    }
}
