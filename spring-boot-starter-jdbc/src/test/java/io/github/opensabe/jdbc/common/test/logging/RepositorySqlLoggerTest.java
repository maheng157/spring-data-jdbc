package io.github.opensabe.jdbc.common.test.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.github.opensabe.jdbc.common.test.BaseTest;
import io.github.opensabe.jdbc.common.test.common.repository.UserRepository;
import io.github.opensabe.jdbc.common.test.common.service.UserService;
import io.github.opensabe.jdbc.common.test.vo.User;
import io.github.opensabe.jdbc.common.test.vo.UserHis;
import io.github.opensabe.jdbc.core.EnableJdbcRepositories;
import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import io.github.opensabe.jdbc.core.lambda.Weekend;
import io.github.opensabe.jdbc.logging.RepositorySlf4JLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 集成验收：Repository 接口 FQCN 作为 p6spy SQL Logger（opensabe/spring-data-jdbc#2）。
 */
@Import({UserService.class, NestedLoggingService.class})
@EnableJdbcRepositories(basePackageClasses = {UserRepository.class, UserHisLogRepository.class})
public class RepositorySqlLoggerTest extends BaseTest {

    private static final String USER_REPO_PACKAGE = "io.github.opensabe.jdbc.common.test.common.repository";

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserHisLogRepository userHisLogRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private NestedLoggingService nestedLoggingService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ListAppender<ILoggingEvent> userAppender;
    private ListAppender<ILoggingEvent> hisAppender;
    private ListAppender<ILoggingEvent> p6spyAppender;
    private Logger userLog;
    private Logger hisLog;
    private Logger p6spyLog;
    private Logger userPackageLog;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("truncate table t_user");
        jdbcTemplate.update("truncate table t_user_his");

        userLog = (Logger) LoggerFactory.getLogger(UserRepository.class);
        hisLog = (Logger) LoggerFactory.getLogger(UserHisLogRepository.class);
        p6spyLog = (Logger) LoggerFactory.getLogger(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);
        userPackageLog = (Logger) LoggerFactory.getLogger(USER_REPO_PACKAGE);

        userAppender = attach(userLog);
        hisAppender = attach(hisLog);
        p6spyAppender = attach(p6spyLog);

