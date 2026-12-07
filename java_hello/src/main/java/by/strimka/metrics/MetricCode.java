package by.strimka.metrics;

/**
 * Коды метрик. Имена попадают в JSON-отчёт через name(), поэтому переименование
 * константы меняет формат отчёта.
 */
public enum MetricCode {

    PROD_BUGS_SHARE("Доля багов Прода"),
    TEST_BUGS_SHARE("Доля багов из тестирования"),
    PROD_BUGS_LEAK("Протекание дефектов на прод"),
    TESTING_CYCLE_TIME("Testing Cycle Time"),
    CHANGES_LEAD_TIME("Changes Lead Time"),
    CHANGE_FAILURE_RATE("Change Failure Rate"),
    DEPLOYMENT_RATE("Deployment Rate"),
    MTTR("MTTR");

    private final String title;

    MetricCode(String title) {
        this.title = title;
    }

    /**
     * Название для вывода.
     */
    public String title() {
        return title;
    }
}
