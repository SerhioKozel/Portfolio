package by.strimka.evaluation;

import by.strimka.domain.PeriodRecord;
import by.strimka.domain.Team;
import by.strimka.metrics.Metric;
import by.strimka.metrics.MetricCatalog;
import by.strimka.metrics.MetricCode;
import by.strimka.metrics.MetricLevel;
import by.strimka.metrics.dora.ChangeFailureRate;
import by.strimka.metrics.dora.ChangesLeadTime;
import by.strimka.metrics.dora.DeploymentRate;
import by.strimka.metrics.dora.MttrCalculator;
import by.strimka.metrics.dora.TestingCycleTime;
import by.strimka.metrics.quality.ProdBugsLeakMetric;
import by.strimka.metrics.quality.ProdBugsMetric;
import by.strimka.metrics.quality.QualityMetric;
import by.strimka.metrics.quality.TestBugsMetric;
import java.io.Closeable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.DoubleFunction;

/**
 * Оценка команд: группировка записей по команде, расчёт каждого месяца, итоговый результат.
 *
 * <p>Экземпляр владеет пулом потоков: пул создаётся в конструкторе, {@link #close()} перестаёт принимать задачи.
 * Использовать экземпляр нужно в try-with-resources. Методы без состояния (расчёт месяца и команды)
 * остаются статическими: у них нет ресурсов, которые надо закрывать.
 */
public final class TeamEvaluator implements Closeable {

    private final ExecutorService pool;

