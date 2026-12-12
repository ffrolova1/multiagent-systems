package ru.mas.common;

import jade.util.Logger;

import java.util.logging.Level;

/**
 * Единая точка логирования демонстрационных агентов.
 *
 * <p>Внутри используется стандартный {@link jade.util.Logger}, поэтому строки
 * попадают и в консоль, и в штатную систему логирования JADE. Формат намеренно
 * простой: {@code [ИМЯ_АГЕНТА] сообщение}.</p>
 */
public final class Log {

    private static final Logger LOGGER = Logger.getMyLogger("MAS");

    static {
        LOGGER.setLevel(Level.INFO);
    }

    private Log() {
    }

    public static Logger logger() {
        return LOGGER;
    }

    public static Logger logger(String name) {
        Logger logger = Logger.getMyLogger(name);
        logger.setLevel(Level.INFO);
        return logger;
    }

    public static void info(String agent, String message) {
        LOGGER.info(format(agent, message));
    }

    public static void warn(String agent, String message) {
        LOGGER.warning(format(agent, message));
    }

    public static void error(String agent, String message) {
        LOGGER.severe(format(agent, message));
    }

    public static void debug(String agent, String message) {
        LOGGER.fine(format(agent, message));
    }

    private static String format(String agent, String message) {
        return "[" + agent + "] " + message;
    }
}
