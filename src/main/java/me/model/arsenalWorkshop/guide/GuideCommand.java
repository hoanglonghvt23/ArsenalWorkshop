package me.model.arsenalWorkshop.guide;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

/**
 * {@code /guide} and {@code /help}. Registering {@code help} as a plugin command puts it in the command list the
 * client gets, so it is not drawn red while typing, and replaces the built-in /help. If another plugin
 * (EssentialsX, ...) owns the name {@code help} instead, the listener still catches a plain {@code /help} (and
 * {@code /?}) before it runs. {@code /help <anything>} goes to whichever plugin owns the name.
 */
public final class GuideCommand implements CommandExecutor, Listener {
    private final GuideService service;

    public GuideCommand(GuideService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        service.open(player);
        return true;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onHelp(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage().trim();
        if (!message.equalsIgnoreCase("/help") && !message.equals("/?")) return;
        event.setCancelled(true);
        service.open(event.getPlayer());
    }
}
