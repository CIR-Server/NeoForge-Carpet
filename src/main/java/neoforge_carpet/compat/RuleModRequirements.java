package neoforge_carpet.compat;

import neoforge_carpet.settings.CarpetSettings;
import neoforge_carpet.settings.Setting;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Set;

/** Mod dependencies used to hide rules whose integration is unavailable. */
public final class RuleModRequirements {
    private static final Map<String, Group> OWNERS = CarpetSettings.rules().stream()
            .collect(Collectors.toUnmodifiableMap(rule -> rule.name, rule -> Group.classify(rule.name)));

    private RuleModRequirements() {
    }

    /** Command namespaces only. TOML, Scarpet and integration APIs retain Setting.name. */
    public enum Group {
        GENERAL(""),
        CDG("createdieselgenerators", "cdg", "createDiesel", "cdg"),
        CREATE("create", "create", "create"),
        AE2("ae2", "ae2", "ae2"),
        APPGEN("appgen", "appgen", "appgen"),
        APOTH("apotheosis", "apoth", "apoth"),
        COE("createoreexcavation", "coe", "coe"),
        CEI("create_enchantment_industry", "cei", "cei"),
        CIR("create_cir_addition", "cir", "cir"),
        CCA("createaddition", "cca", "cca"),
        CARRY_ON("carryon", "carryon", "carryOn"),
        FTB_TEAMS("ftbteams"),
        CATACLYSM("cataclysm", "cataclysm", "cataclysm"),
        INFERNAL("infernalmobs", "infernalMobs", "infernalMobs"),
        SABLE("sable", "sable", "sable"),
        WORLD_EDIT("worldedit");

        private final List<String> ids;
        private final List<String> prefixes;

        Group(String id) {
            this(id, id);
        }

        Group(String id, String alias, String... prefixes) {
            this.ids = id.equals(alias) ? List.of(id) : List.of(id, alias);
            this.prefixes = List.of(prefixes);
        }

        public String id() {
            return ids.getFirst();
        }

        public List<String> ids() {
            return ids;
        }

        public boolean loaded() {
            return this == GENERAL || ModList.get().isLoaded(id());
        }

        public String missingMessage() {
            return switch (this) {
                case CDG -> "rules.createdieselgenerators_required";
                case CCA -> "rules.createaddition_required";
                case COE -> "rules.createoreexcavation_required";
                case WORLD_EDIT -> "rules.worldedit_required";
                case CARRY_ON -> "rules.carryon_required";
                case CATACLYSM -> "rules.cataclysm_required";
                case INFERNAL -> "rules.infernalmobs_required";
                case FTB_TEAMS -> "rules.ftbteams_required";
                case CEI -> "rules.cei_required";
                case CIR -> "rules.cir_required";
                case CREATE -> "rules.create_required";
                case AE2 -> "rules.ae2gen_unavailable";
                case APPGEN -> "rules.appgen_required";
                case SABLE -> "rules.sable_required";
                case APOTH -> "rules.apoth_required";
                case GENERAL -> "rules.unknown_rule";
            };
        }

        public static Group byId(String id) {
            for (Group group : values()) {
                if (group != GENERAL && group.ids.contains(id)) {
                    return group;
                }
            }
            return null;
        }

        private String prefix(String name) {
            for (String prefix : prefixes) {
                if (name.startsWith(prefix) && name.length() > prefix.length()
                        && Character.isUpperCase(name.charAt(prefix.length()))) {
                    return prefix;
                }
            }
            return "";
        }

        public String leaf(Setting<?> rule) {
            if (rule == CarpetSettings.ftbDefaultTeam) {
                return "setDefaultTeam";
            }
            if (rule == CarpetSettings.allowWorldEditInSurvival) {
                return "allowInSurvival";
            }
            String prefix = prefix(rule.name);
            if (prefix.isEmpty()) {
                return rule.name;
            }
            return Character.toLowerCase(rule.name.charAt(prefix.length())) + rule.name.substring(prefix.length() + 1);
        }

        public boolean contains(Setting<?> rule) {
            if (rule == CarpetSettings.maxHealthBreakLimit) {
                return this == primary(rule);
            }
            return shared(rule.name) ? this == CREATE || this == SABLE : OWNERS.get(rule.name) == this;
        }

        public String path(Setting<?> rule) {
            return this == GENERAL ? rule.name : id() + " " + leaf(rule);
        }

        public static Group primary(Setting<?> rule) {
            // The health cap remains useful without Infernal Mobs. Keep the old flat command then.
            if (rule == CarpetSettings.maxHealthBreakLimit && INFERNAL.loaded()) {
                return INFERNAL;
            }
            if (shared(rule.name)) {
                return CREATE.loaded() ? CREATE : SABLE.loaded() ? SABLE : GENERAL;
            }
            return OWNERS.get(rule.name);
        }

        private static Group classify(String name) {
            return switch (name) {
                case "fakePlayerJoinTeams", "ftbDefaultTeam" -> FTB_TEAMS;
                case "allowWorldEditInSurvival", "allowCompassTp" -> WORLD_EDIT;
                case "physicsStructureBedsDisabled" -> SABLE;
                default -> {
                    // A specific prefix (createDiesel) wins over its parent (create).
                    Group match = GENERAL;
                    int length = 0;
                    for (Group group : values()) {
                        int candidate = group.prefix(name).length();
                        if (candidate > length) {
                            match = group;
                            length = candidate;
                        }
                    }
                    yield match;
                }
            };
        }
    }

    private static boolean shared(String name) {
        return name.equals("commandDynamicQuery") || name.equals("commandDynamicRemove");
    }

    // /dynamic remains a registered command even on servers without either integration.
    public static boolean canConfigure(Setting<?> rule) {
        return shared(rule.name) || available(rule);
    }

    public static boolean available(Setting<?> rule) {
        if (shared(rule.name)) {
            return Group.CREATE.loaded() || Group.SABLE.loaded();
        }
        for (String mod : required(rule.name)) {
            if (!ModList.get().isLoaded(mod)) {
                return false;
            }
        }
        return true;
    }

    public static List<String> required(String ruleName) {
        if (ruleName.equals("apothInvaderCataclysmDisabled")) {
            return List.of("apotheosis", "cataclysm");
        }
        if (ruleName.equals("sablePreventAssemblyDuplication") || ruleName.equals("sablePreserveDisplayLinks")) {
            return List.of("sable", "create");
        }
        if (ruleName.equals("ceiGemCutAllowance")) {
            return List.of("create", "create_enchantment_industry", "apotheosis");
        }
        if (ruleName.equals("commandSpark")) {
            return List.of("spark");
        }
        Group group = OWNERS.getOrDefault(ruleName, Group.GENERAL);
        return switch (group) {
            case GENERAL -> List.of();
            case CDG, CEI, CCA, COE, CIR -> List.of("create", group.id());
            default -> List.of(group.id());
        };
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
