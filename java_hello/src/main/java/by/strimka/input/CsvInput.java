package by.strimka.input;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Чтение CSV из потока: строгий UTF-8 и пропуск BOM. Общая точка входа для CLI и REST,
 * чтобы оба режима одинаково реагировали на кодировку.
 */
public final class CsvInput {

    // BOM — невидимый символ в начале файла, который Excel добавляет к CSV в UTF-8.
    // Если его не убрать, первое имя колонки не совпадёт с ожидаемым.
    private static final char BOM = '\uFEFF';

    private CsvInput() {
    }

    /**
     * Читает CSV из потока. Некорректная кодировка приводит к {@link IOException},
     * а не к молчаливой замене символов. Поток закрывается вместе с чтением.
     */
    public static CsvReadResult read(InputStream source) throws IOException {
        // Decoder по умолчанию заменяет некорректные байты, поэтому режим REPORT задаётся явно.
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source, decoder))) {
            skipBom(reader);
            return CsvReader.read(reader);
        }
    }

    /**
     * Пропускает BOM в начале потока. Если первый символ не BOM, возвращаем позицию назад,
     * чтобы его не потерять.
     */
    private static void skipBom(BufferedReader reader) throws IOException {
        reader.mark(1);
        if (reader.read() != BOM) {
            reader.reset();
        }
    }
}
