package com.itmecasey.oi.script;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;

/**
 * KubeJS support without compiling against any KubeJS version: when KubeJS is installed, a small startup script puts the API in
 * {@code global.OperatorsInfirmary}. An existing file is never overwritten.
 */
public final class KubeJsBridge {
    static final String SCRIPT = "// Written by Operator's Infirmary. An existing file is never overwritten.\n"
            + "global.OperatorsInfirmary = Java.loadClass('com.itmecasey.oi.neoforge.script.OiApi').KUBEJS\n";

    private static final Logger LOG = Logger.getLogger("oi");

    private KubeJsBridge() {
    }

    public static boolean install(Path gameDir) {
        try {
            Class.forName("dev.latvian.mods.kubejs.KubeJS", false, KubeJsBridge.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
        return writeHelper(gameDir);
    }

    static boolean writeHelper(Path gameDir) {
        Path file = gameDir.resolve("kubejs").resolve("startup_scripts").resolve("oi.js");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, SCRIPT, StandardOpenOption.CREATE_NEW);
        } catch (FileAlreadyExistsException e) {
            return true;
        } catch (IOException e) {
            LOG.warning("Operator's Infirmary: could not write the KubeJS helper script: " + e);
            return false;
        }
        return true;
    }
}
