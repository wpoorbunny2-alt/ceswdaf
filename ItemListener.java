package com.chesssmp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

public class ItemListener implements Listener {
    private final ChessSMP plugin;

    /** Marker holder for the revive GUI. */
    public static class ReviveHolder implements InventoryHolder {
        @Override public Inventory getInventory() { return null; }
    }

    public ItemListener(ChessSMP plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a == Action.PHYSICAL) return;
        ItemStack item = e.getItem();
        String id = plugin.items().idOf(item);
        if (id == null) return;
        Player p = e.getPlayer();
        boolean right = a == Action.RIGHT_CLICK_AIR || a == Action.RIGHT_CLICK_BLOCK;
        boolean left = a == Action.LEFT_CLICK_AIR || a == Action.LEFT_CLICK_BLOCK;

        switch (id) {
            case ItemManager.BOARD:
                e.setCancelled(true);
                if (right) plugin.abilities().use(p, p.isSneaking() ? 2 : 1);
                else if (left) plugin.abilities().use(p, 3);
                break;

            case ItemManager.REVIVE:
                if (!right) return;
                e.setCancelled(true);
                openReviveGui(p);
                break;

            case ItemManager.REROLL:
                if (!right) return;
                e.setCancelled(true);
                PlayerData d = plugin.data().get(p);
                if (d.piece == null) {
                    p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "You don't have a piece to reroll yet.");
                    return;
                }
                plugin.items().consumeOne(p, ItemManager.REROLL);
                plugin.rollPiece(p, true);
                break;

            case ItemManager.CRYSTAL:
                if (!right) return;
                e.setCancelled(true);
                PlayerData cd = plugin.data().get(p);
                if (cd.energy >= plugin.maxEnergy()) {
                    p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "Your energy is already full.");
                    return;
                }
                plugin.items().consumeOne(p, ItemManager.CRYSTAL);
                plugin.changeEnergy(p, 1);
                break;

            case ItemManager.STAFF:
                if (!right) return;
                e.setCancelled(true);
                fireStaff(p);
                break;

            default:
                break;
        }
    }

    // -------------------------------------------------------------- legendary

    private void fireStaff(Player p) {
        long rem = plugin.abilities().remainingSeconds(p, "staff");
        if (rem > 0) {
            p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "Bishop's Staff recharging: " + rem + "s");
            return;
        }
        plugin.abilities().setCooldown(p, "staff", 8);
        var eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTraceEntities(eye, dir, 25, 0.5,
                en -> en != p && en instanceof LivingEntity);
        double dist = r != null && r.getHitPosition() != null ? r.getHitPosition().distance(eye.toVector()) : 25;
        for (double i = 1; i < dist; i += 0.5)
            p.getWorld().spawnParticle(Particle.END_ROD, eye.clone().add(dir.clone().multiply(i)), 1, 0, 0, 0, 0);
        p.getWorld().playSound(eye, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.6f);
        if (r != null && r.getHitEntity() instanceof LivingEntity) {
            LivingEntity t = (LivingEntity) r.getHitEntity();
            t.damage(7, p);
            t.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 100, 0));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player)) return;
        Player p = (Player) e.getDamager();
        if (!plugin.items().is(p.getInventory().getItemInMainHand(), ItemManager.KINGSLAYER)) return;
        double mult = 1.25;
        if (e.getEntity() instanceof Player) {
            PlayerData td = plugin.data().peek(e.getEntity().getUniqueId());
            if (td != null && td.piece == ChessPiece.KING) mult = 2.0;
        }
        e.setDamage(e.getDamage() * mult);
        if (e.getEntity() instanceof LivingEntity)
            ((LivingEntity) e.getEntity()).addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0));
    }

    // -------------------------------------------------------------- revive GUI

    private void openReviveGui(Player p) {
        Inventory inv = Bukkit.createInventory(new ReviveHolder(), 54,
                ChatColor.DARK_RED + "Revive a Checkmated Player");
        int slot = 0;
        for (Map.Entry<UUID, PlayerData> en : plugin.data().all().entrySet()) {
            if (!en.getValue().checkmated || slot >= 54) continue;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta m = (SkullMeta) head.getItemMeta();
            m.setOwningPlayer(Bukkit.getOfflinePlayer(en.getKey()));
            m.setDisplayName(ChatColor.RED + en.getValue().name);
            m.setLore(Arrays.asList(ChatColor.GRAY + "Click to revive (uses 1 Revive Token)"));
            m.getPersistentDataContainer().set(plugin.items().targetKey(), PersistentDataType.STRING, en.getKey().toString());
            head.setItemMeta(m);
            inv.setItem(slot++, head);
        }
        if (slot == 0) {
            p.sendMessage(ChessSMP.PREFIX + ChatColor.YELLOW + "Nobody is checkmated right now.");
            return;
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof ReviveHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        ItemStack it = e.getCurrentItem();
        if (it == null || !it.hasItemMeta()) return;
        String u = it.getItemMeta().getPersistentDataContainer().get(plugin.items().targetKey(), PersistentDataType.STRING);
        if (u == null) return;
        p.closeInventory();
        if (!plugin.items().consumeOne(p, ItemManager.REVIVE)) {
            p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "You need a Revive Token.");
            return;
        }
        if (!plugin.revive(UUID.fromString(u))) {
            p.getInventory().addItem(plugin.items().create(ItemManager.REVIVE)); // refund
            p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "That player is no longer checkmated.");
        }
    }
}
