package mister.breast.addon.modules;

import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import mister.breast.addon.MrBeastAddon;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatBlocker extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<List<String>> players = sgGeneral.add(new StringListSetting.Builder()
            .name("players")
            .description("Players whose messages get hidden. Case-insensitive.")
            .defaultValue(new ArrayList<>())
            .build());
    private final Setting<Boolean> messages = sgGeneral.add(new BoolSetting.Builder()
            .name("messages")
            .description("Hide messages they send.")
            .defaultValue(true)
            .build());
    private final Setting<Boolean> joinLeave = sgGeneral.add(new BoolSetting.Builder()
            .name("join-leave")
            .description("Hide messages with their name that have no sender part, like join/leave and death messages.")
            .defaultValue(false)
            .build());
    private final Setting<Boolean> mentions = sgGeneral.add(new BoolSetting.Builder()
            .name("mentions")
            .description("Hide any message that mentions their name, including other people's messages.")
            .defaultValue(false)
            .build());
    private final Setting<Boolean> notify = sgGeneral.add(new BoolSetting.Builder()
            .name("notify")
            .description("Show a short note in chat when a message is hidden.")
            .defaultValue(false)
            .build());

    // A timestamp at the very start, e.g. "<12:34> ", "[12:34:56] ", "12:34 PM | ".
    private static final Pattern TIMESTAMP = Pattern.compile(
            "^\\s*[\\[<(]?\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[AaPp][Mm])?[\\]>)]?\\s*[|\\-»]?\\s*");
    // Where the sender part ends and the message starts: ':' (not inside a time), '>', '»', '›' or '→'.
    private static final Pattern SEPARATOR = Pattern.compile("(?<!\\d):|:(?!\\d)|[>»›→]");
    // Anything longer than this before a separator is probably a sentence, not a sender.
    private static final int MAX_HEADER = 64;

    public ChatBlocker() {
        super(MrBeastAddon.CATEGORY, "chat-blocker", "Hides chat messages from players on your blocklist.");
    }

    // Run before anything else (e.g. BetterChat) touches the message.
    @EventHandler(priority = EventPriority.HIGHEST)
    private void onMessage(ReceiveMessageEvent event) {
        if (players.get().isEmpty()) return;

        String hit = blockedSender(event.getMessage().getString());
        if (hit == null) return;

        event.cancel();
        if (notify.get()) info("Hid a message from (highlight)%s(default).", hit);
    }

    private String blockedSender(String text) {
        List<String> names = players.get();
        String header = header(text);

        if (header != null) {
            if (messages.get()) {
                String name = findName(header, names);
                if (name != null) return name;
            }
        } else if (joinLeave.get()) {
            String name = findName(text, names);
            if (name != null) return name;
        }

        return mentions.get() ? findName(text, names) : null;
    }

    /** The part of a message before the first separator (the sender plus any ranks/tags), or null if there isn't one. */
    static String header(String text) {
        Matcher ts = TIMESTAMP.matcher(text);
        if (ts.find()) text = text.substring(ts.end());

        Matcher sep = SEPARATOR.matcher(text);
        if (!sep.find() || sep.start() > MAX_HEADER) return null;
        return text.substring(0, sep.start());
    }

    /** The first blocked name that appears in the text as a whole word, or null. */
    static String findName(String text, List<String> names) {
        for (String blocked : names) {
            String n = blocked.trim();
            if (n.isEmpty()) continue;
            Pattern word = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(n) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
            if (word.matcher(text).find()) return n;
        }
        return null;
    }
}