    /**
     * Создаёт пул. Потоки появляются при отправке задач, а не здесь, поэтому конструктор не запускает
     * фоновую работу. Размер пула равен числу ядер: расчёт вычислительный (CPU-bound), и для него
     * виртуальные потоки не нужны. Если команд меньше ядер, ThreadPoolExecutor создаст только нужное число потоков.
     * Потоки демонические: забытый close() не мешает завершению JVM.
     */
    public TeamEvaluator() {
        this.pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(), runnable -> {
            Thread thread = new Thread(runnable, "team-evaluator");
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Считает команды в пуле этого экземпляра. Результат идёт в порядке команд во входе.
     * После {@link #close()} вызов бросает {@link java.util.concurrent.RejectedExecutionException}.
     */
    public List<QualityEntry> evaluateAll(List<PeriodRecord> records) {
        return evaluateTeams(groupByTeam(records));
    }

    /**
     * Перестаёт принимать новые задачи. Уже отправленные задачи доработают, и вызывающий поток, который ждёт
     * их результаты, получит ответ. shutdownNow здесь нельзя: он сбрасывает очередь, и Future этих задач
     * никогда не завершатся, а вызывающий поток зависнет.
     * Не вызывайте pool.close(): ExecutorService.close() (Java 19+) ждёт задачи без ограничения по времени.
     */
    @Override
    public void close() {
        pool.shutdown();
    }

    // Группирует записи по команде. LinkedHashMap сохраняет порядок первого появления команды во входе,
    // поэтому отчёт идёт в том же порядке, что и CSV.
    private static List<List<PeriodRecord>> groupByTeam(List<PeriodRecord> records) {
        Map<String, List<PeriodRecord>> byTeam = new LinkedHashMap<>();
        for (PeriodRecord record : records) {
            byTeam.computeIfAbsent(record.teamName(), name -> new ArrayList<>()).add(record);
        }
        return new ArrayList<>(byTeam.values());
    }

    // Отправляет расчёт каждой команды в пул и собирает результаты в порядке команд.
    // Future собираются в порядке появления команд во входе, поэтому порядок не зависит от скорости задач.
    // Пустой список команд ничего не отправляет и возвращает пустой результат.
    // Таймаута нет: расчёт чистый, в памяти, и не ждёт внешних систем. Если первая задача упала,
    // остальные отменяются в finally: иначе они занимали бы потоки общего пула.
    private List<QualityEntry> evaluateTeams(List<List<PeriodRecord>> teams) {
        List<Future<QualityEntry>> futures = new ArrayList<>();
        try {
            for (List<PeriodRecord> teamRecords : teams) {
                futures.add(pool.submit(() -> evaluateTeam(teamRecords)));
            }
            List<QualityEntry> entries = new ArrayList<>();
            for (Future<QualityEntry> future : futures) {
                entries.add(future.get());
            }
            return entries;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("расчёт команд прерван", exception);
        } catch (ExecutionException exception) {
            // Ошибка внутри задачи приходит обёрнутой: отдаём исходное непроверяемое исключение, если оно есть.
            if (exception.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("расчёт команды завершился с ошибкой", exception);
        } finally {
            // cancel для уже завершённых Future ничего не делает, поэтому отменяем все без проверки.
            futures.forEach(future -> future.cancel(true));
        }
    }

    /**
     * Считает итог по одной команде.
     * Записи сортируются по году и месяцу, потому что вход может идти в любом порядке.
     */
    public static QualityEntry evaluateTeam(List<PeriodRecord> teamRecords) {
        // Вход может идти в произвольном порядке, поэтому месяцы сортируются по году и месяцу.
        List<PeriodRecord> sorted = new ArrayList<>(teamRecords);
        sorted.sort(Comparator.comparingInt(PeriodRecord::year)
                .thenComparingInt(PeriodRecord::month));

        List<PeriodScore> months = new ArrayList<>();
        for (PeriodRecord record : sorted) {
            months.add(evaluatePeriod(record));
        }
        // Команда берётся из первой записи. Валидатор проверяет, что у всех месяцев
        // название, назначение и критичность совпадают.
        PeriodRecord first = sorted.get(0);
        Team team = new Team(first.teamName(), first.purpose(), first.criticality());
        return new QualityEntry(team, QualityResult.of(months));
    }

    /**
     * Считает все метрики одного месяца. Порядок добавления задаёт порядок метрик в отчёте.
     */
    public static PeriodScore evaluatePeriod(PeriodRecord record) {
        List<Metric> metrics = new ArrayList<>();

        // Метрики качества: доли считаются от закрытых задач, протекание — от всех багов периода.
        metrics.add(quality(MetricCode.PROD_BUGS_SHARE,
                new ProdBugsMetric(record.prodBugs(), record.closedTasks())));
        metrics.add(quality(MetricCode.TEST_BUGS_SHARE,
                new TestBugsMetric(record.testBugs(), record.closedTasks())));
        metrics.add(quality(MetricCode.PROD_BUGS_LEAK,
                new ProdBugsLeakMetric(record.prodBugs(), record.testBugs())));

        // Метрики DORA: сначала считаем значение, затем проверяем его по порогу.
        // Значение сохраняется в результате, чтобы попасть в отчёт.
        TestingCycleTime testingCycleTime = new TestingCycleTime();
        double testingPercent = testingCycleTime.calculate(record.leadTime(), record.testingTime());
        metrics.add(result(MetricCode.TESTING_CYCLE_TIME,
                levelOf(testingPercent, testingCycleTime::checkSla), testingPercent));

        ChangesLeadTime changesLeadTime = new ChangesLeadTime();
        metrics.add(result(MetricCode.CHANGES_LEAD_TIME,
                levelOf(record.changesLeadTime(), changesLeadTime::checkSla), record.changesLeadTime()));

        ChangeFailureRate changeFailureRate = new ChangeFailureRate();
        double failurePercent = changeFailureRate.calculate(record.releases(), record.failures());
        metrics.add(result(MetricCode.CHANGE_FAILURE_RATE,
                levelOf(failurePercent, changeFailureRate::checkSla), failurePercent));

        DeploymentRate deploymentRate = new DeploymentRate();
        double releasesPerDay = deploymentRate.calculate(record.releases());
        metrics.add(result(MetricCode.DEPLOYMENT_RATE,
                levelOf(releasesPerDay, deploymentRate::checkSla), releasesPerDay));

        MttrCalculator mttr = new MttrCalculator();
        metrics.add(result(MetricCode.MTTR, levelOf(record.mttr(), mttr::checkSla), record.mttr()));

        return PeriodScore.of(record.year(), record.month(), metrics);
    }

    // Неопределённое или non-finite значение не сравнивается с порогом: уровень UNDEFINED.
    private static MetricLevel levelOf(double value, DoubleFunction<MetricLevel> sla) {
        return !Double.isFinite(value) ? MetricLevel.UNDEFINED : sla.apply(value);
    }

    // Уровень метрики качества уже известен из QualityMetric.level().
    private static Metric quality(MetricCode code, QualityMetric metric) {
        return result(code, metric.level(), metric.value());
    }

    // Категория и вес берутся из каталога, поэтому калькуляторы не знают про веса.
    private static Metric result(MetricCode code, MetricLevel level, double value) {
        MetricCatalog.Definition definition = MetricCatalog.get(code);
        return new Metric(code, definition.category(), definition.weight(), level, value);
    }
}
