package by.strimka.input;

import com.opencsv.CSVParserBuilder;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.exceptions.CsvMalformedLineException;
import com.opencsv.exceptions.CsvValidationException;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Разбор CSV в CsvRow. На неверных данных не бросает исключение: все ошибки собираются
 * в CsvReadResult, чтобы пользователь увидел их разом. IOException — только при сбое самого Reader.
 */
public final class CsvReader {

    // Разделитель колонок — точка с запятой, как в формате входа.
    private static final char SEPARATOR = ';';

    // Допустимая форма дробного числа: необязательный минус, целая часть, необязательная дробная часть через точку.
    // Регулярное выражение нужно, потому что Double.parseDouble принимает 200d, 1f, 0x1p3, 1e3, +5, NaN.
    private static final Pattern DECIMAL = Pattern.compile("-?\\d+(\\.\\d+)?");

    // Integer.valueOf принимает знак «+», но форма целых в CSV должна совпадать с формой дробных.
    private static final Pattern INTEGER = Pattern.compile("-?\\d+");

    private CsvReader() {
    }

    /**
     * Читает заголовок, затем строки данных.
     * Пустые строки пропускаются. Строка с неверным числом полей — ошибка.
     */
    public static CsvReadResult read(Reader source) throws IOException {
        List<CsvRow> rows = new ArrayList<>();
        List<CsvReadError> errors = new ArrayList<>();

        try (CSVReader csv = new CSVReaderBuilder(source)
                .withCSVParser(new CSVParserBuilder().withSeparator(SEPARATOR).build())
                .build()) {

            // Без заголовка нельзя сопоставить значения с колонками, поэтому дальше идти нет смысла.
            String[] header = nextRecord(csv, errors);
            if (header == null) {
                // Если чтение остановилось из-за ошибки формата, она уже записана в errors.
                if (errors.isEmpty()) {
                    errors.add(new CsvReadError(0, null, "файл пуст"));
                }
                return new CsvReadResult(rows, errors);
            }

            // Если заголовок содержит ошибки, строки данных не разбираем: их значения некуда сопоставить.
            Map<String, Integer> index = indexHeader(header, errors);
            if (!errors.isEmpty()) {
                return new CsvReadResult(rows, errors);
            }

            // Номер строки берётся через getLinesRead(), а не через счётчик записей:
            // значение в кавычках может занимать несколько физических строк.
            String[] values;
            while ((values = nextRecord(csv, errors)) != null) {
                long line = csv.getLinesRead();
                // Пустая строка (например, в конце файла) — не ошибка, просто пропускаем.
                if (values.length == 1 && values[0].isBlank()) {
                    continue;
                }
                if (values.length != header.length) {
                    errors.add(new CsvReadError(line, null,
                            "ожидалось полей " + header.length + ", получено " + values.length));
                }
                // Строка с ошибкой тоже попадает в rows: валидатор исключит её команду из оценки.
                // Недостающие поля становятся null, лишние игнорируются по именам колонок.
                rows.add(toRow(line, values, index, errors));
            }
        }
        return new CsvReadResult(rows, errors);
    }

    /**
     * Читает следующую запись. Ошибка значения уровня записи (CsvValidationException) записывается
     * в список ошибок, и чтение продолжается со следующей записи.
     * Незакрытая кавычка (CsvMalformedLineException) записывается как ошибка, после чего возвращается null:
     * OpenCSV возвращает обрывок записи и снова выбрасывает исключение, поэтому надёжно дочитать
     * файл нельзя — чтение прекращается.
     */
    private static String[] nextRecord(CSVReader csv, List<CsvReadError> errors) throws IOException {
        while (true) {
            try {
                return csv.readNext();
            } catch (CsvValidationException exception) {
                errors.add(new CsvReadError(csv.getLinesRead(), null, exception.getMessage()));
            } catch (CsvMalformedLineException exception) {
                errors.add(new CsvReadError(csv.getLinesRead(), null, "незакрытые кавычки"));
                return null;
            }
        }
    }

