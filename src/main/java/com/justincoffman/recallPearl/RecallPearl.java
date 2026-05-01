package com.justincoffman.recallPearl;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

public final class RecallPearl extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        // Plugin startup logic
        registerRecallPearlRecipe();

        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        // Plugin shutdown logic
    }

    public void registerRecallPearlRecipe() {
        ItemStack result = new ItemStack(Material.ENDER_PEARL);
        ItemMeta meta = result.getItemMeta();
        meta.itemName(Component.text("Unbound Recall Pearl"));
        meta.setRarity(ItemRarity.EPIC);

        meta.getPersistentDataContainer().set(new NamespacedKey(this, "is_unbound_recall_pearl"), PersistentDataType.BYTE, (byte) 1);
        result.setItemMeta(meta);

        NamespacedKey key = new NamespacedKey(this, "unbound_recall_pearl");
        ShapelessRecipe recipe = new ShapelessRecipe(key, result);
        recipe.addIngredient(1, Material.ENDER_PEARL);
        recipe.addIngredient(1, Material.AMETHYST_SHARD);

        Bukkit.addRecipe(recipe);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        NamespacedKey key = new NamespacedKey(this, "unbound_recall_pearl");
        if (!player.hasDiscoveredRecipe(key)) {
            player.discoverRecipe(key);
        }
    }

    @EventHandler
    public void onLodestoneBind(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null) return;

        ItemMeta meta = item.getItemMeta();
        PersistentDataContainer pdc = meta.getPersistentDataContainer();

        if (!pdc.has(new NamespacedKey(this, "is_unbound_recall_pearl"), PersistentDataType.BYTE)) {
            return;
        }

        event.setCancelled(true);

        Block block = event.getClickedBlock();

        assert block != null;
        if (block.getType() != Material.LODESTONE) {
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 9999, 0.5f);
            player.sendMessage(Component.text("You must bind the Recall Pearl to a Lodestone").color(NamedTextColor.RED));
            return;
        }

        Location location = block.getLocation();

        meta.getPersistentDataContainer().remove(new NamespacedKey(this, "is_unbound_recall_pearl"));
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "x"), PersistentDataType.INTEGER, location.getBlockX());
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "y"), PersistentDataType.INTEGER, location.getBlockY());
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "z"), PersistentDataType.INTEGER, location.getBlockZ());
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "world"), PersistentDataType.STRING, location.getWorld().getName());

        meta.itemName(Component.text("Recall Pearl"));
        meta.setRarity(ItemRarity.EPIC);
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("Bound to Lodestone at " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ() + " in '" + location.getWorld().getName() + "'"));
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);

        item.setItemMeta(meta);
    }

    @EventHandler
    public void onPearlThrow(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof EnderPearl pearl && pearl.getShooter() instanceof Player player) {
            ItemStack item = player.getInventory().getItemInMainHand();
            ItemMeta meta = item.getItemMeta();

            if (meta != null && meta.getPersistentDataContainer().has(new NamespacedKey(this, "x"), PersistentDataType.INTEGER)) {
                event.setCancelled(true);

                int x = meta.getPersistentDataContainer().get(new NamespacedKey(this, "x"), PersistentDataType.INTEGER);
                int y = meta.getPersistentDataContainer().get(new NamespacedKey(this, "y"), PersistentDataType.INTEGER);
                int z = meta.getPersistentDataContainer().get(new NamespacedKey(this, "z"), PersistentDataType.INTEGER);
                String worldName = meta.getPersistentDataContainer().get(new NamespacedKey(this, "world"), PersistentDataType.STRING);

                assert worldName != null;
                World world = Bukkit.getWorld(worldName);
                if (world == null) return;

                Location targetLoc = new Location(world, x, y, z);
                Block targetBlock = targetLoc.getBlock();

                if (targetBlock.getType() == Material.LODESTONE) {
                    player.teleport(targetLoc.clone().add(0.5, 1.0, 0.5));
                    player.setVelocity(new Vector(0, 0, 0));
                    player.setFallDistance(0);

                    targetBlock.setType(Material.AIR);
                    world.playEffect(targetLoc, Effect.STEP_SOUND, Material.LODESTONE);
                    world.spawnParticle(Particle.REVERSE_PORTAL, targetLoc, 1000);
                    world.playSound(targetLoc, Sound.BLOCK_END_PORTAL_SPAWN, 1, 1);
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 9999, 0.5f);
                    player.sendMessage(Component.text("The linked Lodestone no longer exists").color(NamedTextColor.RED));
                }
            }
        }
    }
}
