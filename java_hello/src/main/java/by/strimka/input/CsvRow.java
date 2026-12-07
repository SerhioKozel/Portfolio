package by.strimka.input;

/**
 * Строка CSV после разбора. Значения хранятся в типах-обёртках:
 * null означает «значение не прочитано или пустое», а 0 — настоящий ноль.
 * С примитивами эти случаи не различить.
 */
public final class CsvRow {

    private final long lineNumber;
    private final String teamName;
    private final String purpose;
    private final String criticality;
    private final Integer month;
    private final Integer year;
    private final Integer prodBugs;
    private final Integer closedTasks;
    private final Integer testBugs;
    private final Double testingTime;
    private final Double leadTime;
    private final Double changesLeadTime;
    private final Integer releases;
    private final Integer failures;
    private final Double mttr;

    /**
     * Создаёт неизменяемую строку CSV после разбора.
     */
    public CsvRow(long lineNumber, String teamName, String purpose, String criticality,
                  Integer month, Integer year, Integer prodBugs, Integer closedTasks,
                  Integer testBugs, Double testingTime, Double leadTime, Double changesLeadTime,
                  Integer releases, Integer failures, Double mttr) {
        this.lineNumber = lineNumber;
        this.teamName = teamName;
        this.purpose = purpose;
        this.criticality = criticality;
        this.month = month;
        this.year = year;
        this.prodBugs = prodBugs;
        this.closedTasks = closedTasks;
        this.testBugs = testBugs;
        this.testingTime = testingTime;
        this.leadTime = leadTime;
        this.changesLeadTime = changesLeadTime;
        this.releases = releases;
        this.failures = failures;
        this.mttr = mttr;
    }

    public long getLineNumber() {
        return lineNumber;
    }

    public String getTeamName() {
        return teamName;
    }

    public String getPurpose() {
        return purpose;
    }

    public String getCriticality() {
        return criticality;
    }

    public Integer getMonth() {
        return month;
    }

    public Integer getYear() {
        return year;
    }

    public Integer getProdBugs() {
        return prodBugs;
    }

    public Integer getClosedTasks() {
        return closedTasks;
    }

    public Integer getTestBugs() {
        return testBugs;
    }

    public Double getTestingTime() {
        return testingTime;
    }

    public Double getLeadTime() {
        return leadTime;
    }

    public Double getChangesLeadTime() {
        return changesLeadTime;
    }

    public Integer getReleases() {
        return releases;
    }

    public Integer getFailures() {
        return failures;
    }

    public Double getMttr() {
        return mttr;
    }
}
