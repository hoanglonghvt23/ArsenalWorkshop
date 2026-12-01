package me.model.arsenalWorkshop.commnad;

import me.model.arsenalWorkshop.workshop.service.WorkshopGuiService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Objects;

/** {@code /skin}: opens the view-only collection of the skins the player owns. Available to everyone. */
public final class SkinCommand implements CommandExecutor {
    private final WorkshopGuiService guiService;

    public SkinCommand(WorkshopGuiService guiService) {
        this.guiService = Objects.requireNonNull(guiService, "guiService");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        guiService.openSkinCollection(player, 0);
        return true;
    }
}
