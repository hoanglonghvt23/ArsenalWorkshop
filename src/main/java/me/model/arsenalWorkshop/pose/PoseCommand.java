package me.model.arsenalWorkshop.pose;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** /sit and /lay (aliases in plugin.yml): toggles the pose, run again (or sneak) to get up. */
public final class PoseCommand implements CommandExecutor {
    private final PoseService service;

    public PoseCommand(PoseService service) {
        this.service = service;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        String error = command.getName().equalsIgnoreCase("sit") ? service.toggleSit(player) : service.toggleLay(player);
        if (error != null) player.sendMessage("§c" + error);
        return true;
    }
}
