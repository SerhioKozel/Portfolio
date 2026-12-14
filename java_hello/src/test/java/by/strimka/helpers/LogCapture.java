package by.strimka.helpers;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;

/**
 * Перехват сообщений log4j2 для сквозных тестов. Аккуратно снимается в close(),
 * чтобы сообщения не попадали в следующие тесты.
 * Spring Boot при старте тестового контекста заново читает log4j2.xml и заменяет
 * конфигурацию, из-за чего добавленный вручную appender пропадает. Поэтому appender
 * возвращается на место после каждого изменения конфигурации.
 */
public final class LogCapture extends AbstractAppender implements AutoCloseable {

    // Параллельные тесты не должны перетирать appender'ы друг друга по имени.
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private final List<String> messages = Collections.synchronizedList(new ArrayList<>());
    private final String loggerName;
    private final LoggerContext context;
    private final PropertyChangeListener reconfiguration = this::onConfigurationChange;
    private volatile boolean closed;

    private LogCapture(String loggerName) {
        super("test-capture-" + SEQUENCE.incrementAndGet(), null,
                PatternLayout.createDefaultLayout(), true, new Property[0]);
        this.loggerName = loggerName;
        this.context = (LoggerContext) LogManager.getContext(false);
    }

    /** Подключает перехват к указанному логгеру и возвращает его. */
    public static LogCapture attach(String loggerName) {
        LogCapture capture = new LogCapture(loggerName);
        capture.start();
        capture.attachToLogger();
        capture.context.addPropertyChangeListener(capture.reconfiguration);
        return capture;
    }

    // Новая конфигурация log4j2 не содержит программно добавленный appender — добавляем снова.
    private void onConfigurationChange(PropertyChangeEvent event) {
        if (!closed && LoggerContext.PROPERTY_CONFIG.equals(event.getPropertyName())) {
            attachToLogger();
        }
    }

    private void attachToLogger() {
        // Старая конфигурация останавливает свои appender'ы, поэтому запускаем при необходимости.
        if (!isStarted()) {
            start();
        }
        ((Logger) LogManager.getLogger(loggerName)).addAppender(this);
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
        closed = true;
        context.removePropertyChangeListener(reconfiguration);
        ((Logger) LogManager.getLogger(loggerName)).removeAppender(this);
    }
}
