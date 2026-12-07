package by.strimka.helpers;

/**
 * Единый источник тестовых CSV-строк. Если схема CSV изменится, правится только этот класс.
 */
public final class CsvFixtures {

    public static final String HEADER = "month;year;teamName;purpose;criticality;prodBugs;closedTasks;testBugs;"
            + "testingTime;leadTime;changesLeadTime;releases;failures;mttr";

    /** Корректная строка команды Payments за 9/2026. */
    public static final String VALID_ROW = "9;2026;Payments;Платежи;BestEfforts;5;100;30;200;1000;50;40;1;30";

    private CsvFixtures() {
    }

    /** Строка команды «Bad» за указанный месяц 2026 года: все метрики провалены. */
    public static String badRow(int month) {
        return month + ";2026;Bad;Тест;BestEfforts;50;100;90;900;1000;200;10;5;3000";
    }

    /** Полный CSV: заголовок и строки данных через перевод строки. */
    public static String csv(String... rows) {
        return HEADER + "\n" + String.join("\n", rows);
    }
}
