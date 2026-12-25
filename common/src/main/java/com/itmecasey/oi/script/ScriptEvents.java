package com.itmecasey.oi.script;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** The listeners scripts added, by the kind of script that added them so that a reload drops them. */
public final class ScriptEvents {
    public static final List<String> NAMES = List.of("injured", "partDestroyed", "itemUse", "itemUsed");

    /** What a listener gets. {@code cancel()} works for injured, partDestroyed and itemUse. */
    public static final class Event {
        private final Map<String, Object> values = new LinkedHashMap<>();
        private boolean cancelled;

        public Object get(String key) {
            return values.get(key);
        }

        public String getPlayer() {
            return (String) values.get("player");
        }

        public String getPart() {
            return (String) values.get("part");
        }

        public String getInjury() {
            return (String) values.get("injury");
        }

        public String getItem() {
            return (String) values.get("item");
        }

        public void cancel() {
            cancelled = true;
        }

        public boolean isCancelled() {
            return cancelled;
        }
    }

    private record Listener(String owner, Consumer<Event> run) {
    }

    private static final Map<String, List<Listener>> LISTENERS = new HashMap<>();
    private static final Logger LOG = Logger.getLogger("oi");

    private ScriptEvents() {
    }

    public static boolean on(String owner, String name, Consumer<Event> listener) {
        if (!NAMES.contains(name)) {
            LOG.warning("Operator's Infirmary: there is no event " + name);
            return false;
        }
        LISTENERS.computeIfAbsent(name, k -> new ArrayList<>()).add(new Listener(owner, listener));
        return true;
    }

    public static void clear(String owner) {
        LISTENERS.values().forEach(list -> list.removeIf(l -> l.owner().equals(owner)));
    }

    /** Whether the thing may go ahead. {@code pairs} are names and values in turn. */
    public static boolean fire(String name, String... pairs) {
        List<Listener> list = LISTENERS.get(name);
        if (list == null || list.isEmpty()) {
            return true;
        }
        Event event = new Event();
        for (int i = 0; i < pairs.length; i += 2) {
            event.values.put(pairs[i], pairs[i + 1]);
        }
        for (Listener listener : List.copyOf(list)) {
            try {
                listener.run().accept(event);
            } catch (RuntimeException | LinkageError e) {
                LOG.warning("Operator's Infirmary: a script's " + name + " listener failed: " + e);
            }
        }
        return !event.cancelled;
    }
}
