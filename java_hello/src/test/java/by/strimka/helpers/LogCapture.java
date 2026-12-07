package by.strimka.helpers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

/**
 * Перехват сообщений log4j2 для сквозных тестов. Аккуратно снимается в close(),
 * чтобы сообщения не попадали в следующие тесты.
 */
public final class LogCapture extends AbstractAppender implements AutoCloseable {

    private final List<String> messages = Collections.synchronizedList(new ArrayList<>());
    private final String loggerName;

    private LogCapture(String loggerName) {
        super("test-capture", null, PatternLayout.createDefaultLayout(), true, new Property[0]);
        this.loggerName = loggerName;
    }

    /** Подключает перехват к указанному логгеру и возвращает его. */
    public static LogCapture attach(String loggerName) {
        LogCapture capture = new LogCapture(loggerName);
        capture.start();
        ((Logger) LogManager.getLogger(loggerName)).addAppender(capture);
        return capture;
    }

    @Override
    public void append(LogEvent event) {
        messages.add(event.getMessage().getFormattedMessage());
    }

    /** Возвращает снимок перехваченных сообщений. */
    public List<String> messages() {
        return List.copyOf(messages);
    }

    @Override
    public void close() {
        ((Logger) LogManager.getLogger(loggerName)).removeAppender(this);
    }
}
