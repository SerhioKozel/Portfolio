package by.strimka.helpers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Файловые операции для тестов. Проверок здесь нет: только копирование, запись и чтение.
 * IOException оборачивается в непроверяемое, потому что методы вызываются из шагов Allure и тестов.
 */
public final class TestFiles {

    private TestFiles() {
    }

    /** Копирует файл в папку, сохраняя имя исходного файла. */
    public static Path copyTo(Path source, Path targetDir) {
        Path target = targetDir.resolve(source.getFileName());
        try {
            Files.copy(source, target);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return target;
    }

    /** Пишет текст в UTF-8 в файл с указанным именем внутри папки. */
    public static Path writeTo(Path targetDir, String name, String content) {
        Path target = targetDir.resolve(name);
        try {
            Files.writeString(target, content);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return target;
    }

    /** Пишет сырые байты, нужно для проверок кодировки. */
    public static Path writeBytesTo(Path targetDir, String name, byte[] bytes) {
        Path target = targetDir.resolve(name);
        try {
            Files.write(target, bytes);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return target;
    }

    /** Читает текст файла в UTF-8. */
    public static String readText(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** Читает JSON-файл в дерево узлов. */
    public static JsonNode readJson(Path file) {
        try {
            return new ObjectMapper().readTree(file.toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
