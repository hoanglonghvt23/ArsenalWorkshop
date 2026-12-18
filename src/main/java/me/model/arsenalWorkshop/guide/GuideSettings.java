package me.model.arsenalWorkshop.guide;

import me.model.arsenalWorkshop.config.loader.ConfigException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;

/**
 * The guide book: a contents page followed by the pages of every topic.
 *
 * @param title  book title (only shown in the item, the book is opened without an item)
 * @param header text above the topic list on the contents page ({@code &} colour codes)
 * @param topics topics in contents order
 */
public record GuideSettings(String title, String author, String header, List<Topic> topics) {

    /** @param pages page texts with {@code &} colour codes; one book page each */
    public record Topic(String title, List<String> pages) {
    }

    public static GuideSettings load(FileConfiguration configuration) {
        String title = configuration.getString("title", "Field Manual");
        String author = configuration.getString("author", "Arsenal");
        String header = configuration.getString("header", "&l&nField Manual&r\n\nTap a topic:\n\n");

        List<Topic> topics = new ArrayList<>();
        List<?> raw = configuration.getList("topics", List.of());
        for (int i = 0; i < raw.size(); i++) {
            if (!(raw.get(i) instanceof java.util.Map<?, ?> map)) {
                throw new ConfigException("gameplay/guide.yml: topics[" + i + "] must be a section with title and pages.");
            }
            Object topicTitle = map.get("title");
            Object pages = map.get("pages");
            if (topicTitle == null || topicTitle.toString().isBlank()) {
                throw new ConfigException("gameplay/guide.yml: topics[" + i + "] needs a title.");
            }
            if (!(pages instanceof List<?> pageList) || pageList.isEmpty()) {
                throw new ConfigException("gameplay/guide.yml: topic '" + topicTitle + "' needs at least one page.");
            }
            topics.add(new Topic(topicTitle.toString(), pageList.stream().map(String::valueOf).toList()));
        }
        if (topics.isEmpty()) throw new ConfigException("gameplay/guide.yml: add at least one topic.");
        if (topics.size() > 9) throw new ConfigException("gameplay/guide.yml: at most 9 topics fit on the contents page.");
        return new GuideSettings(title, author, header, List.copyOf(topics));
    }
}
