
package me.aimvortex.companiongirls;

import net.citizensnpcs.api.CitizensAPI;
import net.citizensnpcs.api.event.NPCRightClickEvent;
import net.citizensnpcs.api.npc.NPC;
import net.citizensnpcs.trait.SkinTrait;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CompanionGirlsPlugin extends JavaPlugin
        implements CommandExecutor, TabCompleter, Listener {

    private final Map<UUID, Integer> companions = new HashMap<>();
    private final Map<UUID, String> companionNames = new HashMap<>();
    private final Map<UUID, Boolean> following = new HashMap<>();
    private final Map<UUID, Long> talkCooldowns = new HashMap<>();

    private BukkitTask followTask;

    private static final List<String> CHARACTERS =
            List.of("luna", "yuki", "sakura", "kira", "miyu");

    private static final Pattern HEX_PATTERN =
            Pattern.compile("&#([A-Fa-f0-9]{6})");

    @Override
    public void onEnable() {
        if (Bukkit.getPluginManager().getPlugin("Citizens") == null
                || !Bukkit.getPluginManager().isPluginEnabled("Citizens")
                || !CitizensAPI.hasImplementation()) {
            getLogger().severe("Citizens is missing or disabled!");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        if (getCommand("companion") == null) {
            getLogger().severe("Command companion is missing from plugin.yml!");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();

        getServer().getPluginManager().registerEvents(this, this);

        getCommand("companion").setExecutor(this);
        getCommand("companion").setTabCompleter(this);

        loadCompanions();

        if (getConfig().getBoolean(
                "settings.navigation.enabled", true)) {
            startFollowTask();
        }

        getLogger().info("CompanionGirls enabled!");
    }

    @Override
    public void onDisable() {
        if (followTask != null) {
            followTask.cancel();
        }

        saveCompanions();

        if (CitizensAPI.hasImplementation()) {
            CitizensAPI.getNPCRegistry().saveToStore();
        }
    }

    // --------------------------------------------------
    // COLOR
    // --------------------------------------------------

    private String color(String text) {
        if (text == null) {
            return "";
        }

        Matcher matcher = HEX_PATTERN.matcher(text);
        StringBuffer output = new StringBuffer();

        while (matcher.find()) {
            try {
                net.md_5.bungee.api.ChatColor hex =
                        net.md_5.bungee.api.ChatColor.of(
                                "#" + matcher.group(1));

                matcher.appendReplacement(
                        output,
                        Matcher.quoteReplacement(hex.toString()));

            } catch (IllegalArgumentException ignored) {
                matcher.appendReplacement(
                        output,
                        Matcher.quoteReplacement(matcher.group()));
            }
        }

        matcher.appendTail(output);

        return ChatColor.translateAlternateColorCodes(
                '&', output.toString());
    }

    private String prefix() {
        return color(getConfig().getString(
                "settings.prefix",
                "&d&lCompanionGirls &8» &r"));
    }

    private String characterPath(String name) {
        return "characters."
                + name.toLowerCase(Locale.ROOT)
                + ".";
    }

    private String capitalize(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }

        return value.substring(0, 1).toUpperCase(Locale.ROOT)
                + value.substring(1);
    }

    // --------------------------------------------------
    // CHARACTER CONFIG
    // --------------------------------------------------

    private boolean characterEnabled(String name) {
        return getConfig().getBoolean(
                characterPath(name) + "enabled", true);
    }

    private String characterDisplayName(String name) {
        String path = characterPath(name);

        String configured = getConfig().getString(
                path + "display-name",
                getConfig().getString(
                        "settings.name.format",
                        "&d&l{character}")
                        .replace("{character}", capitalize(name)));

        return color(configured.replace(
                "{character}", capitalize(name)));
    }

    private Color characterArmorColor(String name) {
        String hex = getConfig().getString(
                characterPath(name) + "color",
                "#AA00FF");

        try {
            if (hex.startsWith("#") && hex.length() == 7) {
                return Color.fromRGB(
                        Integer.parseInt(hex.substring(1, 3), 16),
                        Integer.parseInt(hex.substring(3, 5), 16),
                        Integer.parseInt(hex.substring(5, 7), 16));
            }
        } catch (NumberFormatException ignored) {
        }

        return Color.fromRGB(170, 0, 255);
    }

    // --------------------------------------------------
    // SAVING / LOADING
    // --------------------------------------------------

    private void loadCompanions() {
        if (!getConfig().isConfigurationSection("owners")) {
            return;
        }

        for (String key :
                getConfig().getConfigurationSection("owners")
                        .getKeys(false)) {

            try {
                UUID owner = UUID.fromString(key);

                int npcId = getConfig().getInt(
                        "owners." + key + ".npcId");

                String name = getConfig().getString(
                        "owners." + key + ".character",
                        "luna");

                NPC npc = CitizensAPI.getNPCRegistry()
                        .getById(npcId);

                if (npc == null) {
                    getLogger().warning(
                            "Saved NPC " + npcId + " was not found.");
                    continue;
                }

                companions.put(owner, npcId);
                companionNames.put(owner, name);

                following.put(owner,
                        getConfig().getBoolean(
                                "owners." + key + ".following",
                                true));

            } catch (IllegalArgumentException ex) {
                getLogger().warning(
                        "Invalid owner UUID in config: " + key);
            }
        }
    }

    private void saveCompanions() {
        getConfig().set("owners", null);

        for (UUID owner : companions.keySet()) {
            String path = "owners." + owner;

            getConfig().set(
                    path + ".npcId",
                    companions.get(owner));

            getConfig().set(
                    path + ".character",
                    companionNames.getOrDefault(owner, "luna"));

            getConfig().set(
                    path + ".following",
                    following.getOrDefault(owner, true));
        }

        saveConfig();
    }

    // --------------------------------------------------
    // FOLLOW NAVIGATION
    // --------------------------------------------------

    private void startFollowTask() {
        long interval = Math.max(
                1L,
                getConfig().getLong(
                        "settings.navigation.update-interval",
                        10L));

        followTask = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> {
                    for (UUID owner :
                            new ArrayList<>(companions.keySet())) {

                        Player player = Bukkit.getPlayer(owner);

                        if (player == null
                                || !player.isOnline()
                                || !following.getOrDefault(
                                        owner, false)) {
                            continue;
                        }

                        NPC npc = getCompanion(owner);

                        if (npc == null || !npc.isSpawned()) {
                            continue;
                        }

                        Entity entity = npc.getEntity();

                        if (entity == null || !entity.isValid()) {
                            continue;
                        }

                        if (!entity.getWorld().equals(
                                player.getWorld())) {

                            entity.teleport(player.getLocation());
                            npc.getNavigator().cancelNavigation();
                            continue;
                        }

                        double distanceSquared =
                                entity.getLocation().distanceSquared(
                                        player.getLocation());

                        double teleportDistance =
                                getConfig().getDouble(
                                        "settings.navigation.teleport-distance",
                                        16.0);

                        if (distanceSquared
                                > teleportDistance * teleportDistance) {

                            Location target =
                                    player.getLocation().clone().add(
                                            getConfig().getDouble(
                                                    "settings.navigation.teleport-offset.x",
                                                    1.0),
                                            getConfig().getDouble(
                                                    "settings.navigation.teleport-offset.y",
                                                    0.0),
                                            getConfig().getDouble(
                                                    "settings.navigation.teleport-offset.z",
                                                    1.0));

                            entity.teleport(target);
                            npc.getNavigator().cancelNavigation();
                            continue;
                        }

                        double startDistance =
                                getConfig().getDouble(
                                        "settings.navigation.start-follow-distance",
                                        4.0);

                        double stopDistance =
                                getConfig().getDouble(
                                        "settings.navigation.follow-distance",
                                        3.0);

                        if (distanceSquared
                                > startDistance * startDistance) {

                            if (!npc.getNavigator().isNavigating()) {
                                npc.getNavigator().setTarget(
                                        player, false);
                            }

                        } else if (distanceSquared
                                <= stopDistance * stopDistance
                                && npc.getNavigator().isNavigating()) {

                            npc.getNavigator().cancelNavigation();
                        }
                    }
                },
                20L,
                interval);
    }

    // --------------------------------------------------
    // COMMANDS
    // --------------------------------------------------

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage(
                    "This command can only be used by a player.");
            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {

            case "help" -> sendHelp(player);

            case "spawn" -> {
                if (args.length < 2) {
                    player.sendMessage(prefix()
                            + color("&cUsage: /companion spawn <name>"));
                    return true;
                }

                spawnCompanion(player, args[1]);
            }

            case "follow" -> {
                if (!hasCompanion(player)) {
                    player.sendMessage(prefix()
                            + color("&cYou don't have a companion!"));
                    return true;
                }

                following.put(player.getUniqueId(), true);

                player.sendMessage(prefix()
                        + color("&aYour companion is following you!"));
            }

            case "stay" -> {
                if (!hasCompanion(player)) {
                    player.sendMessage(prefix()
                            + color("&cYou don't have a companion!"));
                    return true;
                }

                following.put(player.getUniqueId(), false);

                NPC npc = getCompanion(player.getUniqueId());

                if (npc != null) {
                    npc.getNavigator().cancelNavigation();
                }

                player.sendMessage(prefix()
                        + color("&bYour companion will stay here."));
            }

            case "talk" -> talk(player);

            case "remove" -> removeCompanion(player);

            case "list" -> {
                player.sendMessage(prefix()
                        + color("&7Available companions:"));

                for (String name : CHARACTERS) {
                    if (characterEnabled(name)) {
                        player.sendMessage(
                                characterDisplayName(name));
                    }
                }
            }

            default -> sendHelp(player);
        }

        saveCompanions();
        return true;
    }

    // --------------------------------------------------
    // SPAWN
    // --------------------------------------------------

    private void spawnCompanion(
            Player player,
            String requestedName) {

        String name = requestedName.toLowerCase(
                Locale.ROOT);

        if (!CHARACTERS.contains(name)
                || !characterEnabled(name)) {

            player.sendMessage(prefix()
                    + color("&cUnknown or disabled character."));

            player.sendMessage(prefix()
                    + color("&7Available: Luna, Yuki, Sakura, Kira, Miyu"));

            return;
        }

        UUID owner = player.getUniqueId();

        if (companions.containsKey(owner)) {
            if (!player.isOp()) {
                player.sendMessage(prefix()
                        + color("&cYou already have a companion!"));
                player.sendMessage(prefix()
                        + color("&7Use &d/cm remove &7before summoning another."));
                return;
            }

            // OP multi-companion storage is added in the next implementation
            // phase. For now, prevent accidental destruction of an existing
            // companion rather than silently replacing it.
            player.sendMessage(prefix()
                    + color("&eOP multi-summon support is being added next."));
            return;
        }

        String skinName = getConfig().getString(
                characterPath(name) + "skin",
                "Notch");

        if (skinName == null || skinName.isBlank()) {
            skinName = "Notch";
        }

        NPC npc = CitizensAPI.getNPCRegistry()
                .createNPC(
                        EntityType.PLAYER,
                        characterDisplayName(name));

        npc.setProtected(
                getConfig().getBoolean(
                        "settings.companion.invulnerable",
                        true));

        npc.setUseMinecraftAI(false);

        if (getConfig().getBoolean(
                "settings.skins.enabled", true)) {

            SkinTrait skin = npc.getOrAddTrait(
                    SkinTrait.class);

            skin.setFetchDefaultSkin(
                    getConfig().getBoolean(
                            "settings.skins.fetch-default-skin",
                            false));

            skin.setShouldUpdateSkins(
                    getConfig().getBoolean(
                            "settings.skins.update-skin-on-spawn",
                            true));

            skin.setSkinName(
                    skinName,
                    getConfig().getBoolean(
                            "settings.skins.update-skin-on-spawn",
                            true));
        }

        if (!npc.spawn(player.getLocation())) {
            npc.destroy();

            player.sendMessage(prefix()
                    + color("&cCouldn't spawn your companion here."));

            return;
        }

        Entity entity = npc.getEntity();

        if (entity != null) {
            entity.setSilent(
                    getConfig().getBoolean(
                            "settings.companion.silent",
                            false));

            // Entity#setCollidable(boolean) is not available
            // in the Paper API used by this project.
            // Do not call it here; this was causing the build error.

            if (entity instanceof Player npcPlayer
                    && getConfig().getBoolean(
                            "settings.outfit.enabled", true)
                    && getConfig().getBoolean(
                            "settings.outfit.leather-armor", true)) {

                equipCharacter(npcPlayer, name);
            }
        }

        companions.put(owner, npc.getId());
        companionNames.put(owner, name);
        following.put(owner, true);

        saveCompanions();

        player.sendMessage(prefix()
                + color("&aYou summoned ")
                + characterDisplayName(name)
                + color("&a!"));

        player.sendMessage(prefix()
                + color("&7Skin: &b" + skinName));

        player.sendMessage(prefix()
                + color("&7Use &d/companion talk &7to interact."));
    }

    // --------------------------------------------------
    // OUTFIT
    // --------------------------------------------------

    private void equipCharacter(
            Player npcPlayer,
            String name) {

        Color armorColor = characterArmorColor(name);

        npcPlayer.getInventory().setHelmet(
                leather(Material.LEATHER_HELMET, armorColor));

        npcPlayer.getInventory().setChestplate(
                leather(Material.LEATHER_CHESTPLATE, armorColor));

        npcPlayer.getInventory().setLeggings(
                      leather(Material.LEATHER_LEGGINGS, armorColor));

        npcPlayer.getInventory().setBoots(
                leather(Material.LEATHER_BOOTS, armorColor));
    }

    private ItemStack leather(
            Material material,
            Color armorColor) {

        ItemStack item = new ItemStack(material);

        LeatherArmorMeta meta =
                (LeatherArmorMeta) item.getItemMeta();

        if (meta != null) {
            meta.setColor(armorColor);
            item.setItemMeta(meta);
        }

        return item;
    }

    // --------------------------------------------------
    // NPC INTERACTION
    // --------------------------------------------------

    @EventHandler
    public void onNpcRightClick(
            NPCRightClickEvent event) {

        NPC npc = event.getNPC();

        for (Map.Entry<UUID, Integer> entry :
                companions.entrySet()) {

            if (entry.getValue() != npc.getId()) {
                continue;
            }

            Player clicker = event.getClicker();

            boolean ownerOnly = getConfig().getBoolean(
                    "settings.interaction.owner-only",
                    true);

            if (ownerOnly
                    && !entry.getKey().equals(
                            clicker.getUniqueId())) {

                clicker.sendMessage(prefix()
                        + color("&cThis companion belongs to someone else."));

                return;
            }

            if (getConfig().getBoolean(
                    "settings.interaction.enabled", true)) {

                talk(clicker);
            }

            return;
        }
    }

    // --------------------------------------------------
    // DIALOGUE
    // --------------------------------------------------

    private void talk(Player player) {
        UUID owner = player.getUniqueId();

        NPC npc = getCompanion(owner);

        if (npc == null || !npc.isSpawned()) {
            player.sendMessage(prefix()
                    + color("&cYou don't have a spawned companion!"));
            return;
        }

        long now = System.currentTimeMillis();

        long cooldown = Math.max(
                0L,
                getConfig().getLong(
                        "settings.interaction.dialogue-cooldown",
                        3L)) * 1000L;

        long last = talkCooldowns.getOrDefault(
                owner, 0L);

        if (now - last < cooldown) {
            return;
        }

        talkCooldowns.put(owner, now);

        String name = companionNames.getOrDefault(
                owner, "luna");

        List<String> lines = getConfig().getStringList(
                characterPath(name) + "dialogue");

        String line;

        if (lines.isEmpty()) {
            line = "&dLet's go on an adventure!";
        } else {
            line = lines.get(
                    ThreadLocalRandom.current()
                            .nextInt(lines.size()));
        }

        player.sendMessage(
                characterDisplayName(name)
                        + color(" &8» &r" + line));

        if (getConfig().getBoolean(
                "settings.interaction.particles-on-talk", true)
                && getConfig().getBoolean(
                        "settings.particles.enabled", true)) {

            Entity entity = npc.getEntity();

            if (entity != null) {
                Particle particle =
                        configuredParticle(name);

                entity.getWorld().spawnParticle(
                        particle,
                        entity.getLocation().clone().add(0, 2, 0),
                        Math.max(
                                0,
                                getConfig().getInt(
                                        "settings.particles.amount",
                                        3)),
                        0.3,
                        0.3,
                        0.3,
                        0.01);
            }
        }
    }

    private Particle configuredParticle(String name) {
        String value = getConfig().getString(
                characterPath(name) + "particle",
                "HEART");

        if ("WITCH".equalsIgnoreCase(value)) {
            value = "SPELL_WITCH";
        }

        try {
            return Particle.valueOf(
                    value.toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException
                 | NullPointerException ex) {

            getLogger().warning(
                    "Invalid particle for "
                            + name
                            + ": "
                            + value
                            + ". Using HEART.");

            return Particle.HEART;
        }
    }

    // --------------------------------------------------
    // REMOVE
    // --------------------------------------------------

    private void removeCompanion(Player player) {
        boolean had = companions.containsKey(
                player.getUniqueId());

        removeCompanionSilently(player);
        saveCompanions();

        player.sendMessage(prefix()
                + (had
                ? color("&eYour companion was removed.")
                : color("&cYou don't have a companion!")));
    }

    private void removeCompanionSilently(Player player) {
        UUID owner = player.getUniqueId();

        NPC npc = getCompanion(owner);

        companions.remove(owner);
        companionNames.remove(owner);
        following.remove(owner);
        talkCooldowns.remove(owner);

        if (npc != null) {
            npc.destroy();
        }
    }

    // --------------------------------------------------
    // UTILITIES
    // --------------------------------------------------

    private NPC getCompanion(UUID owner) {
        Integer id = companions.get(owner);

        if (id == null) {
            return null;
        }

        return CitizensAPI.getNPCRegistry()
                .getById(id);
    }

    private boolean hasCompanion(Player player) {
        NPC npc = getCompanion(
                player.getUniqueId());

        return npc != null && npc.isSpawned();
    }

    private void sendHelp(Player player) {
        player.sendMessage(
                color("&d&lCompanionGirls &8» &7Commands"));

        player.sendMessage(color("&d/cm help &7- Show commands"));
        player.sendMessage(color("&d/cm spawn <name> &7- Summon a companion"));
        player.sendMessage(color("&d/cm list &7- List available companions"));
        player.sendMessage(color("&d/cm follow &7- Make your companion follow"));
        player.sendMessage(color("&d/cm stay &7- Make your companion stay"));
        player.sendMessage(color("&d/cm talk &7- Talk to your companion"));
        player.sendMessage(color("&d/cm remove &7- Remove your companion"));
        player.sendMessage(color("&8More companion controls and tasks are being added."));
    }

    // --------------------------------------------------
    // TAB COMPLETION
    // --------------------------------------------------

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args) {

        if (args.length == 1) {
            return filter(
                    List.of(
                            "help",
                            "spawn",
                            "follow",
                            "stay",
                            "talk",
                            "remove",
                            "list"),
                    args[0]);
        }

        if (args.length == 2
                && args[0].equalsIgnoreCase("spawn")) {

            List<String> enabled = new ArrayList<>();

            for (String name : CHARACTERS) {
                if (characterEnabled(name)) {
                    enabled.add(capitalize(name));
                }
            }

            return filter(enabled, args[1]);
        }

        return Collections.emptyList();
    }

    private List<String> filter(
            List<String> options,
            String input) {

        List<String> result = new ArrayList<>();

        String prefix = input.toLowerCase(
                Locale.ROOT);

        for (String option : options) {
            if (option.toLowerCase(
                    Locale.ROOT).startsWith(prefix)) {

                result.add(option);
            }
        }

        return result;
    }
        }
