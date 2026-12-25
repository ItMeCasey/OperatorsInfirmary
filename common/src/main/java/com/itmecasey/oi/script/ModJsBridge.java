package com.itmecasey.oi.script;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Function;
import java.util.logging.Logger;

/** Gives ModJS startup and server scripts the {@code OperatorsInfirmary} global, all by reflection: without ModJS nothing happens. */
public final class ModJsBridge {
    private static final Logger LOG = Logger.getLogger("oi");

    private ModJsBridge() {
    }

    public static boolean install(Function<String, Object> api) {
        try {
            Class<?> provider = Class.forName("com.itmecasey.modjs.script.BindingProvider");
            Class<?> extra = Class.forName("com.itmecasey.modjs.script.ExtraBindings");
            Class<?> context = Class.forName("org.mozilla.javascript.Context");
            Class<?> scriptable = Class.forName("org.mozilla.javascript.Scriptable");
            Class<?> scriptableObject = Class.forName("org.mozilla.javascript.ScriptableObject");
            Method javaToJs = context.getMethod("javaToJS", Object.class, scriptable);
            Method put = scriptableObject.getMethod("putProperty", scriptable, String.class, Object.class);
            InvocationHandler handler = (proxy, method, args) -> {
                if (method.getName().equals("install") && args != null && args.length == 3) {
                    String type = String.valueOf(args[0]);
                    // the logic is on the server, so client scripts get nothing
                    if (!"CLIENT".equals(type)) {
                        put.invoke(null, args[2], "OperatorsInfirmary", javaToJs.invoke(null, api.apply(type), args[2]));
                    }
                    return null;
                }
                return switch (method.getName()) {
                    case "toString" -> "OperatorsInfirmary binding";
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> null;
                };
            };
            extra.getMethod("register", provider)
                    .invoke(null, Proxy.newProxyInstance(provider.getClassLoader(), new Class<?>[] {provider}, handler));
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.warning("Operator's Infirmary: could not add the OperatorsArmory global to ModJS: " + e);
            return false;
        }
    }
}