    /**
     * Строит соответствие «имя колонки → позиция». Порядок колонок во входе может отличаться
     * от CsvColumns.NAMES, поэтому значения ищутся по имени, а не по позиции.
     */
    private static Map<String, Integer> indexHeader(String[] header, List<CsvReadError> errors) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < header.length; i++) {
            String name = header[i].trim();
            if (!CsvColumns.NAMES.contains(name)) {
                errors.add(new CsvReadError(0, null, "неизвестная колонка «" + name + "»"));
            } else if (index.put(name, i) != null) {
                errors.add(new CsvReadError(0, null, "колонка «" + name + "» повторяется"));
            }
        }
        // Проверяем, что все обязательные колонки присутствуют.
        for (String column : CsvColumns.NAMES) {
            if (!index.containsKey(column)) {
                errors.add(new CsvReadError(0, null, "отсутствует обязательная колонка «" + column + "»"));
            }
        }
        return index;
    }

    /**
     * Превращает значения строки в CsvRow. Строка возвращается всегда: поля с ошибкой равны null,
     * сами ошибки уже добавлены в errors.
     */
    private static CsvRow toRow(long line, String[] values, Map<String, Integer> index,
                                List<CsvReadError> errors) {
        // Ошибки строки собираем отдельно, затем добавляем в общий список.
        List<CsvReadError> rowErrors = new ArrayList<>();
        String teamName = text(values, index, "teamName");
        String purpose = text(values, index, "purpose");
        String criticality = text(values, index, "criticality");
        Integer month = integer(line, values, index, "month", rowErrors);
        Integer year = integer(line, values, index, "year", rowErrors);
        Integer prodBugs = integer(line, values, index, "prodBugs", rowErrors);
        Integer closedTasks = integer(line, values, index, "closedTasks", rowErrors);
        Integer testBugs = integer(line, values, index, "testBugs", rowErrors);
        Double testingTime = decimal(line, values, index, "testingTime", rowErrors);
        Double leadTime = decimal(line, values, index, "leadTime", rowErrors);
        Double changesLeadTime = decimal(line, values, index, "changesLeadTime", rowErrors);
        Integer releases = integer(line, values, index, "releases", rowErrors);
        Integer failures = integer(line, values, index, "failures", rowErrors);
        Double mttr = decimal(line, values, index, "mttr", rowErrors);
        errors.addAll(rowErrors);
        return new CsvRow(line, teamName, purpose, criticality, month, year, prodBugs, closedTasks,
                testBugs, testingTime, leadTime, changesLeadTime, releases, failures, mttr);
    }

    /**
     * Значение колонки без пробелов по краям. Пустая строка становится null:
     * отсутствующее значение обрабатывает валидатор.
     */
    private static String text(String[] values, Map<String, Integer> index, String column) {
        int position = index.get(column);
        if (position >= values.length) {
            return null;
        }
        String raw = values[position].trim();
        return raw.isEmpty() ? null : raw;
    }

    /**
     * Целое число. При ошибке формата добавляет ошибку в errors и возвращает null.
     */
    private static Integer integer(long line, String[] values, Map<String, Integer> index,
                                   String column, List<CsvReadError> errors) {
        String raw = text(values, index, column);
        if (raw == null) {
            return null;
        }
        if (!INTEGER.matcher(raw).matches()) {
            errors.add(new CsvReadError(line, column,
                    "ожидалось целое число, получено «" + raw + "»"));
            return null;
        }
        try {
            return Integer.valueOf(raw);
        } catch (NumberFormatException exception) {
            errors.add(new CsvReadError(line, column,
                    "ожидалось целое число, получено «" + raw + "»"));
            return null;
        }
    }

    /**
     * Дробное число. При ошибке добавляет ошибку в errors и возвращает null.
     * Запятая отвергается отдельным сообщением: Double.parseDouble её не принимает,
     * а общее сообщение «ожидалось число» было бы менее понятным.
     */
    private static Double decimal(long line, String[] values, Map<String, Integer> index,
                                  String column, List<CsvReadError> errors) {
        String raw = text(values, index, column);
        if (raw == null) {
            return null;
        }
        if (raw.contains(",")) {
            errors.add(new CsvReadError(line, column,
                    "используйте точку, получено «" + raw + "»"));
            return null;
        }
        if (!DECIMAL.matcher(raw).matches()) {
            errors.add(new CsvReadError(line, column, "ожидалось число, получено «" + raw + "»"));
            return null;
        }
        // Форма уже проверена регулярным выражением, поэтому parseDouble не бросит исключение.
        double value = Double.parseDouble(raw);
        // Очень длинная запись даёт бесконечность, для метрик она недопустима.
        if (!Double.isFinite(value)) {
            errors.add(new CsvReadError(line, column,
                    "ожидалось конечное число, получено «" + raw + "»"));
            return null;
        }
        return value;
    }
}
