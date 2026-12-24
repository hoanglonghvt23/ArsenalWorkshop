package me.model.arsenalWorkshop.guide;

import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Opens the guide as a virtual book (no item). Page 1 is the contents, every topic line jumps to its
 * first page, and every other page ends with a link back to the contents.
 */
public final class GuideService {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private final Book book;

    public GuideService(GuideSettings settings) {
        this.book = build(settings);
    }

    public void open(Player player) {
        player.openBook(book);
    }

    private static Book build(GuideSettings settings) {
        List<Component> pages = new ArrayList<>();
        Component contents = LEGACY.deserialize(settings.header());
        int nextPage = 2;
        List<Integer> firstPages = new ArrayList<>();
        for (GuideSettings.Topic topic : settings.topics()) {
            firstPages.add(nextPage);
            nextPage += topic.pages().size();
        }
        for (int i = 0; i < settings.topics().size(); i++) {
            GuideSettings.Topic topic = settings.topics().get(i);
            contents = contents.append(LEGACY.deserialize("&2&l" + (i + 1) + ".&r &0" + topic.title() + "\n")
                    .clickEvent(ClickEvent.changePage(firstPages.get(i)))
                    .hoverEvent(HoverEvent.showText(Component.text("Open: " + topic.title()))));
        }
        pages.add(contents);

        Component back = LEGACY.deserialize("\n&2&n<< Contents")
                .clickEvent(ClickEvent.changePage(1))
                .hoverEvent(HoverEvent.showText(Component.text("Back to the contents")));
        for (GuideSettings.Topic topic : settings.topics()) {
            for (String page : topic.pages()) {
                pages.add(LEGACY.deserialize(page).append(back));
            }
        }
        return Book.book(LEGACY.deserialize(settings.title()), LEGACY.deserialize(settings.author()), pages);
    }
}
