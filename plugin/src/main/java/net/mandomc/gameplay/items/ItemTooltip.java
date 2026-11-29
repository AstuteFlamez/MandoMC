package net.mandomc.gameplay.items;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.KeybindComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.TranslationArgument;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.mandomc.gameplay.credits.CreditLedger;
import net.mandomc.gameplay.jawa.JawaSellPrices;
import org.bukkit.configuration.ConfigurationSection;

/** Composes a tooltip from its existing description, item-specific facts and applicable actions. */
public final class ItemTooltip {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();
    private static final Pattern FIELD = Pattern.compile("^([A-Za-z][A-Za-z 0-9-]{0,24}):\\s+(.+)$");
    private static final Pattern CONTROL = Pattern.compile("^\\[(.+)\\]\\s+([^\\[].*)$");
    private static final Pattern WEAPON_FIELD = Pattern.compile("^(Damage|Fire rate|Accuracy|Splash|Shots to overheat|Trigger delay) (.+)$");
    private static final Pattern LOADED = Pattern.compile("(?i)^\\[?Loaded\\]?[: ]+\\d+\\s*/\\s*\\d+.*$");
    private static final String MENU_FOOTER = "mandomc:item-menu-footer";
    private final ConfigurationSection language;
    private final MiniMessage mini = MiniMessage.miniMessage();
    private final java.util.Map<String, List<Component>> prices;
    private final List<Component> defaultPrice;

    public ItemTooltip(ConfigurationSection language) {
        this(language, new JawaSellPrices(List.of(), 1));
    }

    public ItemTooltip(ConfigurationSection language, JawaSellPrices sellPrices) {
        this.language = language;
        var rows = new java.util.HashMap<String, List<Component>>();
        sellPrices.configured().forEach((id, rate) -> rows.put(id, priceRows(rate)));
        prices = java.util.Map.copyOf(rows);
        defaultPrice = priceRows(sellPrices.fallback());
    }

    public List<Component> price(String id) {
        return prices.getOrDefault(id, defaultPrice);
    }

    private List<Component> priceRows(JawaSellPrices.Rate rate) {
        String quantity = rate.amount() == 1 ? "each" : "per " + rate.amount();
        return List.of(
                mini.deserialize(language.getString("price", "<#88dda8>[Price] <#c9f5d5>$<credits> <quantity>"),
                        Placeholder.unparsed("credits", CreditLedger.format(rate.cents())),
                        Placeholder.unparsed("quantity", quantity)).decoration(TextDecoration.ITALIC, false),
                mini.deserialize(language.getString("price-location",
                        "<#c9f5d5>Sell to Jawas in the Tatooine wilderness.")).decoration(TextDecoration.ITALIC, false));
    }

    public Component title(Component title, String rarity, boolean customName) {
        var color = rarity == null ? null : TextColor.fromHexString(language.getString("rarity-title-colors." + rarity, ""));
        var regular = titlePart(title, color, customName);
        return color == null ? regular : regular.color(color);
    }

    private static Component titlePart(Component part, TextColor color, boolean customName) {
        if (part.hasDecoration(TextDecoration.BOLD)) part = part.decoration(TextDecoration.BOLD, false);
        if (customName || part.hasDecoration(TextDecoration.ITALIC)) part = part.decoration(TextDecoration.ITALIC, false);
        if (color != null && part.color() != null) part = part.color(color);
        if (part instanceof TranslatableComponent translated && !translated.arguments().isEmpty()) {
            part = translated.arguments(translated.arguments().stream().map(argument ->
                    argument.value() instanceof Component text
                            ? TranslationArgument.component(titlePart(text, color, false)) : argument).toList());
        }
        if (!part.children().isEmpty()) {
            part = part.children(part.children().stream().map(child -> titlePart(child, color, false)).toList());
        }
        return part;
    }

    public Component stat(String label, String value) {
        return mini.deserialize(language.getString("stat"), Placeholder.unparsed("label", label),
                Placeholder.unparsed("value", value)).decoration(TextDecoration.ITALIC, false);
    }

