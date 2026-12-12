package neoforge_carpet.compat;

import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Mod dependencies used to hide rules whose integration is unavailable. */
public final class RuleModRequirements {
    private RuleModRequirements() {
    }

    public static boolean available(Setting<?> rule) {
        for (String mod : required(rule.name)) {
            if (!ModList.get().isLoaded(mod)) {
                return false;
            }
        }
        return true;
    }

    public static List<String> required(String ruleName) {
        if (ruleName.startsWith("apoth")) {
            if (ruleName.equals("apothInvaderCataclysmDisabled")) {
                return List.of("apotheosis", "cataclysm");
            }
            return List.of("apotheosis");
        }
        if (ruleName.equals("coeLocate")) {
            return List.of("createoreexcavation");
        }
        if (ruleName.equals("fakePlayerJoinTeams")) {
            return List.of("ftbteams");
        }
        if (ruleName.startsWith("createDiesel") || ruleName.equals("cdgOilLocate")) {
            return List.of("create", "createdieselgenerators");
        }
        if (ruleName.equals("ceiGemCutAllowance")) {
            return List.of("create", "create_enchantment_industry", "apotheosis");
        }
        if (ruleName.startsWith("cei")) {
            return List.of("create", "create_enchantment_industry");
        }
        if (ruleName.startsWith("cir")) {
            return List.of("create_cir_addition");
        }
        if (ruleName.startsWith("create")) {
            return List.of("create");
        }
        if (ruleName.equals("allowWorldEditInSurvival") || ruleName.equals("allowCompassTp")) {
            return List.of("worldedit");
        }
        if (ruleName.equals("physicsStructureBedsDisabled")) {
            return List.of("sable");
        }
        if (ruleName.equals("carryOnSpectatorNoCarry")) {
            return List.of("carryon");
        }
        return List.of();
    }

    public static List<String> missingMods() {
        Set<String> missing = new LinkedHashSet<>();
        for (Setting<?> rule : CarpetSettings.rules()) {
            for (String mod : required(rule.name)) {
                if (!ModList.get().isLoaded(mod)) {
                    missing.add(mod);
                }
            }
        }
        List<String> result = new ArrayList<>(missing);
        result.sort(String::compareTo);
        return result;
    }
}
