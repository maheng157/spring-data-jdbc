package io.github.opensabe.jdbc.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.p6spy.engine.logging.Category;
import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验收：有 Repository 上下文时用接口 FQCN 作 Logger；无上下文回退 "p6spy"；
 * 按级别跳过输出；影响行数（COMMIT）与 STATEMENT 行为一致。
 */
class RepositorySlf4JLoggerTest {

    interface HighFreqRepository {}
    interface CoreRepository {}

    private RepositorySlf4JLogger logger;
    private ListAppender<ILoggingEvent> highFreqAppender;
    private ListAppender<ILoggingEvent> coreAppender;
    private ListAppender<ILoggingEvent> p6spyAppender;
    private Logger highFreqLog;
    private Logger coreLog;
    private Logger p6spyLog;

    @BeforeEach
    void setUp() {
        logger = new RepositorySlf4JLogger();
        logger.setStrategy((connectionId, now, elapsed, category, prepared, sql, url) -> sql);

        highFreqLog = (Logger) LoggerFactory.getLogger(HighFreqRepository.class);
        coreLog = (Logger) LoggerFactory.getLogger(CoreRepository.class);
        p6spyLog = (Logger) LoggerFactory.getLogger(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);

        highFreqAppender = attach(highFreqLog);
        coreAppender = attach(coreLog);
        p6spyAppender = attach(p6spyLog);

        highFreqLog.setLevel(Level.INFO);
        coreLog.setLevel(Level.INFO);
        p6spyLog.setLevel(Level.INFO);
    }

    @AfterEach
    void tearDown() {
        RepositoryLoggingContext.clear();
        detach(highFreqLog, highFreqAppender);
        detach(coreLog, coreAppender);
        detach(p6spyLog, p6spyAppender);
        // 复位级别，避免 WARN 等设置污染同 JVM 内后续测试
        highFreqLog.setLevel(null);
        coreLog.setLevel(null);
        p6spyLog.setLevel(null);
    }

    @Test
    void usesRepositoryLoggerWhenContextPresent() {
        RepositoryLoggingContext.push(CoreRepository.class);
        logger.logSQL(1, "now", 1L, Category.STATEMENT, "prepared", "select 1", "url");
        logger.logText("SQL update affected 1 rows");

        assertThat(coreAppender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("select 1", "SQL update affected 1 rows");
        assertThat(p6spyAppender.list).isEmpty();
    }

    @Test
    void fallsBackToP6spyWhenNoContext() {
        logger.logSQL(1, "now", 1L, Category.STATEMENT, "prepared", "select 1", "url");
        logger.logText("SQL update affected 1 rows");

        assertThat(p6spyAppender.list)
                .extracting(ILoggingEvent::getLoggerName)
                .containsOnly(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);
        assertThat(p6spyAppender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("select 1", "SQL update affected 1 rows");
    }

    @Test
    void perRepositoryLogLevelDoesNotAffectOthers() {
        highFreqLog.setLevel(Level.WARN);
        coreLog.setLevel(Level.INFO);

        RepositoryLoggingContext.push(HighFreqRepository.class);
        logger.logSQL(1, "now", 1L, Category.STATEMENT, "prepared", "select from high", "url");
        RepositoryLoggingContext.pop();

        RepositoryLoggingContext.push(CoreRepository.class);
        logger.logSQL(1, "now", 1L, Category.STATEMENT, "prepared", "select from core", "url");
        RepositoryLoggingContext.pop();

        assertThat(highFreqAppender.list).isEmpty();
        assertThat(coreAppender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("select from core");
    }

    @Test
    void isCategoryEnabledRespectsRepositoryLevel() {
        highFreqLog.setLevel(Level.WARN);
        RepositoryLoggingContext.push(HighFreqRepository.class);
        assertThat(logger.isCategoryEnabled(Category.STATEMENT)).isFalse();
        assertThat(logger.isCategoryEnabled(Category.COMMIT)).isFalse();
        assertThat(logger.isCategoryEnabled(Category.WARN)).isTrue();
        RepositoryLoggingContext.pop();

        assertThat(logger.isCategoryEnabled(Category.STATEMENT)).isTrue();
    }

    @Test
    void nestedContextUsesInnerRepositoryLogger() {
        RepositoryLoggingContext.push(CoreRepository.class);
        RepositoryLoggingContext.push(HighFreqRepository.class);
        logger.logText("inner");
        RepositoryLoggingContext.pop();
        logger.logText("outer");
        RepositoryLoggingContext.pop();

        assertThat(highFreqAppender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("inner");
        assertThat(coreAppender.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .containsExactly("outer");
    }

    @Test
    void resolveLoggerReturnsFallbackWithoutContext() {
        assertThat(logger.resolveLogger().getName()).isEqualTo(RepositorySlf4JLogger.FALLBACK_LOGGER_NAME);
        RepositoryLoggingContext.push(CoreRepository.class);
        assertThat(logger.resolveLogger().getName()).isEqualTo(CoreRepository.class.getName());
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
