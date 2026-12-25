package com.itmecasey.oi.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScriptTest {
    @Test
    void withoutScriptModsNothingHappens(@TempDir Path dir) {
        assertFalse(ModJsBridge.install(type -> new Object()));
        assertFalse(KubeJsBridge.install(dir));
        assertFalse(Files.exists(dir.resolve("kubejs")));
    }

    @Test
    void theKubeJsHelperIsNeverOverwritten(@TempDir Path dir) throws IOException {
        assertTrue(KubeJsBridge.writeHelper(dir));
        Path file = dir.resolve("kubejs/startup_scripts/oi.js");
        Files.writeString(file, "mine");
        assertTrue(KubeJsBridge.writeHelper(dir));
        assertEquals("mine", Files.readString(file));
    }

    @Test
    void aListenerCanCancelAndAReloadDropsIt() {
        ScriptEvents.on("SERVER", "injured", e -> e.cancel());
        assertFalse(ScriptEvents.fire("injured", "part", "head"));
        ScriptEvents.clear("SERVER");
        assertTrue(ScriptEvents.fire("injured", "part", "head"));
        assertFalse(ScriptEvents.on("SERVER", "nothing", e -> { }));
    }
}
