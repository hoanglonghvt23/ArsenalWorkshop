package me.model.arsenalWorkshop.airsupport.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import me.model.arsenalWorkshop.airsupport.AirSupportRequestResult;
import me.model.arsenalWorkshop.airsupport.AirSupportService;
import me.model.arsenalWorkshop.airsupport.TargetValidator;
import me.model.arsenalWorkshop.airsupport.data.AirSupportSettings;
import me.model.arsenalWorkshop.airsupport.input.CoordinatePromptService;
import me.model.arsenalWorkshop.core.scheduler.SchedulerManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Radio target form drawn with the native Paper dialog screen: three text fields (X, Y, Z) and
 * Confirm / Cancel buttons. Confirming validates the target and sends the request in one step.
 * Callbacks hold only ids and strings, never a Player or World.
 */
public final class AirSupportDialogService {
    private static final int FIELD_WIDTH = 200;
    private static final int BUTTON_WIDTH = 150;
    private static final ClickCallback.Options OPTIONS = ClickCallback.Options.builder()
            .uses(1)
            .lifetime(Duration.ofMinutes(10))
            .build();

    private final AirSupportService service;
    private final SchedulerManager schedulerManager;

    public AirSupportDialogService(AirSupportService service, SchedulerManager schedulerManager) {
        this.service = Objects.requireNonNull(service, "service");
        this.schedulerManager = Objects.requireNonNull(schedulerManager, "schedulerManager");
    }

    public void open(Player player, AirSupportSettings.Radio radio) {
        var loc = player.getLocation();

        show(player, radio.id(), player.getWorld().getUID(), player.getWorld().getName(),
                String.valueOf(loc.getBlockX()), String.valueOf(loc.getBlockY()), String.valueOf(loc.getBlockZ()), null);
    }

    private void show(Player player, String radioId, UUID worldId, String worldName, String x, String y, String z, String error) {
        AirSupportSettings.Radio radio = service.getSettings().radio(radioId);
        if (radio == null) return;

        Component name = LegacyComponentSerializer.legacyAmpersand().deserialize(radio.displayName());

        List<DialogBody> body = new ArrayList<>();
        body.add(DialogBody.plainMessage(Component.text("World: " + worldName + ". Enter the target block coordinates.")));
        if (error != null) body.add(DialogBody.plainMessage(Component.text(error, NamedTextColor.RED)));

        DialogBase base = DialogBase.builder(name)
                .canCloseWithEscape(true)
                .body(body)
                .inputs(List.of(
                        DialogInput.text("x", FIELD_WIDTH, Component.text("X"), true, x, 16, null),
                        DialogInput.text("y", FIELD_WIDTH, Component.text("Y"), true, y, 16, null),
                        DialogInput.text("z", FIELD_WIDTH, Component.text("Z"), true, z, 16, null)))
                .build();

        ActionButton confirm = ActionButton.create(
                Component.text("Confirm", NamedTextColor.GREEN),
                Component.text("Call the radio here (starts the cooldown)"),
                BUTTON_WIDTH,
                DialogAction.customClick((view, audience) -> {
                    if (!(audience instanceof Player clicker)) return;

                    UUID playerId = clicker.getUniqueId();
                    String nx = view.getText("x");
                    String ny = view.getText("y");
                    String nz = view.getText("z");

                    schedulerManager.runSync(() -> {
                        Player online = Bukkit.getPlayer(playerId);
                        if (online != null) submit(online, radioId, worldId, worldName, nx, ny, nz);
                    });
                }, OPTIONS));

        ActionButton cancel = ActionButton.create(
                Component.text("Cancel", NamedTextColor.RED),
                Component.text("Nothing is called and no cooldown starts"),
                BUTTON_WIDTH,
                DialogAction.customClick((view, audience) ->
                        audience.sendMessage(Component.text("Request cancelled.", NamedTextColor.YELLOW)), OPTIONS));

        Dialog dialog = Dialog.create(factory -> factory.empty().base(base).type(DialogType.confirmation(confirm, cancel)));
        player.showDialog(dialog);
    }

    private void submit(Player player, String radioId, UUID worldId, String worldName, String x, String y, String z) {
        int[] c = CoordinatePromptService.parseCoordinates(x + " " + y + " " + z);

        if (c == null) {
            show(player, radioId, worldId, worldName, x, y, z, "Invalid input: X, Y and Z must be numbers.");
            return;
        }

        World world = Bukkit.getWorld(worldId);
        AirSupportSettings.Radio radio = service.getSettings().radio(radioId);

        if (world == null || radio == null || !service.getSettings().radioUsable(radio)) {
            player.sendMessage(Component.text("This radio is no longer available.", NamedTextColor.RED));
            return;
        }

        TargetValidator.Result validation = service.previewTarget(radio, world, c[0], c[1], c[2]);

        if (!validation.valid()) {
            show(player, radioId, worldId, worldName, x, y, z, validation.reason());
            return;
        }

        AirSupportRequestResult result = service.requestManual(player.getUniqueId(), radioId, worldId, c[0], c[1], c[2]);
        player.sendMessage(Component.text(result.message(), result.accepted() ? NamedTextColor.GREEN : NamedTextColor.RED));
    }
}
