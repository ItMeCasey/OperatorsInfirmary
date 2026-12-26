package com.itmecasey.oi.neoforge.client;

import com.itmecasey.barelycore.api.client.Canvas;
import com.itmecasey.barelycore.api.compat.BarelyCoreMods;
import com.itmecasey.barelycore.api.gui.Glyph;
import com.itmecasey.oi.neoforge.Ids;
import com.itmecasey.oi.neoforge.Medical;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.logging.Logger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Health as a tab of Operator's Armory's screen ({@code com.itmecasey.oa.api.client.GearTabs}), by name: Armory is optional. */
final class ArmoryTab {
    private static final int ORDER = 10;
    private static boolean installed;

    private ArmoryTab() {
    }

    static boolean installed() {
        return installed;
    }

    static void install() {
        if (!BarelyCoreMods.isLoaded("oa")) {
            return;
        }
        try {
            Class<?> tabs = Class.forName("com.itmecasey.oa.api.client.GearTabs");
            Class<?> content = Class.forName("com.itmecasey.oa.api.client.GearTabs$Content");
            Class<?> area = Class.forName("com.itmecasey.oa.api.client.GearTabs$Area");
            var x = area.getMethod("x");
            var y = area.getMethod("y");
            var width = area.getMethod("width");
            var height = area.getMethod("height");
            InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
                case "visible" -> {
                    LocalPlayer player = Minecraft.getInstance().player;
                    yield player != null && Medical.counts(player) && com.itmecasey.oi.neoforge.OiConfig.healthTabOnArmory.get();
                }
                case "shown" -> {
                    HealthTab.shown();
                    yield null;
                }
                case "draw" -> {
                    HealthTab.drawTab((Canvas) args[0], (int) x.invoke(args[1]), (int) y.invoke(args[1]),
                            (int) width.invoke(args[1]), (int) height.invoke(args[1]), (int) args[2], (int) args[3]);
                    yield null;
                }
                case "click" -> {
                    int button = (int) args[3];
                    if (button == InputConstants.MOUSE_BUTTON_LEFT) {
                        HealthTab.clickTab((int) x.invoke(args[0]), (int) y.invoke(args[0]),
                                (int) width.invoke(args[0]), (int) height.invoke(args[0]), (double) args[1], (double) args[2]);
                    } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
                        HealthTab.cancelDrag();
                    }
                    yield null;
                }
                case "scroll" -> {
                    HealthTab.scrollTab((int) x.invoke(args[0]), (int) y.invoke(args[0]),
                            (int) width.invoke(args[0]), (int) height.invoke(args[0]), (double) args[1], (double) args[2], (double) args[3]);
                    yield null;
                }
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "oi:health";
                default -> method.isDefault() ? InvocationHandler.invokeDefault(proxy, method, args) : null;
            };
            tabs.getMethod("register", Identifier.class, Component.class, Glyph.class, int.class, content).invoke(null, Ids.id("health"),
                    Component.translatable("oi.health"), Glyph.PLUS, ORDER, Proxy.newProxyInstance(content.getClassLoader(), new Class<?>[] {content}, handler));
            installed = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            Logger.getLogger("oi").warning("Operator's Infirmary: this Operator's Armory has no tabs on its screen: " + e);
        }
    }
}