        userLog.setLevel(Level.INFO);
        hisLog.setLevel(Level.INFO);
        p6spyLog.setLevel(Level.INFO);
        userPackageLog.setLevel(null);
    }

    @AfterEach
    void tearDown() {
        detach(userLog, userAppender);
        detach(hisLog, hisAppender);
        detach(p6spyLog, p6spyAppender);
        userLog.setLevel(null);
        hisLog.setLevel(null);
        p6spyLog.setLevel(null);
        userPackageLog.setLevel(null);
        RepositoryLoggingContext.clear();
    }

    @Test
    void queryMethodUsesConcreteRepositoryLogger() {
        userRepository.insertSelective(new User("q1", "n", "e", 1));
        clearAppenders();

        userRepository.selectByIdAndAge("q1", 1);

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(messages(userAppender)).anyMatch(m -> m.toLowerCase().contains("select"));
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void dynamicQueryUsesConcreteRepositoryLogger() {
        userRepository.insertSelective(new User("d1", "n", "e", 2));
        clearAppenders();

        User query = new User();
        query.setId("d1");
        userRepository.selectByDynamic(query);

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void magicQueryUsesBoundRepositoryLogger() {
        userService.insertSelective(new User("m1", "n", "e", 3));
        clearAppenders();

        userService.selectOne("select * from t_user where id = :id limit 1", new User("m1", null, null, null), User.class);

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(messages(userAppender)).anyMatch(m -> m.toLowerCase().contains("select"));
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void magicQuerySelectPageUsesBoundRepositoryLogger() {
        // 至少 2 条 + pageSize=1，避免 PageableExecutionUtils 在首页 content < pageSize 时短路跳过 count
        userService.insertSelective(new User("mp1", "n", "e", 9));
        userService.insertSelective(new User("mp2", "n", "e", 10));
        clearAppenders();

        userService.selectPage("select * from t_user", null, PageRequest.of(0, 1), User.class);

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(messages(userAppender)).anyMatch(m -> m.toLowerCase().contains("select"));
        // content.size() == pageSize 时会强制执行 count SQL，两条都应落在同一 Repository Logger
        assertThat(messages(userAppender).stream().filter(m -> m.toLowerCase().contains("select")).count())
                .isGreaterThanOrEqualTo(2);
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void weekendAndBaseRepositoryMethodsUseConcreteRepositoryLogger() {
        userRepository.insertSelective(new User("w1", "n", "e", 4));
        clearAppenders();

        Weekend<User> weekend = Weekend.of(User.class);
        weekend.weekendCriteria().andEqualTo(User::getId, "w1");
        userRepository.findOne(weekend);
        userRepository.findById("w1");

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(messages(userAppender)).isNotEmpty();
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void updateAffectedRowsUsesRepositoryLogger() {
        clearAppenders();
        userRepository.insertSelective(new User("u1", "n", "e", 5));

        assertThat(loggerNames(userAppender)).containsOnly(UserRepository.class.getName());
        assertThat(messages(userAppender)).anyMatch(m -> m.contains("SQL update affected"));
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void perRepositoryLogLevelOnlySuppressesThatRepository() {
        userRepository.insertSelective(new User("p1", "n", "e", 6));
        userHisLogRepository.insertSelective(new UserHis("p2", "n", "e", 7));
        clearAppenders();

        userLog.setLevel(Level.WARN);

        userRepository.findById("p1");
        userHisLogRepository.findById("p2");

        assertThat(userAppender.list).isEmpty();
        assertThat(loggerNames(hisAppender)).containsOnly(UserHisLogRepository.class.getName());
        assertThat(messages(hisAppender)).isNotEmpty();
    }

    @Test
    void parentPackageLogLevelSuppressesChildRepositoryOnly() {
        userRepository.insertSelective(new User("pkg1", "n", "e", 10));
        userHisLogRepository.insertSelective(new UserHis("pkg2", "n", "e", 11));
        clearAppenders();

        // 子 Logger 显式 INFO 会覆盖父包级别，须先清掉再设父包 WARN
        userLog.setLevel(null);
        userPackageLog.setLevel(Level.WARN);

        userRepository.findById("pkg1");
        userHisLogRepository.findById("pkg2");

        assertThat(userAppender.list).isEmpty();
        assertThat(loggerNames(hisAppender)).containsOnly(UserHisLogRepository.class.getName());
        assertThat(messages(hisAppender)).isNotEmpty();
    }

    @Test
    void nestedRepositoryCallsRestoreOuterContext() {
        userRepository.insertSelective(new User("n1", "n", "e", 8));
        userHisLogRepository.insertSelective(new UserHis("n1", "n", "e", 8));
        clearAppenders();

        nestedLoggingService.nestedLookup("n1");

        // 外层 default 方法内：findById → 内层 his → 再 findById；外层恢复后仍应有 UserRepository 日志
        assertThat(loggerNames(userAppender)).contains(UserRepository.class.getName());
        assertThat(loggerNames(hisAppender)).contains(UserHisLogRepository.class.getName());
        // 外层至少两次 SELECT（嵌套前后各一次 findById），证明内层返回后上下文已恢复
        long userSelects = messages(userAppender).stream()
                .filter(m -> m.toLowerCase().contains("select"))
                .count();
        assertThat(userSelects).isGreaterThanOrEqualTo(2);
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void exceptionDuringRepositoryCallClearsContext() {
        assertThatThrownBy(() -> userRepository.selectFromMissingTable())
                .isInstanceOf(RuntimeException.class);
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void directJdbcFallsBackToP6spyLogger() {
        clearAppenders();

        jdbcTemplate.queryForList("select 1");

        assertThat(loggerNames(p6spyAppender)).containsOnly(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);
        assertThat(userAppender.list).isEmpty();
        assertThat(hisAppender.list).isEmpty();
    }

    private void clearAppenders() {
        userAppender.list.clear();
        hisAppender.list.clear();
        p6spyAppender.list.clear();
    }

    private static List<String> loggerNames(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream().map(ILoggingEvent::getLoggerName).distinct().toList();
    }

    private static List<String> messages(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
    }

    private static ListAppender<ILoggingEvent> attach(Logger log) {
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        log.addAppender(appender);
        return appender;
    }

    private static void detach(Logger log, ListAppender<ILoggingEvent> appender) {
        log.detachAppender(appender);
        appender.stop();
    }
}
