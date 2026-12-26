package ru.thor;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Set;
import java.util.UUID;

public class ThorPlugin extends JavaPlugin implements Listener {

    private UUID thorUUID;
    private final HashMap<UUID, Long> cooldowns = new HashMap<>();
    private final String HAMMER_NAME = ChatColor.AQUA + "" + ChatColor.BOLD + "Молот Тора";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        String savedUUID = getConfig().getString("thor-uuid");
        if (savedUUID != null && !savedUUID.isEmpty()) {
            thorUUID = UUID.fromString(savedUUID);
        }
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    private boolean isThor(Player player) {
        return thorUUID != null && thorUUID.equals(player.getUniqueId());
    }

    private boolean isHammer(ItemStack item) {
        if (item == null || item.getType() != Material.DIAMOND_AXE || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        return meta.hasDisplayName() && meta.getDisplayName().equals(HAMMER_NAME);
    }

    public ItemStack createHammer() {
        ItemStack hammer = new ItemStack(Material.DIAMOND_AXE);
        ItemMeta meta = hammer.getItemMeta();
        meta.setDisplayName(HAMMER_NAME);
        meta.setUnbreakable(true);
        meta.addEnchant(Enchantment.DAMAGE_ALL, 100, true);
        meta.addEnchant(Enchantment.FIRE_ASPECT, 10, true);
        meta.addEnchant(Enchantment.LOOT_BONUS_MOBS, 6, true);
        meta.addEnchant(Enchantment.DIG_SPEED, 10, true);
        hammer.setItemMeta(meta);
        return hammer;
    }

    private void applyThorPowers(Player player) {
        if (player.getAttribute(Attribute.GENERIC_MAX_HEALTH) != null) {
            player.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(30.0);
        }
        player.setAllowFlight(true);
        player.setFlySpeed(0.25f); // Стандартная скорость полета 0.1f
    }

    private void removeThorPowers(Player player) {
        if (player.getAttribute(Attribute.GENERIC_MAX_HEALTH) != null) {
            player.getAttribute(Attribute.GENERIC_MAX_HEALTH).setBaseValue(20.0);
        }
        if (player.getHealth() > 20.0) {
            player.setHealth(20.0);
        }
        player.setFlySpeed(0.1f);
        if (player.getGameMode().name().equals("SURVIVAL") || player.getGameMode().name().equals("ADVENTURE")) {
            player.setAllowFlight(false);
            player.setFlying(false);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("setthor")) {
            if (!sender.isOp()) {
                sender.sendMessage(ChatColor.RED + "Только оператор (OP) может назначать Тора.");
                return true;
            }
            if (args.length != 1) {
                sender.sendMessage(ChatColor.RED + "Использование: /setthor <ник>");
                return true;
            }
            Player target = Bukkit.getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "Игрок не в сети.");
                return true;
            }

            if (thorUUID != null) {
                Player oldThor = Bukkit.getPlayer(thorUUID);
                if (oldThor != null) {
                    removeThorPowers(oldThor);
                    oldThor.sendMessage(ChatColor.GRAY + "Вы больше не являетесь Тором.");
                }
            }

            thorUUID = target.getUniqueId();
            getConfig().set("thor-uuid", thorUUID.toString());
            saveConfig();

            applyThorPowers(target);
            target.setHealth(30.0);
            target.getInventory().addItem(createHammer());

            Bukkit.broadcastMessage(ChatColor.GOLD + target.getName() + " теперь достоин! Он стал Тором!");
            return true;
        }

        if (command.getName().equalsIgnoreCase("tweather")) {
            if (!(sender instanceof Player)) return true;
            Player player = (Player) sender;

            if (!isThor(player)) {
                player.sendMessage(ChatColor.RED + "Только Тор может управлять погодой!");
                return true;
            }
            if (args.length != 1) {
                player.sendMessage(ChatColor.YELLOW + "Использование: /tweather <clear|rain|thunder>");
                return true;
            }

            World world = player.getWorld();
            String type = args[0].toLowerCase();
            if (type.equals("clear")) {
                world.setStorm(false);
                world.setThundering(false);
                player.sendMessage(ChatColor.GREEN + "Погода изменена на ясную.");
            } else if (type.equals("rain")) {
                world.setStorm(true);
                world.setThundering(false);
                player.sendMessage(ChatColor.GREEN + "Вызван дождь.");
            } else if (type.equals("thunder")) {
                world.setStorm(true);
                world.setThundering(true);
                player.sendMessage(ChatColor.GREEN + "Вызвана гроза.");
            } else {
                player.sendMessage(ChatColor.RED + "Доступные режимы: clear, rain, thunder.");
            }
            return true;
        }
        return false;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (isThor(player)) {
            applyThorPowers(player);
        } else {
            removeThorPowers(player);
        }
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player)) return;
        Player player = (Player) event.getEntity();
        if (isHammer(event.getItem().getItemStack()) && !isThor(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Player player = (Player) event.getWhoClicked();
        if (!isThor(player)) {
            if (isHammer(event.getCurrentItem()) || isHammer(event.getCursor())) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "Вы недостойны поднять Молот Тора!");
            }
        }
    }

    @EventHandler
    public void onBlockDamage(BlockDamageEvent event) {
        Player player = event.getPlayer();
        if (isThor(player) && isHammer(event.getItemInHand())) {
            Block block = event.getBlock();
            if (block.getType() != Material.BEDROCK && block.getType() != Material.BARRIER) {
                event.setInstaBreak(true);
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            if (isHammer(event.getItem())) {
                if (!isThor(player)) {
                    player.sendMessage(ChatColor.RED + "Вы не можете управлять силой Молота!");
                    return;
                }

                long now = System.currentTimeMillis();
                if (cooldowns.containsKey(player.getUniqueId())) {
                    long timeLeft = (cooldowns.get(player.getUniqueId()) - now) / 1000;
                    if (timeLeft > 0) return;
                }

                Block targetBlock = player.getTargetBlock((Set<Material>) null, 100);
                if (targetBlock != null && targetBlock.getType() != Material.AIR) {
                    player.getWorld().strikeLightning(targetBlock.getLocation());
                    cooldowns.put(player.getUniqueId(), now + 1000); // Перезарядка 1 секунда
                }
            }
        }
    }
}
