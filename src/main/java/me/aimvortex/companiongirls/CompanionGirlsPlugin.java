
package me.aimvortex.companiongirls;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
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
import java.util.Objects;
import java.util.UUID;

public class CompanionGirlsPlugin extends JavaPlugin
        implements CommandExecutor, TabCompleter {

    private final Map<UUID, UUID> companions = new HashMap<>();
    private final Map<UUID, Boolean> following = new HashMap<>();

    private BukkitTask followTask;

    private final String PREFIX =
            ChatColor.translateAlternateColorCodes(
                    '&',
                    "&d&lCompanionGirls &8» &r"
            );

    @Override
    public void onEnable() {

        Objects.requireNonNull(
                getCommand("companion")
        ).setExecutor(this);

        Objects.requireNonNull(
                getCommand("companion")
        ).setTabCompleter(this);

        startFollowTask();

        getLogger().info("CompanionGirls enabled!");
    }

    @Override
    public void onDisable() {

        if (followTask != null) {
            followTask.cancel();
        }

        for (UUID entityUUID : companions.values()) {

            Entity entity = Bukkit.getEntity(entityUUID);

            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }

        companions.clear();
        following.clear();

        getLogger().info("CompanionGirls disabled!");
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

                        UUID entityUUID =
                                companions.get(playerUUID);

                        if (entityUUID == null) {
                            continue;
                        }

                        Entity entity =
                                Bukkit.getEntity(entityUUID);

                        if (!(entity instanceof Villager villager)) {
                            continue;
                        }

                        if (!villager.isValid()) {
                            continue;
                        }

                        if (!villager.getWorld().equals(
                                player.getWorld())) {

                            villager.teleport(
                                    player.getLocation()
                            );

                            continue;
                        }

                        double distance =
                                villager.getLocation()
                                        .distanceSquared(
                                                player.getLocation()
                                        );

                        if (distance > 16) {

                            Location target =
                                    player.getLocation()
                                            .clone()
                                            .add(0, 0, 2);

                            target.setYaw(
                                    player.getLocation().getYaw()
                            );

                            villager.teleport(target);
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
                    "Only players can use this command."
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
                            PREFIX +
                            ChatColor.RED +
                            "Usage: /companion spawn <name>"
                    );

                    return true;
                }

                spawnCompanion(player, args[1]);
            }

            case "follow" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        true
                );

                player.sendMessage(
                        PREFIX +
                        ChatColor.LIGHT_PURPLE +
                        "Your companion is now following you!"
                );
            }

            case "stay" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        false
                );

                player.sendMessage(
                        PREFIX +
                        ChatColor.AQUA +
                        "Your companion will stay here."
                );
            }

            case "talk" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                talk(player);
            }

            case "remove" -> removeCompanion(player);

            case "list" -> {

                player.sendMessage(
                        PREFIX +
                        ChatColor.WHITE +
                        "Available companions:"
                );

                player.sendMessage(
                        ChatColor.LIGHT_PURPLE +
                        "Luna, Yuki, Sakura, Kira, Miyu"
                );
            }

            default -> sendHelp(player);
        }

        return true;
    }

    private void spawnCompanion(
            Player player,
            String characterName) {

        String name =
                characterName.toLowerCase(Locale.ROOT);

        if (!List.of(
                "luna",
                "yuki",
                "sakura",
                "kira",
                "miyu"
        ).contains(name)) {

            player.sendMessage(
                    PREFIX +
                    ChatColor.RED +
                    "Unknown character!"
            );

            player.sendMessage(
                    PREFIX +
                    ChatColor.GRAY +
                    "Use: Luna, Yuki, Sakura, Kira, Miyu"
            );

            return;
        }

        removeCompanion(player);

        World world = player.getWorld();

        Location location =
                player.getLocation().clone();

        Villager villager =
                world.spawn(location, Villager.class);

        villager.setAI(true);
        villager.setInvulnerable(true);
        villager.setCollidable(false);
        villager.setCanPickupItems(false);

        villager.setProfession(
                Villager.Profession.NONE
        );

        villager.setCustomNameVisible(true);

        villager.setCustomName(
                getCharacterColor(name).toString() +
                ChatColor.BOLD +
                capitalize(name)
        );

        villager.setPersistent(true);

        equipCharacter(villager, name);

        companions.put(
                player.getUniqueId(),
                villager.getUniqueId()
        );

        following.put(
                player.getUniqueId(),
                true
        );

        player.sendMessage(
                PREFIX +
                ChatColor.GREEN +
                "You summoned " +
                getCharacterColor(name) +
                capitalize(name) +
                ChatColor.GREEN +
                "!"
        );

        player.sendMessage(
                PREFIX +
                ChatColor.GRAY +
                "Use /companion talk to interact."
        );
    }

    private void equipCharacter(
            Villager villager,
            String name) {

        Color color;

        switch (name) {

            case "luna" ->
                    color = Color.fromRGB(170, 0, 255);

            case "yuki" ->
                    color = Color.fromRGB(85, 220, 255);

            case "sakura" ->
                    color = Color.fromRGB(255, 105, 180);

            case "kira" ->
                    color = Color.fromRGB(255, 215, 0);

            default ->
                    color = Color.fromRGB(180, 100, 255);
        }

        ItemStack helmet =
                createLeatherArmor(
                        Material.LEATHER_HELMET,
                        color
                );

        ItemStack chestplate =
                createLeatherArmor(
                        Material.LEATHER_CHESTPLATE,
                        color
                );

        ItemStack leggings =
                createLeatherArmor(
                        Material.LEATHER_LEGGINGS,
                        color
                );

        ItemStack boots =
                createLeatherArmor(
                        Material.LEATHER_BOOTS,
                        color
                );

        villager.getEquipment().setHelmet(helmet);
        villager.getEquipment().setChestplate(chestplate);
        villager.getEquipment().setLeggings(leggings);
        villager.getEquipment().setBoots(boots);

        villager.getEquipment().setHelmetDropChance(0);
        villager.getEquipment().setChestplateDropChance(0);
        villager.getEquipment().setLeggingsDropChance(0);
        villager.getEquipment().setBootsDropChance(0);
    }

    private ItemStack createLeatherArmor(
            Material material,
            Color color) {

        ItemStack item = new ItemStack(material);

        LeatherArmorMeta meta =
                (LeatherArmorMeta) item.getItemMeta();

        meta.setColor(color);

        item.setItemMeta(meta);

        return item;
    }

    private void talk(Player player) {

        UUID entityUUID =
                companions.get(player.getUniqueId());

        if (entityUUID == null) {
            return;
        }

        Entity entity =
                Bukkit.getEntity(entityUUID);

        if (!(entity instanceof Villager villager)) {
            return;
        }

        String customName =
                villager.getCustomName();

        if (customName == null) {
            return;
        }

        String name =
                ChatColor.stripColor(customName);

        if (name == null) {
            name = "Companion";
        }

        String dialogue;

        switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" ->
                    dialogue =
                            "The moon looks beautiful tonight!";

            case "yuki" ->
                    dialogue =
                            "Stay warm! It's cold here.";

            case "sakura" ->
                    dialogue =
                            "Let's explore this world together!";

            case "kira" ->
                    dialogue =
                            "I'll protect our adventure!";

            default ->
                    dialogue =
                            "I'm happy to be here with you!";
        }

        player.sendMessage(
                getCharacterColor(
                        name.toLowerCase(Locale.ROOT)
                ).toString() +
                ChatColor.BOLD +
                name +
                ChatColor.WHITE +
                " » " +
                ChatColor.LIGHT_PURPLE +
                dialogue
        );

        villager.getWorld().spawnParticle(
                Particle.HEART,
                villager.getLocation().add(0, 2, 0),
                3,
                0.3,
                0.3,
                0.3,
                0.01
        );
    }

    private void removeCompanion(Player player) {

        UUID playerUUID =
                player.getUniqueId();

        UUID entityUUID =
                companions.remove(playerUUID);

        following.remove(playerUUID);

        if (entityUUID != null) {

            Entity entity =
                    Bukkit.getEntity(entityUUID);

            if (entity != null) {
                entity.remove();
            }

            player.sendMessage(
                    PREFIX +
                    ChatColor.YELLOW +
                    "Your companion was removed."
            );
        }
    }

    private boolean hasCompanion(Player player) {

        UUID entityUUID =
                companions.get(player.getUniqueId());

        if (entityUUID == null) {
            return false;
        }

        Entity entity =
                Bukkit.getEntity(entityUUID);

        return entity != null && entity.isValid();
    }

    private String capitalize(String text) {

        return text.substring(0, 1).toUpperCase(
                Locale.ROOT
        ) +
                text.substring(1);
    }

    private ChatColor getCharacterColor(String name) {

        return switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" -> ChatColor.LIGHT_PURPLE;

            case "yuki" -> ChatColor.AQUA;

            case "sakura" -> ChatColor.RED;

            case "kira" -> ChatColor.GOLD;

            default -> ChatColor.DARK_PURPLE;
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

        List<String> results =
                new ArrayList<>();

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

package me.aimvortex.companiongirls;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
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
import java.util.Objects;
import java.util.UUID;

public class CompanionGirlsPlugin extends JavaPlugin
        implements CommandExecutor, TabCompleter {

    private final Map<UUID, UUID> companions = new HashMap<>();
    private final Map<UUID, Boolean> following = new HashMap<>();

    private BukkitTask followTask;

    private final String PREFIX =
            ChatColor.translateAlternateColorCodes(
                    '&',
                    "&d&lCompanionGirls &8» &r"
            );

    @Override
    public void onEnable() {

        Objects.requireNonNull(
                getCommand("companion")
        ).setExecutor(this);

        Objects.requireNonNull(
                getCommand("companion")
        ).setTabCompleter(this);

        startFollowTask();

        getLogger().info("CompanionGirls enabled!");
    }

    @Override
    public void onDisable() {

        if (followTask != null) {
            followTask.cancel();
        }

        for (UUID entityUUID : companions.values()) {

            Entity entity = Bukkit.getEntity(entityUUID);

            if (entity != null && entity.isValid()) {
                entity.remove();
            }
        }

        companions.clear();
        following.clear();

        getLogger().info("CompanionGirls disabled!");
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

                        UUID entityUUID =
                                companions.get(playerUUID);

                        if (entityUUID == null) {
                            continue;
                        }

                        Entity entity =
                                Bukkit.getEntity(entityUUID);

                        if (!(entity instanceof Villager villager)) {
                            continue;
                        }

                        if (!villager.isValid()) {
                            continue;
                        }

                        if (!villager.getWorld().equals(
                                player.getWorld())) {

                            villager.teleport(
                                    player.getLocation()
                            );

                            continue;
                        }

                        double distance =
                                villager.getLocation()
                                        .distanceSquared(
                                                player.getLocation()
                                        );

                        if (distance > 16) {

                            Location target =
                                    player.getLocation()
                                            .clone()
                                            .add(0, 0, 2);

                            target.setYaw(
                                    player.getLocation().getYaw()
                            );

                            villager.teleport(target);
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
                    "Only players can use this command."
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
                            PREFIX +
                            ChatColor.RED +
                            "Usage: /companion spawn <name>"
                    );

                    return true;
                }

                spawnCompanion(player, args[1]);
            }

            case "follow" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        true
                );

                player.sendMessage(
                        PREFIX +
                        ChatColor.LIGHT_PURPLE +
                        "Your companion is now following you!"
                );
            }

            case "stay" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                following.put(
                        player.getUniqueId(),
                        false
                );

                player.sendMessage(
                        PREFIX +
                        ChatColor.AQUA +
                        "Your companion will stay here."
                );
            }

            case "talk" -> {

                if (!hasCompanion(player)) {

                    player.sendMessage(
                            PREFIX +
                            ChatColor.RED +
                            "You don't have a companion!"
                    );

                    return true;
                }

                talk(player);
            }

            case "remove" -> removeCompanion(player);

            case "list" -> {

                player.sendMessage(
                        PREFIX +
                        ChatColor.WHITE +
                        "Available companions:"
                );

                player.sendMessage(
                        ChatColor.LIGHT_PURPLE +
                        "Luna, Yuki, Sakura, Kira, Miyu"
                );
            }

            default -> sendHelp(player);
        }

        return true;
    }

    private void spawnCompanion(
            Player player,
            String characterName) {

        String name =
                characterName.toLowerCase(Locale.ROOT);

        if (!List.of(
                "luna",
                "yuki",
                "sakura",
                "kira",
                "miyu"
        ).contains(name)) {

            player.sendMessage(
                    PREFIX +
                    ChatColor.RED +
                    "Unknown character!"
            );

            player.sendMessage(
                    PREFIX +
                    ChatColor.GRAY +
                    "Use: Luna, Yuki, Sakura, Kira, Miyu"
            );

            return;
        }

        removeCompanion(player);

        World world = player.getWorld();

        Location location =
                player.getLocation().clone();

        Villager villager =
                world.spawn(location, Villager.class);

        villager.setAI(true);
        villager.setInvulnerable(true);
        villager.setCollidable(false);
        villager.setCanPickupItems(false);

        villager.setProfession(
                Villager.Profession.NONE
        );

        villager.setCustomNameVisible(true);

        villager.setCustomName(
                getCharacterColor(name).toString() +
                ChatColor.BOLD +
                capitalize(name)
        );

        villager.setPersistent(true);

        equipCharacter(villager, name);

        companions.put(
                player.getUniqueId(),
                villager.getUniqueId()
        );

        following.put(
                player.getUniqueId(),
                true
        );

        player.sendMessage(
                PREFIX +
                ChatColor.GREEN +
                "You summoned " +
                getCharacterColor(name) +
                capitalize(name) +
                ChatColor.GREEN +
                "!"
        );

        player.sendMessage(
                PREFIX +
                ChatColor.GRAY +
                "Use /companion talk to interact."
        );
    }

    private void equipCharacter(
            Villager villager,
            String name) {

        Color color;

        switch (name) {

            case "luna" ->
                    color = Color.fromRGB(170, 0, 255);

            case "yuki" ->
                    color = Color.fromRGB(85, 220, 255);

            case "sakura" ->
                    color = Color.fromRGB(255, 105, 180);

            case "kira" ->
                    color = Color.fromRGB(255, 215, 0);

            default ->
                    color = Color.fromRGB(180, 100, 255);
        }

        ItemStack helmet =
                createLeatherArmor(
                        Material.LEATHER_HELMET,
                        color
                );

        ItemStack chestplate =
                createLeatherArmor(
                        Material.LEATHER_CHESTPLATE,
                        color
                );

        ItemStack leggings =
                createLeatherArmor(
                        Material.LEATHER_LEGGINGS,
                        color
                );

        ItemStack boots =
                createLeatherArmor(
                        Material.LEATHER_BOOTS,
                        color
                );

        villager.getEquipment().setHelmet(helmet);
        villager.getEquipment().setChestplate(chestplate);
        villager.getEquipment().setLeggings(leggings);
        villager.getEquipment().setBoots(boots);

        villager.getEquipment().setHelmetDropChance(0);
        villager.getEquipment().setChestplateDropChance(0);
        villager.getEquipment().setLeggingsDropChance(0);
        villager.getEquipment().setBootsDropChance(0);
    }

    private ItemStack createLeatherArmor(
            Material material,
            Color color) {

        ItemStack item = new ItemStack(material);

        LeatherArmorMeta meta =
                (LeatherArmorMeta) item.getItemMeta();

        meta.setColor(color);

        item.setItemMeta(meta);

        return item;
    }

    private void talk(Player player) {

        UUID entityUUID =
                companions.get(player.getUniqueId());

        if (entityUUID == null) {
            return;
        }

        Entity entity =
                Bukkit.getEntity(entityUUID);

        if (!(entity instanceof Villager villager)) {
            return;
        }

        String customName =
                villager.getCustomName();

        if (customName == null) {
            return;
        }

        String name =
                ChatColor.stripColor(customName);

        if (name == null) {
            name = "Companion";
        }

        String dialogue;

        switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" ->
                    dialogue =
                            "The moon looks beautiful tonight!";

            case "yuki" ->
                    dialogue =
                            "Stay warm! It's cold here.";

            case "sakura" ->
                    dialogue =
                            "Let's explore this world together!";

            case "kira" ->
                    dialogue =
                            "I'll protect our adventure!";

            default ->
                    dialogue =
                            "I'm happy to be here with you!";
        }

        player.sendMessage(
                getCharacterColor(
                        name.toLowerCase(Locale.ROOT)
                ).toString() +
                ChatColor.BOLD +
                name +
                ChatColor.WHITE +
                " » " +
                ChatColor.LIGHT_PURPLE +
                dialogue
        );

        villager.getWorld().spawnParticle(
                Particle.HEART,
                villager.getLocation().add(0, 2, 0),
                3,
                0.3,
                0.3,
                0.3,
                0.01
        );
    }

    private void removeCompanion(Player player) {

        UUID playerUUID =
                player.getUniqueId();

        UUID entityUUID =
                companions.remove(playerUUID);

        following.remove(playerUUID);

        if (entityUUID != null) {

            Entity entity =
                    Bukkit.getEntity(entityUUID);

            if (entity != null) {
                entity.remove();
            }

            player.sendMessage(
                    PREFIX +
                    ChatColor.YELLOW +
                    "Your companion was removed."
            );
        }
    }

    private boolean hasCompanion(Player player) {

        UUID entityUUID =
                companions.get(player.getUniqueId());

        if (entityUUID == null) {
            return false;
        }

        Entity entity =
                Bukkit.getEntity(entityUUID);

        return entity != null && entity.isValid();
    }

    private String capitalize(String text) {

        return text.substring(0, 1).toUpperCase(
                Locale.ROOT
        ) +
                text.substring(1);
    }

    private ChatColor getCharacterColor(String name) {

        return switch (name.toLowerCase(Locale.ROOT)) {

            case "luna" -> ChatColor.LIGHT_PURPLE;

            case "yuki" -> ChatColor.AQUA;

            case "sakura" -> ChatColor.RED;

            case "kira" -> ChatColor.GOLD;

            default -> ChatColor.DARK_PURPLE;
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

        List<String> results =
                new ArrayList<>();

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