    public static String number(double value) {
        return BigDecimal.valueOf(value).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    public List<Component> actions(String group) {
        return language.getStringList("controls." + group).stream()
                .map(line -> mini.deserialize(line).decoration(TextDecoration.ITALIC, false)).toList();
    }

    static Component menuFooter(Component text) {
        return MiniMessage.miniMessage().deserialize("<gradient:#d8a8de:#eacfea><text></gradient>",
                        Placeholder.unparsed("text", PLAIN.serialize(text)))
                .decoration(TextDecoration.ITALIC, false).insertion(MENU_FOOTER);
    }

    /** Shared by the vendor template reader and the renderer for already-issued weapons. */
    public static boolean weaponStat(String value) {
        return WEAPON_FIELD.matcher(value).matches();
    }

    public static boolean weaponDetail(Component line) {
        String value = PLAIN.serialize(line).strip();
        return weaponStat(value) || value.startsWith("Takes ") || LOADED.matcher(value).matches()
                || value.equalsIgnoreCase("Blaster Stats")
                || value.endsWith("] Reload") || value.endsWith("] Vent");
    }

    public Component weaponDetailRow(Component line) {
        var field = WEAPON_FIELD.matcher(PLAIN.serialize(line).strip());
        if (!field.matches()) return formatControl(line);
        String label = switch (field.group(1)) {
            case "Damage" -> "Base Damage";
            case "Fire rate" -> "Fire Rate";
            case "Shots to overheat" -> "Shots to Overheat";
            case "Trigger delay" -> "Trigger Delay";
            default -> field.group(1);
        };
        return stat(label, field.group(2));
    }

    public List<Component> render(Component badge, List<Component> source, List<Component> facts,
                                  List<Component> actions, boolean blaster, String itemKey) {
        return render(badge, source, facts, actions, blaster, itemKey, List.of());
    }

    public List<Component> render(Component badge, List<Component> source, List<Component> facts,
                                  List<Component> actions, boolean blaster, String itemKey, List<Component> price) {
        var description = new ArrayList<Component>();
        var stats = new ArrayList<>(facts);
        var controls = new ArrayList<Component>();
        var notes = new ArrayList<Component>();
        var footer = new ArrayList<Component>();
        boolean more = false;
        boolean paragraph = false;
        for (Component line : source) {
            if (MENU_FOOTER.equals(line.insertion())) {
                footer.add(line);
                continue;
            }
            String value = PLAIN.serialize(line).strip();
            if (value.isEmpty() && !hasKey(line)) {
                if (!description.isEmpty()) paragraph = true;
                continue;
            }
            if (blaster && weaponDetail(line)) continue;
            var field = FIELD.matcher(value);
            if (field.matches()) {
                stats.add(stat(field.group(1), field.group(2)));
                more = true;
            } else if (value.endsWith(" ⛽")) {
                stats.add(stat("Fuel", value.substring(0, value.length() - 2).strip()));
                more = true;
            } else if (value.equals("Right-click to use")) {
                controls.addAll(actions("use"));
                more = true;
            } else if (value.startsWith("[") || hasKey(line)) {
                controls.add(formatControl(line));
                more = true;
            } else if (more || isYellow(line) || "mandomc:equipment-enchantments".equals(line.insertion())) {
                notes.add(line);
                more = true;
            } else {
                if (paragraph) description.add(Component.empty());
                description.add(line);
                paragraph = false;
            }
        }
        var rows = new ArrayList<Component>();
        if (badge != null) rows.add(badge);
        var replacement = itemKey == null || itemKey.isEmpty() ? null : language.getString("description." + itemKey);
        append(rows, replacement == null ? description
                : List.of(mini.deserialize(replacement).decoration(TextDecoration.ITALIC, false)));
        append(rows, stats);
        if (blaster) controls.addAll(0, actions); else controls.addAll(actions);
        append(rows, controls);
        append(rows, price);
        append(rows, notes);
        append(rows, footer);
        return List.copyOf(rows);
    }

    private Component formatControl(Component original) {
        // Rebuild the key group only. Authored bindings remain client-localized and remappable.
        StringBuilder raw = new StringBuilder();
        flattenKeys(original, raw);
        var match = CONTROL.matcher(raw);
        if (!match.matches()) return original;
        String keys = match.group(1).replace("] + [", " + ");
        Component bound = Component.text(keys)
                .replaceText(b -> b.match("key\\.[a-zA-Z0-9_.]+").replacement((m, ignored) -> Component.keybind(m.group())))
                .replaceText(b -> b.matchLiteral("Right Click").replacement(Component.keybind("key.use")))
                .replaceText(b -> b.matchLiteral("Left Click").replacement(Component.keybind("key.attack")));
        if (keys.equals("Double Sneak")) bound = Component.text("2× ").append(Component.keybind("key.sneak"));
        return mini.deserialize(language.getString("control"), Placeholder.component("keys", bound),
                Placeholder.unparsed("action", match.group(2))).decoration(TextDecoration.ITALIC, false);
    }

    private static void flattenKeys(Component line, StringBuilder out) {
        if (line instanceof KeybindComponent key) out.append(key.keybind());
        else if (line instanceof net.kyori.adventure.text.TextComponent text) out.append(text.content());
        else out.append(PLAIN.serialize(line.children(List.of())));
        line.children().forEach(child -> flattenKeys(child, out));
    }

    private static boolean hasKey(Component line) {
        return line instanceof KeybindComponent || line.children().stream().anyMatch(ItemTooltip::hasKey);
    }

    private static boolean isYellow(Component line) {
        return NamedTextColor.YELLOW.equals(line.color()) || line.children().stream().anyMatch(ItemTooltip::isYellow);
    }

    private static void append(List<Component> out, List<Component> section) {
        if (!section.isEmpty()) {
            if (!out.isEmpty()) out.add(Component.empty());
            out.addAll(section);
        }
    }
}
