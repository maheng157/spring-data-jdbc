package io.github.opensabe.jdbc.common.test.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.github.opensabe.jdbc.common.test.BaseTest;
import io.github.opensabe.jdbc.common.test.common.repository.UserRepository;
import io.github.opensabe.jdbc.common.test.common.service.UserService;
import io.github.opensabe.jdbc.common.test.vo.User;
import io.github.opensabe.jdbc.core.EnableJdbcRepositories;
import io.github.opensabe.jdbc.core.lambda.Weekend;
import io.github.opensabe.jdbc.logging.RepositorySlf4JLogger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 集成验收：Repository 接口 FQCN 作为 p6spy SQL Logger（opensabe/spring-data-jdbc#2）。
 */
@Import({UserService.class, NestedLoggingService.class})
@EnableJdbcRepositories(basePackageClasses = {UserRepository.class, OrderRepository.class})
public class RepositorySqlLoggerTest extends BaseTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private NestedLoggingService nestedLoggingService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private ListAppender<ILoggingEvent> userAppender;
    private ListAppender<ILoggingEvent> orderAppender;
    private ListAppender<ILoggingEvent> p6spyAppender;
    private Logger userLog;
    private Logger orderLog;
    private Logger p6spyLog;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("truncate table t_user");

        userLog = (Logger) LoggerFactory.getLogger(UserRepository.class);
        orderLog = (Logger) LoggerFactory.getLogger(OrderRepository.class);
        p6spyLog = (Logger) LoggerFactory.getLogger(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);

        userAppender = attach(userLog);
        orderAppender = attach(orderLog);
        p6spyAppender = attach(p6spyLog);

        userLog.setLevel(Level.INFO);
        orderLog.setLevel(Level.INFO);
        p6spyLog.setLevel(Level.INFO);
    }

    @AfterEach
    void tearDown() {
        detach(userLog, userAppender);
        detach(orderLog, orderAppender);
        detach(p6spyLog, p6spyAppender);
        userLog.setLevel(null);
        orderLog.setLevel(null);
        p6spyLog.setLevel(null);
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
        orderRepository.insertSelective(new User("p2", "n", "e", 7));
        clearAppenders();

        userLog.setLevel(Level.WARN);

        userRepository.findById("p1");
        orderRepository.findById("p2");

        assertThat(userAppender.list).isEmpty();
        assertThat(loggerNames(orderAppender)).containsOnly(OrderRepository.class.getName());
        assertThat(messages(orderAppender)).isNotEmpty();
    }

    @Test
    void nestedRepositoryCallsRestoreOuterContext() {
        userRepository.insertSelective(new User("n1", "n", "e", 8));
        clearAppenders();

        nestedLoggingService.nestedLookup("n1");

        assertThat(loggerNames(userAppender)).contains(UserRepository.class.getName());
        assertThat(loggerNames(orderAppender)).contains(OrderRepository.class.getName());
    }

    @Test
    void directJdbcFallsBackToP6spyLogger() {
        clearAppenders();

        jdbcTemplate.queryForList("select 1");

        assertThat(loggerNames(p6spyAppender)).containsOnly(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);
        assertThat(userAppender.list).isEmpty();
        assertThat(orderAppender.list).isEmpty();
    }

    private void clearAppenders() {
        userAppender.list.clear();
        orderAppender.list.clear();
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
