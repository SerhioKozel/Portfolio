package by.strimka.input;

import static by.strimka.helpers.CsvFixtures.HEADER;
import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class CsvInputTest {

    @Test
    @DisplayName("BOM в начале файла пропускается, данные читаются")
    void read_skipsBom() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            byte[] csv = (HEADER + "\n" + VALID_ROW).getBytes(StandardCharsets.UTF_8);
            byte[] withBom = new byte[csv.length + 3];
            withBom[0] = (byte) 0xEF;
            withBom[1] = (byte) 0xBB;
            withBom[2] = (byte) 0xBF;
            System.arraycopy(csv, 0, withBom, 3, csv.length);
            CsvReadResult result = CsvInput.read(new ByteArrayInputStream(withBom));
            assertTrue(result.errors().isEmpty());
            assertEquals(1, result.rows().size());
        });
    }

    @Test
    @DisplayName("Некорректный UTF-8 приводит к исключению, а не к замене символов")
    void read_throws_onMalformedUtf8() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            ByteArrayInputStream source = new ByteArrayInputStream(new byte[] {(byte) 0xFF, 0x41});
            assertThrows(CharacterCodingException.class, () -> CsvInput.read(source));
        });
    }

    @Test
    @DisplayName("Пустой поток даёт ошибку уровня файла")
    void read_reportsEmptyFile() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            CsvReadResult result = CsvInput.read(new ByteArrayInputStream(new byte[0]));
            assertTrue(result.rows().isEmpty());
            assertEquals("файл пуст", result.errors().get(0).message());
        });
    }
}
