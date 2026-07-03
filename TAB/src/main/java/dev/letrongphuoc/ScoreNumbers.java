package dev.letrongphuoc;

import java.lang.reflect.Method;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;

final class ScoreNumbers {
    private static final String[] FORMAT_CLASSES = {
            "io.papermc.paper.scoreboard.numbers.NumberFormat",
            "org.bukkit.scoreboard.number.NumberFormat"
    };
    private static final String[] SETTERS = {"numberFormat", "setNumberFormat"};

    private static boolean initialized;
    private static Method setter;
    private static Object blankFormat;
    private static boolean textInitialized;
    private static Method scoreSetter;
    private static Method fixedFormat;
    private static Object legacySerializer;
    private static Method deserialize;

    private ScoreNumbers() {
    }

    static void hide(Objective objective) {
        init();
        if (setter == null) {
            return;
        }

        try {
            setter.invoke(objective, blankFormat);
        } catch (ReflectiveOperationException ignored) {
        }
    }

    static boolean text(Score score, String text) {
        initText();
        if (scoreSetter == null) {
            return false;
        }

        try {
            Object component = deserialize.invoke(legacySerializer, text);
            scoreSetter.invoke(score, fixedFormat.invoke(null, component));
            return true;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    private static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        for (String className : FORMAT_CLASSES) {
            if (load(className)) {
                return;
            }
        }
    }

    private static boolean load(String className) {
        try {
            Class<?> formatClass = Class.forName(className);
            Object blank = formatClass.getMethod("blank").invoke(null);

            for (String methodName : SETTERS) {
                try {
                    setter = method(Objective.class, methodName, formatClass);
                    blankFormat = blank;
                    return true;
                } catch (NoSuchMethodException ignored) {
                }
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
        }
        return false;
    }

    private static void initText() {
        if (textInitialized) {
            return;
        }
        textInitialized = true;

        for (String className : FORMAT_CLASSES) {
            if (loadText(className)) {
                return;
            }
        }
    }

    private static boolean loadText(String className) {
        try {
            Class<?> formatClass = Class.forName(className);
            Class<?> componentLike = Class.forName("net.kyori.adventure.text.ComponentLike");
            Class<?> serializerClass = Class.forName("net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer");

            fixedFormat = formatClass.getMethod("fixed", componentLike);
            scoreSetter = method(Score.class, "numberFormat", formatClass);
            legacySerializer = serializerClass.getMethod("legacySection").invoke(null);
            deserialize = serializerClass.getMethod("deserialize", String.class);
            return true;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return false;
        }
    }

    private static Method method(Class<?> owner, String name, Class<?> parameter) throws NoSuchMethodException {
        for (Method method : owner.getMethods()) {
            Class<?>[] parameters = method.getParameterTypes();
            if (method.getName().equals(name) && parameters.length == 1 && parameters[0].isAssignableFrom(parameter)) {
                return method;
            }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name);
    }
}
