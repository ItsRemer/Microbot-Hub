package net.runelite.client.plugins.microbot.slayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Mandatory equipment and carried-item requirements for Slayer monsters.
 *
 * <p>Each requirement contains alternatives, ordered from preferred to
 * fallback. Rules may overlap; for example, Rune dragons receive both the
 * general dragon shield requirement and their insulated-boots requirement.</p>
 */
final class SlayerTaskEquipment {

    enum Placement {
        EQUIPPED,
        CARRIED
    }

    static final class Requirement {
        private final String label;
        private final Placement placement;
        private final boolean specificWeapon;
        private final List<String> alternatives;

        private Requirement(
                String label,
                Placement placement,
                boolean specificWeapon,
                String... alternatives) {
            this.label = label;
            this.placement = placement;
            this.specificWeapon = specificWeapon;
            this.alternatives = Arrays.asList(alternatives);
        }

        String getLabel() {
            return label;
        }

        Placement getPlacement() {
            return placement;
        }

        boolean isSpecificWeapon() {
            return specificWeapon;
        }

        List<String> getAlternatives() {
            return alternatives;
        }

        String describeAlternatives() {
            return String.join(", ", alternatives);
        }
    }

    private static final class TaskRule {
        private final List<String> taskFragments;
        private final List<Requirement> requirements;

        private TaskRule(
                String[] taskFragments,
                Requirement... requirements) {
            this.taskFragments = Arrays.asList(taskFragments);
            this.requirements = Arrays.asList(requirements);
        }

        private boolean matches(String normalizedTaskName) {
            return taskFragments.stream()
                    .anyMatch(normalizedTaskName::contains);
        }
    }

    private static final List<TaskRule> RULES = Arrays.asList(
            rule(new String[]{"aberrant spectre"},
                    equipped("spectre head protection",
                            "Slayer helmet", "Nose peg")),
            rule(new String[]{"banshee"},
                    equipped("banshee ear protection",
                            "Slayer helmet", "Earmuffs")),
            rule(new String[]{"basilisk", "cockatrice"},
                    equipped("reflective shield",
                            "V's shield", "Mirror shield")),
            rule(new String[]{"cave bug", "cave slime"},
                    carried("lit cave light",
                            "Bullseye lantern (lit)")),
            rule(new String[]{"cave horror"},
                    equipped("cave horror protection",
                            "Witchwood icon"),
                    carried("lit cave light",
                            "Bullseye lantern (lit)")),
            rule(new String[]{"drake", "wyrm", "hydra"},
                    equipped("Karuulm heat protection",
                            "Boots of brimstone",
                            "Granite boots",
                            "Boots of stone")),
            rule(new String[]{"dust devil", "smoke devil"},
                    equipped("smoke protection",
                            "Slayer helmet", "Facemask")),
            rule(new String[]{"fever spider"},
                    equipped("fever protection", "Slayer gloves")),
            rule(new String[]{"fossil island wyvern"},
                    equipped("wyvern shield",
                            "Ancient wyvern shield",
                            "Dragonfire shield",
                            "Mind shield",
                            "Elemental shield",
                            "Anti-dragon shield")),
            rule(new String[]{"harpie bug"},
                    equipped("harpie bug lantern", "Lit bug lantern")),
            rule(new String[]{"killerwatt"},
                    equipped("electrical protection", "Insulated boots")),
            rule(new String[]{"kurask", "turoth"},
                    weapon("leaf-bladed weapon",
                            "Leaf-bladed battleaxe",
                            "Leaf-bladed sword",
                            "Leaf-bladed spear")),
            rule(new String[]{"skeletal wyvern"},
                    equipped("wyvern shield",
                            "Dragonfire shield",
                            "Mind shield",
                            "Elemental shield",
                            "Anti-dragon shield")),
            rule(new String[]{"sourhog"},
                    equipped("sourhog eye protection",
                            "Slayer helmet", "Reinforced goggles")),
            rule(new String[]{"wall beast"},
                    equipped("wall beast head protection",
                            "Slayer helmet", "Spiny helmet")),
            rule(new String[]{"zygomite"},
                    carried("fungicide sprayer",
                            "Fungicide spray 10",
                            "Fungicide spray 9",
                            "Fungicide spray 8",
                            "Fungicide spray 7",
                            "Fungicide spray 6",
                            "Fungicide spray 5",
                            "Fungicide spray 4",
                            "Fungicide spray 3",
                            "Fungicide spray 2",
                            "Fungicide spray 1",
                            "Fungicide spray"),
                    carried("fungicide refill", "Fungicide")),
            rule(new String[]{"dragon"},
                    equipped("dragonfire shield",
                            "Dragonfire shield", "Anti-dragon shield")),
            rule(new String[]{"rune dragon"},
                    equipped("rune dragon electrical protection",
                            "Insulated boots"))
    );

    private SlayerTaskEquipment() {
    }

    static List<Requirement> forTask(String taskName) {
        if (taskName == null || taskName.trim().isEmpty()) {
            return new ArrayList<>();
        }

        String normalized = taskName.toLowerCase(Locale.ROOT).trim();
        Map<String, Requirement> matched = new LinkedHashMap<>();
        for (TaskRule rule : RULES) {
            if (!rule.matches(normalized)) {
                continue;
            }
            for (Requirement requirement : rule.requirements) {
                matched.putIfAbsent(
                        requirement.getLabel(), requirement);
            }
        }
        return new ArrayList<>(matched.values());
    }

    static boolean hasSpecificWeaponRequirement(String taskName) {
        return forTask(taskName).stream()
                .anyMatch(Requirement::isSpecificWeapon);
    }

    private static TaskRule rule(
            String[] taskFragments,
            Requirement... requirements) {
        return new TaskRule(taskFragments, requirements);
    }

    private static Requirement equipped(
            String label,
            String... alternatives) {
        return new Requirement(
                label, Placement.EQUIPPED, false, alternatives);
    }

    private static Requirement carried(
            String label,
            String... alternatives) {
        return new Requirement(
                label, Placement.CARRIED, false, alternatives);
    }

    private static Requirement weapon(
            String label,
            String... alternatives) {
        return new Requirement(
                label, Placement.EQUIPPED, true, alternatives);
    }
}
