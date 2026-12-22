package com.azuriom.azlink.bukkit.integrations;

import com.azuriom.azlink.bukkit.AzLinkBukkitPlugin;
import com.azuriom.azlink.bukkit.integrations.FoliaSchedulerAdapter;
import com.azuriom.azlink.common.integrations.BaseSkinsRestorer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public class SkinsRestorerIntegration
        extends BaseSkinsRestorer<Player> implements Listener {

    private final AzLinkBukkitPlugin bukkitPlugin;

    public SkinsRestorerIntegration(AzLinkBukkitPlugin plugin) {
        super(plugin.getPlugin(), Player.class);
        this.bukkitPlugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent e) {
        Player player = e.getPlayer();

        handleJoin(player.getName(), player);
    }

    @Override
    protected void scheduleApply(Player player, Runnable task) {
        if (this.bukkitPlugin.isFolia()) {
            player.getScheduler().run(this.bukkitPlugin, scheduledTask -> task.run(), null);
            return;
        }

        this.bukkitPlugin.getServer().getScheduler().runTask(this.bukkitPlugin, task);
    }
}
