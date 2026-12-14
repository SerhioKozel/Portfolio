package by.strimka.web.service;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.storage.MetricPeriodRecord;
import by.strimka.storage.MetricPeriodRepository;
import by.strimka.storage.TeamRecord;
import by.strimka.storage.TeamRepository;
import by.strimka.web.dto.FieldErrorDto;
import by.strimka.web.dto.PeriodRequest;
import by.strimka.web.dto.PeriodResponse;
import by.strimka.web.dto.PeriodUpdateRequest;
import by.strimka.web.dto.TeamDetailResponse;
import by.strimka.web.dto.TeamRequest;
import by.strimka.web.dto.TeamResponse;
import by.strimka.web.exception.ConflictException;
import by.strimka.web.exception.InvalidApiDataException;
import by.strimka.web.exception.ResourceNotFoundException;
import by.strimka.web.validation.MetricRequestValidator;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRUD-операции команд и их периодов. Проверка полей общая с CSV, конфликты уникальных
 * индексов PostgreSQL переводятся в {@link ConflictException}.
 */
@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final MetricPeriodRepository periodRepository;
    private final MetricRequestValidator validator;

    /**
     * Создаёт сервис поверх репозиториев и валидатора API.
     */
    public TeamService(TeamRepository teamRepository, MetricPeriodRepository periodRepository,
                       MetricRequestValidator validator) {
        this.teamRepository = teamRepository;
        this.periodRepository = periodRepository;
        this.validator = validator;
    }

    /**
     * Возвращает все команды в порядке названия.
     */
    @Transactional(readOnly = true)
    public List<TeamResponse> list() {
        return teamRepository.findAll().stream().map(TeamResponse::from).toList();
    }

    /**
     * Возвращает команду с её периодами.
     */
    @Transactional(readOnly = true)
    public TeamDetailResponse get(long id) {
        TeamRecord team = findTeam(id);
        return TeamDetailResponse.from(team, periodRepository.findByTeamId(id));
    }

    /**
     * Создаёт команду. Занятое название даёт {@link ConflictException}.
     */
    @Transactional
    public TeamResponse create(TeamRequest request) {
        MetricRequestValidator.requireEmpty(validator.validateTeam(request));
        String name = trimmed(request.name());
        String purpose = trimmed(request.purpose());
        if (teamRepository.findByName(name).isPresent()) {
            throw new ConflictException("команда с названием «" + name + "» уже существует");
        }
        try {
            long id = teamRepository.insert(name, purpose, criticality(request.criticality()));
            return TeamResponse.from(findTeam(id));
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("команда с названием «" + name + "» уже существует");
        }
    }

    /**
     * Изменяет команду. Переименование в занятое название даёт {@link ConflictException}.
     */
    @Transactional
    public TeamResponse update(long id, TeamRequest request) {
        findTeam(id);
        MetricRequestValidator.requireEmpty(validator.validateTeam(request));
        String name = trimmed(request.name());
        String purpose = trimmed(request.purpose());
        teamRepository.findByName(name)
                .filter(other -> other.id() != id)
                .ifPresent(other -> {
                    throw new ConflictException("команда с названием «" + name + "» уже существует");
                });
        try {
            if (!teamRepository.update(id, name, purpose, criticality(request.criticality()))) {
                throw notFound(id);
            }
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("команда с названием «" + name + "» уже существует");
        }
        return TeamResponse.from(findTeam(id));
    }

    /**
     * Удаляет команду и каскадно её периоды.
     */
    @Transactional
    public void delete(long id) {
        if (!teamRepository.delete(id)) {
            throw notFound(id);
        }
    }

    /**
     * Возвращает периоды команды в порядке месяцев.
     */
    @Transactional(readOnly = true)
    public List<PeriodResponse> listPeriods(long teamId) {
        findTeam(teamId);
        return periodRepository.findByTeamId(teamId).stream().map(PeriodResponse::from).toList();
    }

    /**
     * Создаёт период команды. Существующий период даёт {@link ConflictException}.
     */
    @Transactional
    public PeriodResponse createPeriod(long teamId, PeriodRequest request) {
        MetricRequestValidator.requireEmpty(validator.validateNewPeriod(request));
        TeamRecord team = findTeam(teamId);
        PeriodRecord record = periodRecord(team, request);
        if (periodRepository.findByTeamIdAndPeriod(teamId, record.year(), record.month()).isPresent()) {
            throw periodConflict(record);
        }
        try {
            periodRepository.insert(teamId, record);
        } catch (DataIntegrityViolationException exception) {
            throw periodConflict(record);
        }
        return PeriodResponse.from(findPeriod(teamId, record.year(), record.month()));
    }

    /**
     * Заменяет метрики существующего периода. Отсутствующий период даёт 404.
     */
    @Transactional
    public PeriodResponse updatePeriod(long teamId, int year, int month, PeriodUpdateRequest request) {
        MetricRequestValidator.requireEmpty(validator.validatePathPeriod(year, month));
        MetricRequestValidator.requireEmpty(validator.validatePeriodValues(request));
        TeamRecord team = findTeam(teamId);
        PeriodRecord record = periodRecord(team, year, month, request);
        if (!periodRepository.update(teamId, record)) {
            throw periodNotFound(teamId, year, month);
        }
        return PeriodResponse.from(findPeriod(teamId, year, month));
    }

    /**
     * Удаляет период команды. Отсутствующий период даёт 404.
     */
    @Transactional
    public void deletePeriod(long teamId, int year, int month) {
        MetricRequestValidator.requireEmpty(validator.validatePathPeriod(year, month));
        findTeam(teamId);
        if (!periodRepository.delete(teamId, year, month)) {
            throw periodNotFound(teamId, year, month);
        }
    }

    private TeamRecord findTeam(long id) {
        return teamRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private MetricPeriodRecord findPeriod(long teamId, int year, int month) {
        return periodRepository.findByTeamIdAndPeriod(teamId, year, month)
                .orElseThrow(() -> periodNotFound(teamId, year, month));
    }

    private static ResourceNotFoundException notFound(long id) {
        return new ResourceNotFoundException("команда " + id + " не найдена");
    }

    private static ResourceNotFoundException periodNotFound(long teamId, int year, int month) {
        return new ResourceNotFoundException(
                "период " + month + "/" + year + " у команды " + teamId + " не найден");
    }

    private static ConflictException periodConflict(PeriodRecord record) {
        return new ConflictException(
                "период " + record.month() + "/" + record.year() + " уже существует");
    }

    private static Criticality criticality(String raw) {
        return Criticality.fromCsv(trimmed(raw))
                .orElseThrow(() -> new InvalidApiDataException(List.of(
                        new FieldErrorDto("criticality", "недопустимая критичность"))));
    }

    private static String trimmed(String value) {
        return value == null ? "" : value.trim();
    }

    private static PeriodRecord periodRecord(TeamRecord team, PeriodRequest request) {
        return periodRecord(team,
                integer(request.year(), "year"),
                integer(request.month(), "month"),
                request.prodBugs(), request.closedTasks(), request.testBugs(), request.testingTime(),
                request.leadTime(), request.changesLeadTime(), request.releases(), request.failures(),
                request.mttr());
    }

    private static PeriodRecord periodRecord(TeamRecord team, int year, int month,
                                             PeriodUpdateRequest request) {
        return periodRecord(team, year, month, request.prodBugs(), request.closedTasks(),
                request.testBugs(), request.testingTime(), request.leadTime(),
                request.changesLeadTime(), request.releases(), request.failures(), request.mttr());
    }

    private static PeriodRecord periodRecord(TeamRecord team, int year, int month, BigDecimal prodBugs,
                                             BigDecimal closedTasks, BigDecimal testBugs,
                                             BigDecimal testingTime, BigDecimal leadTime,
                                             BigDecimal changesLeadTime, BigDecimal releases,
                                             BigDecimal failures, BigDecimal mttr) {
        return new PeriodRecord(year, month, team.name(), team.purpose(), team.criticality(),
                integer(prodBugs, "prodBugs"), integer(closedTasks, "closedTasks"),
                integer(testBugs, "testBugs"), testingTime.doubleValue(), leadTime.doubleValue(),
                changesLeadTime.doubleValue(), integer(releases, "releases"),
                integer(failures, "failures"), mttr.doubleValue());
    }

    private static int integer(BigDecimal value, String field) {
        try {
            return value.intValueExact();
        } catch (ArithmeticException exception) {
            throw new InvalidApiDataException(List.of(
                    new FieldErrorDto(field, "ожидалось целое число")));
        }
    }
}
