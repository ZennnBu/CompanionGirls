
package me.aimvortex.companiongirls;

import net.citizensnpcs.api.CitizensAPI;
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

public final class CompanionGirlsPlugin extends JavaPlugin
        implements CommandExecutor, TabCompleter {

    private final Map<UUID, Integer> companions = new HashMap<>();
    private final Map<UUID, String> companionNames = new HashMap<>();
    private final Map<UUID, Boolean> following = new HashMap<>();

    private BukkitTask followTask;

    private static final List<String> CHARACTERS = List.of(
            "luna",
            "yuki",
            "sakura",
            "kira",
            "miyu"
    );

    private static final String PREFIX =
            ChatColor.LIGHT_PURPLE + "" +
            ChatColor.BOLD + "CompanionGirls " +
            ChatColor.DARK_GRAY + "» " +
            ChatColor.RESET;

    @Override
    public void onEnable() {

        if (Bukkit.getPluginManager().getPlugin("Citizens") == null
                || !Bukkit.getPluginManager()
                .isPluginEnabled("Citizens")
                || !CitizensAPI.hasImplementation()) {

            getLogger().severe(
                    "Citizens is missing or not enabled!"
            );

            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        if (getCommand("companion") == null) {
            getLogger().severe(
                    "Command 'companion' is missing from plugin.yml!"
            );

            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        setupConfig();
        loadCompanions();

        getCommand("companion").setExecutor(this);
        getCommand("companion").setTabCompleter(this);

        startFollowTask();

        getLogger().info(
                "CompanionGirls enabled with Citizens Player NPCs!"
        );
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

        getLogger().info("CompanionGirls disabled!");
    }

    private void setupConfig() {

        getConfig().addDefault(
                "characters.luna.skin", "Notch"
        );

        getConfig().addDefault(
                "characters.yuki.skin", "jeb_"
        );

        getConfig().addDefault(
                "characters.sakura.skin", "Alex"
        );

        getConfig().addDefault(
                "characters.kira.skin", "Steve"
        );

        getConfig().addDefault(
                "characters.miyu.skin", "Dinnerbone"
        );

        getConfig().options().copyDefaults(true);
        saveConfig();
    }

    private void loadCompanions() {

        if (!getConfig().isConfigurationSection("owners")) {
            return;
        }

        for (String key :
                getConfig().getConfigurationSection("owners")
                        .getKeys(false)) {

            try {

                UUID playerUUID = UUID.fromString(key);

                int npcId = getConfig().getInt(
                        "owners." + key + ".npcId"
                );

                String name = getConfig().getString(
                        "owners." + key + ".character",
                        "luna"
                );

                NPC npc = CitizensAPI.getNPCRegistry()
                        .getById(npcId);

                if (npc == null) {
                    getLogger().warning(
                            "Companion NPC ID " + npcId +
                            " was not found for " + key
                    );
                    continue;
                }

                companions.put(playerUUID, npcId);
                companionNames.put(playerUUID, name);

                following.put(
                        playerUUID,
                        getConfig().getBoolean(
                                "owners." + key + ".following",
                                true
                        )
                );

            } catch (IllegalArgumentException exception) {

                getLogger().warning(
                        "Invalid companion owner UUID: " + key
                );
            }
        }
    }

    private void saveCompanions() {

        getConfig().set("owners", null);

        for (UUID playerUUID : companions.keySet()) {

            String path = "owners." + playerUUID;

            getConfig().set(
                    path + ".npcId",
                    companions.get(playerUUID)
            );

            getConfig().set(
                    path + ".character",
                    companionNames.getOrDefault(
                            playerUUID,
                            "luna"
                    )
            );

            getConfig().set(
                    path + ".following",
                    following.getOrDefault(
                            playerUUID,
                            true
                    )
            );
        }

        saveConfig();
    }

    private void startFollowTask() {

        followTask = Bukkit.getScheduler().runTaskTimer(
                this,
                () -> {

                    for (UUID playerUUID :
                            new ArrayList<>(companions.keySet())) {

                        Player player =
                                Bukkit.getPlayer(playerUUID);

                        if (player == null || !player.isOnline()) {
                            continue;
                        }

                        if (!following.getOrDefault(
                                playerUUID, false)) {
                            continue;
                        }

                        NPC npc = getCompanion(playerUUID);

                        if (npc == null || !npc.isSpawned()) {
                            continue;
                        }

                        Entity entity = npc.getEntity();

                        if (entity == null || !entity.isValid()) {
                            continue;
                        }

                        if (!entity.getWorld().equals(
                                player.getWorld())) {

                            entity.teleport(
                                    player.getLocation()
                            );

                            npc.getNavigator().cancelNavigation();
                            continue;
                        }

                        double distance =
                                entity.getLocation()
                                        .distanceSquared(
                                                player.getLocation()
                                        );

                        if (distance > 144) {

                            Location target =
                                    player.getLocation().clone();

                            target.add(1, 0, 1);

                            entity.teleport(target);

                            npc.getNavigator().cancelNavigation();

                            continue;
                        }

                        if (distance > 4) {

                            if (!npc.getNavigator()
                                    .isNavigating()) {

                                npc.getNavigator().setTarget(
                                        player,
                                        false
                                );
                            }

                        } else {

                            if (npc.getNavigator()
                                    .isNavigating()) {

                                npc.getNavigator()
                                        .cancelNavigation();
                            }
                        }
                    }

                },
                20L,
                10L
        );
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args) {

        if (!(sender instanceof Player player)) {

            sender.sendMessage(
                    "This command can only be used by a player."
            );

            return true;
        }

        if (args.length == 0) {
            sendHelp(player);
            return true;
        }

        String subcommand =
                args[0].toLowerCase(Locale.ROOT);

        switch (subcommand) {

            case "spawn" -> {

                if (args.length < 2) {

                    player.sendMessage(
                            PREFIX + ChatColor.RED +
                            "Usage: /companion spawn <name>"
                    );

                    return true;
                }

                spawnCompanion(player, args[1]);
            }

            case "follow" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX + ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        true
                );

                player.sendMessage(
                        PREFIX + ChatColor.GREEN +
                        "Your companion is following you!"
                );
            }

            case "stay" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX + ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        false
                );

                NPC npc = getCompanion(
                        player.getUniqueId()
                );

                if (npc != null) {
                    npc.getNavigator().cancelNavigation();
                }

                player.sendMessage(
                        PREFIX + ChatColor.AQUA +
                        "Your companion will stay here."
                );
            }

            case "talk" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX + ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                talk(player);
            }

            case "remove" -> removeCompanion(player);

            case "list" -> {

                player.sendMessage(
                        PREFIX + ChatColor.WHITE +
                        "Available companions:"
                );

                player.sendMessage(
                        ChatColor.LIGHT_PURPLE +
                        "Luna, Yuki, Sakura, Kira, Miyu"
                );
            }

            default -> sendHelp(player);
        }

        saveCompanions();

        return true;
    }

    private void spawnCompanion(
            Player player,
            String characterName) {

        String name =
                characterName.toLowerCase(Locale.ROOT);

        if (!CHARACTERS.contains(name)) {

            player.sendMessage(
                    PREFIX + ChatColor.RED +
                    "Unknown character!"
            );

            player.sendMessage(
                    PREFIX + ChatColor.GRAY +
                    "Available: Luna, Yuki, Sakura, Kira, Miyu"
            );

            return;
        }

        removeCompanionSilently(player);

        String skinName = getConfig().getString(
                "characters." + name + ".skin",
                "Notch"
        );

        if (skinName == null || skinName.isBlank()) {
            skinName = "Notch";
        }

        String displayName =
                getCharacterColor(name).toString() +
                ChatColor.BOLD +
                capitalize(name);

        NPC npc = CitizensAPI.getNPCRegistry()
                .createNPC(
                        EntityType.PLAYER,
                        displayName
                );

        npc.setProtected(true);
        npc.setUseMinecraftAI(false);

        SkinTrait skinTrait =
                npc.getOrAddTrait(SkinTrait.class);

        skinTrait.setFetchDefaultSkin(false);
        skinTrait.setSkinName(skinName, true);

        boolean spawned = npc.spawn(
                player.getLocation()
        );

        if (!spawned) {

            npc.destroy();

            player.sendMessage(
                    PREFIX + ChatColor.RED +
                    "Couldn't spawn your companion here!"
            );

            return;
        }

        Entity entity = npc.getEntity();

        if (entity instanceof Player npcPlayer) {
            equipCharacter(npcPlayer, name);
        }

        companions.put(
                player.getUniqueId(),
                npc.getId()
        );

        companionNames.put(
                player.getUniqueId(),
                name
        );

        following.put(
                player.getUniqueId(),
                true
        );

        saveCompanions();

        player.sendMessage(
                PREFIX + ChatColor.GREEN +
                "You summoned " +
                getCharacterColor(name) +
                capitalize(name) +
                ChatColor.GREEN + "!"
        );

        player.sendMessage(
                PREFIX + ChatColor.GRAY +
                "Skin: " + ChatColor.AQUA +
                skinName
        );

        player.sendMessage(
                PREFIX + ChatColor.GRAY +
                "Use /companion talk to interact."
        );
    }

    private void equipCharacter(
            Player npcPlayer,
            String name) {

        Color color = getArmorColor(name);

        npcPlayer.getInventory().setHelmet(
                createLeatherArmor(
                        Material.LEATHER_HELMET,
                        color
                )
        );

        npcPlayer.getInventory().setChestplate(
                createLeatherArmor(
                        Material.LEATHER_CHESTPLATE,
                        color
                )
        );

        npcPlayer.getInventory().setLeggings(
                createLeatherArmor(
                        Material.LEATHER_LEGGINGS,
                        color
                )
        );

        npcPlayer.getInventory().setBoots(
                createLeatherArmor(
                        Material.LEATHER_BOOTS,
                        color
                )
        );
    }

    private ItemStack createLeatherArmor(
            Material material,
            Color color) {

        ItemStack item = new ItemStack(material);

        LeatherArmorMeta meta =
                (LeatherArmorMeta) item.getItemMeta();

        if (meta != null) {
            meta.setColor(color);
            item.setItemMeta(meta);
        }

        return item;
    }

    private Color getArmorColor(String name) {

        return switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" ->
                    Color.fromRGB(170, 0, 255);

            case "yuki" ->
                    Color.fromRGB(85, 220, 255);

            case "sakura" ->
                    Color.fromRGB(255, 105, 180);

            case "kira" ->
                    Color.fromRGB(255, 215, 0);

            default ->
                    Color.fromRGB(180, 100, 255);
        };
    }

    private void talk(Player player) {

        UUID playerUUID = player.getUniqueId();

        NPC npc = getCompanion(playerUUID);

        if (npc == null || !npc.isSpawned()) {
            return;
        }

        String name = companionNames.getOrDefault(
                playerUUID,
                "luna"
        );

        String dialogue = getDialogue(name);

        player.sendMessage(
                getCharacterColor(name).toString() +
                ChatColor.BOLD +
                capitalize(name) +
                ChatColor.WHITE +
                " » " +
                ChatColor.LIGHT_PURPLE +
                dialogue
        );

        Entity entity = npc.getEntity();

        if (entity != null) {

            entity.getWorld().spawnParticle(
                    Particle.HEART,
                    entity.getLocation().add(0, 2, 0),
                    3,
                    0.3,
                    0.3,
                    0.3,
                    0.01
            );
        }
    }

    private String getDialogue(String name) {

        return switch (name) {

            case "luna" ->
                    "The moon looks beautiful tonight!";

            case "yuki" ->
                    "Stay warm! It's cold here.";

            case "sakura" ->
                    "Let's explore this world together!";

            case "kira" ->
                    "I'll protect our adventure!";

            case "miyu" ->
                    "I'm happy to be here with you!";

            default ->
                    "Let's go on an adventure!";
        };
    }

    private void removeCompanion(Player player) {

        boolean existed =
                companions.containsKey(
                        player.getUniqueId()
                );

        removeCompanionSilently(player);

        saveCompanions();

        if (existed) {

            player.sendMessage(
                    PREFIX + ChatColor.YELLOW +
                    "Your companion was removed."
            );

        } else {

            player.sendMessage(
                    PREFIX + ChatColor.RED +
                    "You don't have a companion!"
            );
        }
    }

    private void removeCompanionSilently(Player player) {

        UUID playerUUID = player.getUniqueId();

        NPC npc = getCompanion(playerUUID);

        companions.remove(playerUUID);
        companionNames.remove(playerUUID);
        following.remove(playerUUID);

        if (npc != null) {
            npc.destroy();
        }
    }

    private NPC getCompanion(UUID playerUUID) {

        Integer npcId = companions.get(playerUUID);

        if (npcId == null) {
            return null;
        }

        return CitizensAPI.getNPCRegistry()
                .getById(npcId);
    }

    private boolean hasCompanion(Player player) {

        NPC npc = getCompanion(
                player.getUniqueId()
        );

        return npc != null && npc.isSpawned();
    }

    private String capitalize(String text) {

        if (text == null || text.isEmpty()) {
            return text;
        }

        return text.substring(0, 1).toUpperCase(
                Locale.ROOT
        ) + text.substring(1);
    }

    private ChatColor getCharacterColor(String name) {

        return switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" ->
                    ChatColor.LIGHT_PURPLE;

            case "yuki" ->
                    ChatColor.AQUA;

            case "sakura" ->
                    ChatColor.RED;

            case "kira" ->
                    ChatColor.GOLD;

            default ->
                    ChatColor.DARK_PURPLE;
        };
    }

    private void sendHelp(Player player) {

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d&lCompanionGirls &8» &7Commands"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion spawn <name>"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion follow"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion stay"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion talk"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion remove"
                )
        );

        player.sendMessage(
                ChatColor.translateAlternateColorCodes(
                        '&',
                        "&d/companion list"
                )
        );
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender,
            Command command,
            String alias,
            String[] args) {

        if (args.length == 1) {

            return filter(
                    List.of(
                            "spawn",
                            "follow",
                            "stay",
                            "talk",
                            "remove",
                            "list"
                    ),
                    args[0]
            );
        }

        if (args.length == 2 &&
                args[0].equalsIgnoreCase("spawn")) {

            return filter(
                    List.of(
                            "Luna",
                            "Yuki",
                            "Sakura",
                            "Kira",
                            "Miyu"
                    ),
                    args[1]
            );
        }

        return Collections.emptyList();
    }

    private List<String> filter(
            List<String> options,
            String input) {

        List<String> results = new ArrayList<>();

        for (String option : options) {

            if (option.toLowerCase(Locale.ROOT)
                    .startsWith(
                            input.toLowerCase(Locale.ROOT)
                    )) {

                results.add(option);
            }
        }

        return results;
    }
}
