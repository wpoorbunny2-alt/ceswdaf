package com.chesssmp;

import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public class AbilityManager {
    private final ChessSMP plugin;
    private final Map<UUID, Map<String, Long>> cooldowns = new HashMap<>();

    public AbilityManager(ChessSMP plugin) { this.plugin = plugin; }

    // -------------------------------------------------------------- cooldowns

    public long remainingSeconds(Player p, ChessPiece piece, int slot) {
        return remainingSeconds(p, piece.name() + slot);
    }

    public long remainingSeconds(Player p, String key) {
        Map<String, Long> m = cooldowns.get(p.getUniqueId());
        if (m == null) return 0;
        Long until = m.get(key);
        if (until == null) return 0;
        long rem = until - System.currentTimeMillis();
        return rem <= 0 ? 0 : (rem + 999) / 1000;
    }

    public void setCooldown(Player p, String key, double seconds) {
        cooldowns.computeIfAbsent(p.getUniqueId(), k -> new HashMap<>())
                .put(key, System.currentTimeMillis() + (long) (seconds * 1000));
    }

    // -------------------------------------------------------------------- use

    /** slot: 1 (right-click), 2 (sneak + right-click), 3 (left-click, ultimate). */
    public void use(Player p, int slot) {
        PlayerData d = plugin.data().get(p);
        if (d.piece == null) {
            p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "You don't have a piece yet. Reach "
                    + plugin.getConfig().getInt("roll-at-energy", 5) + " energy to be rolled one.");
            return;
        }
        int ult = plugin.getConfig().getInt("ultimate-at-energy", 8);
        if (slot == 3 && d.energy < ult) {
            p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "Your ultimate needs " + ult + " energy.");
            return;
        }
        ChessPiece piece = d.piece;
        long rem = remainingSeconds(p, piece, slot);
        if (rem > 0) {
            p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.6f);
            return;
        }
        boolean up = d.upgraded.contains(piece);
        double pw = up ? plugin.getConfig().getDouble("upgrade.power-multiplier", 1.25) : 1.0;
        double cdm = up ? plugin.getConfig().getDouble("upgrade.cooldown-multiplier", 0.85) : 1.0;

        if (cast(p, piece, slot, pw)) {
            setCooldown(p, piece.name() + slot, piece.cooldown(slot) * cdm);
            p.sendMessage(ChessSMP.PREFIX + piece.color() + piece.abilityName(slot) + ChatColor.GRAY + " used.");
        }
    }

    // ------------------------------------------------------------------- cast

    private boolean cast(Player p, ChessPiece piece, int slot, double pw) {
        World w = p.getWorld();
        Location loc = p.getLocation();

        switch (piece) {
            case PAWN:
                if (slot == 1) { // Advance
                    Vector v = flatDir(p).multiply(1.6 * pw);
                    v.setY(0.25);
                    p.setVelocity(v);
                    w.spawnParticle(Particle.CLOUD, loc, 20, 0.3, 0.1, 0.3, 0.02);
                    w.playSound(loc, Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.3f);
                } else if (slot == 2) { // Shield Wall
                    effect(p, PotionEffectType.RESISTANCE, 6 * pw, 1);
                    w.playSound(loc, Sound.ITEM_SHIELD_BLOCK, 1f, 0.8f);
                } else { // Promotion
                    effect(p, PotionEffectType.STRENGTH, 12 * pw, 1);
                    effect(p, PotionEffectType.SPEED, 12 * pw, 1);
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, loc.clone().add(0, 1, 0), 40, 0.4, 0.8, 0.4, 0.2);
                    w.playSound(loc, Sound.ITEM_TOTEM_USE, 1f, 1.2f);
                }
                return true;

            case KNIGHT:
                if (slot == 1) { // Leap (L-shape: up then forward)
                    Vector v = flatDir(p).multiply(1.3 * pw);
                    v.setY(0.95);
                    p.setVelocity(v);
                    effect(p, PotionEffectType.SLOW_FALLING, 3, 0);
                    w.playSound(loc, Sound.ENTITY_HORSE_JUMP, 1f, 1f);
                } else if (slot == 2) { // Fork
                    for (LivingEntity le : enemies(p, 5)) {
                        le.damage(4 * pw, p);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (60 * pw), 1));
                    }
                    w.spawnParticle(Particle.SWEEP_ATTACK, loc.clone().add(0, 1, 0), 8, 1.5, 0.3, 1.5, 0);
                    w.playSound(loc, Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1f, 0.8f);
                } else { // Gallop
                    effect(p, PotionEffectType.SPEED, 15 * pw, 2);
                    effect(p, PotionEffectType.JUMP_BOOST, 15 * pw, 1);
                    w.playSound(loc, Sound.ENTITY_HORSE_GALLOP, 1f, 1f);
                }
                return true;

            case BISHOP:
                if (slot == 1) { // Blink
                    Vector dir = loc.getDirection().normalize();
                    Location best = null;
                    int steps = (int) (10 * pw * 2);
                    for (int i = 1; i <= steps; i++) {
                        Location t = loc.clone().add(dir.clone().multiply(i * 0.5));
                        if (t.getBlock().isPassable() && t.clone().add(0, 1, 0).getBlock().isPassable()) best = t;
                        else break;
                    }
                    if (best == null) {
                        p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "No room to blink.");
                        return false;
                    }
                    w.spawnParticle(Particle.PORTAL, loc.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
                    p.teleport(best);
                    w.spawnParticle(Particle.PORTAL, best.clone().add(0, 1, 0), 40, 0.3, 0.6, 0.3, 0.5);
                    w.playSound(best, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.2f);
                } else if (slot == 2) { // Holy Light
                    double max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                    p.setHealth(Math.min(max, p.getHealth() + 8 * pw));
                    effect(p, PotionEffectType.REGENERATION, 5 * pw, 1);
                    w.spawnParticle(Particle.HEART, loc.clone().add(0, 1.5, 0), 8, 0.4, 0.4, 0.4, 0);
                    w.playSound(loc, Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.4f);
                } else { // Sanctuary
                    effect(p, PotionEffectType.ABSORPTION, 10 * pw, 4);
                    effect(p, PotionEffectType.REGENERATION, 10 * pw, 0);
                    for (LivingEntity le : enemies(p, 6)) pull(le, p, -1.4 * pw);
                    w.spawnParticle(Particle.END_ROD, loc.clone().add(0, 1, 0), 60, 2, 1, 2, 0.05);
                    w.playSound(loc, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 1.2f);
                }
                return true;

            case ROOK:
                if (slot == 1) { // Fortify
                    effect(p, PotionEffectType.RESISTANCE, 6 * pw, 2);
                    effect(p, PotionEffectType.SLOWNESS, 6, 0);
                    w.playSound(loc, Sound.BLOCK_ANVIL_PLACE, 1f, 0.7f);
                } else if (slot == 2) { // Castle Slam
                    for (LivingEntity le : enemies(p, 5)) {
                        le.damage(5 * pw, p);
                        le.setVelocity(new Vector(0, 0.9, 0));
                    }
                    w.spawnParticle(Particle.EXPLOSION, loc, 3, 1.5, 0.1, 1.5, 0);
                    w.playSound(loc, Sound.ENTITY_GENERIC_EXPLODE, 1f, 0.8f);
                } else { // Rampart
                    effect(p, PotionEffectType.RESISTANCE, 8 * pw, 2);
                    effect(p, PotionEffectType.ABSORPTION, 8 * pw, 2);
                    for (LivingEntity le : enemies(p, 8)) {
                        le.damage(6 * pw, p);
                        pull(le, p, -1.6);
                    }
                    w.spawnParticle(Particle.EXPLOSION_EMITTER, loc, 2, 2, 0.1, 2, 0);
                    w.playSound(loc, Sound.ENTITY_WARDEN_SONIC_BOOM, 1f, 1f);
                }
                return true;

            case QUEEN:
                if (slot == 1) { // Royal Command
                    List<LivingEntity> es = enemies(p, 12);
                    if (es.isEmpty()) {
                        p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "No enemies in range.");
                        return false;
                    }
                    for (LivingEntity le : es) {
                        pull(le, p, 1.2 * pw);
                        le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 0));
                    }
                    w.playSound(loc, Sound.ENTITY_EVOKER_CAST_SPELL, 1f, 0.8f);
                } else if (slot == 2) { // Queen's Gambit
                    RayTraceResult r = w.rayTraceEntities(p.getEyeLocation(), p.getEyeLocation().getDirection(), 20, 0.6,
                            en -> en != p && en instanceof LivingEntity && !(en instanceof ArmorStand));
                    if (r == null || r.getHitEntity() == null) {
                        p.sendMessage(ChessSMP.PREFIX + ChatColor.RED + "No target in sight.");
                        return false;
                    }
                    LivingEntity t = (LivingEntity) r.getHitEntity();
                    w.strikeLightningEffect(t.getLocation());
                    t.damage(6 * pw, p);
                } else { // Dominion
                    effect(p, PotionEffectType.STRENGTH, 10 * pw, 1);
                    effect(p, PotionEffectType.SPEED, 10 * pw, 1);
                    effect(p, PotionEffectType.REGENERATION, 10 * pw, 1);
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, loc.clone().add(0, 1, 0), 60, 0.5, 1, 0.5, 0.3);
                    w.playSound(loc, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.8f, 1.4f);
                }
                return true;

            case KING:
                if (slot == 1) { // Decree
                    for (LivingEntity le : enemies(p, 10)) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, (int) (160 * pw), 0));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, (int) (160 * pw), 0));
                    }
                    w.playSound(loc, Sound.EVENT_RAID_HORN, 1f, 1f);
                } else if (slot == 2) { // Royal Guard
                    effect(p, PotionEffectType.ABSORPTION, 10 * pw, 3);
                    effect(p, PotionEffectType.RESISTANCE, 10 * pw, 0);
                    w.spawnParticle(Particle.HAPPY_VILLAGER, loc.clone().add(0, 1, 0), 30, 0.5, 0.8, 0.5, 0);
                    w.playSound(loc, Sound.ITEM_ARMOR_EQUIP_GOLD, 1f, 0.8f);
                } else { // Check
                    for (LivingEntity le : enemies(p, 10)) {
                        le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, (int) (100 * pw), 1));
                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, (int) (100 * pw), 1));
                        le.damage(3 * pw, p);
                    }
                    w.spawnParticle(Particle.LARGE_SMOKE, loc.clone().add(0, 1, 0), 60, 3, 1, 3, 0.02);
                    w.playSound(loc, Sound.ENTITY_WITHER_SPAWN, 0.6f, 1.2f);
                }
                return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- helpers

    private void effect(Player p, PotionEffectType type, double seconds, int amp) {
        p.addPotionEffect(new PotionEffect(type, (int) (seconds * 20), amp));
    }

    private Vector flatDir(Player p) {
        Vector d = p.getLocation().getDirection();
        d.setY(0);
        if (d.lengthSquared() < 1.0E-4) return new Vector(0, 0, 1);
        return d.normalize();
    }

    /** Positive strength pulls toward p, negative pushes away. */
    private void pull(LivingEntity le, Player p, double strength) {
        Vector v = p.getLocation().toVector().subtract(le.getLocation().toVector());
        if (v.lengthSquared() < 1.0E-4) return;
        v.normalize().multiply(strength);
        v.setY(0.3);
        le.setVelocity(v);
    }

    public List<LivingEntity> enemies(Player p, double r) {
        List<LivingEntity> list = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (!(e instanceof LivingEntity) || e instanceof ArmorStand) continue;
            if (e instanceof Player) {
                GameMode g = ((Player) e).getGameMode();
                if (g == GameMode.SPECTATOR || g == GameMode.CREATIVE) continue;
            }
            list.add((LivingEntity) e);
        }
        return list;
    }
}
