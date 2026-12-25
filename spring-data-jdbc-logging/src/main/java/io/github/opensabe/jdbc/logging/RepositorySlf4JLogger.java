package io.github.opensabe.jdbc.logging;

import com.p6spy.engine.logging.Category;
import com.p6spy.engine.spy.appender.FormattedLogger;
import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 按当前 Repository 接口动态选择 SLF4J Logger 的 p6spy Appender。
 *
 * <p>替代默认 {@code com.p6spy.engine.spy.appender.Slf4JLogger}（固定 Logger 名 {@code "p6spy"}）：
 * <ul>
 *   <li>有 Repository 上下文时：{@code LoggerFactory.getLogger(repoClass)}，可按包/类配置级别</li>
 *   <li>无上下文（JdbcTemplate / 连接校验等）：回退 {@code LoggerFactory.getLogger("p6spy")}，保持兼容</li>
 * </ul>
 *
 * <p>{@link #isCategoryEnabled(Category)} 与 {@link #logText(String)} /
 * {@link #logException(Exception)} 均基于同一解析逻辑，因此
 * {@link LimitableLineFormat} 的 SQL 日志与 {@link EffectRowLoggingEventListener}
 * 的影响行数日志行为一致；级别未开启时跳过格式化与输出。
 *
 * @author heng.ma
 */
public class RepositorySlf4JLogger extends FormattedLogger {

    public static final String FALLBACK_LOGGER_NAME = "p6spy";

    private final Logger fallbackLogger = LoggerFactory.getLogger(FALLBACK_LOGGER_NAME);

    @Override
    public void logException(Exception e) {
        resolveLogger().info("", e);
    }

    @Override
    public void logText(String text) {
        // STATEMENT/COMMIT/BATCH 等与官方 Slf4JLogger 一致走 INFO；ERROR/WARN/DEBUG 由 logSQL 分支处理
        resolveLogger().info(text);
    }

    @Override
    public void logSQL(int connectionId, String now, long elapsed, Category category,
                       String prepared, String sql, String url) {
        // 覆盖 FormattedLogger：先按当前 Logger 判断级别，未开启则跳过 formatMessage，降低高频 SQL 开销
        Logger logger = resolveLogger();
        if (Category.ERROR.equals(category)) {
            if (logger.isErrorEnabled()) {
                logger.error(strategy.formatMessage(connectionId, now, elapsed, category.toString(), prepared, sql, url));
            }
        } else if (Category.WARN.equals(category)) {
            if (logger.isWarnEnabled()) {
                logger.warn(strategy.formatMessage(connectionId, now, elapsed, category.toString(), prepared, sql, url));
            }
        } else if (Category.DEBUG.equals(category)) {
            if (logger.isDebugEnabled()) {
                logger.debug(strategy.formatMessage(connectionId, now, elapsed, category.toString(), prepared, sql, url));
            }
        } else if (logger.isInfoEnabled()) {
            logger.info(strategy.formatMessage(connectionId, now, elapsed, category.toString(), prepared, sql, url));
        }
    }

    @Override
    public boolean isCategoryEnabled(Category category) {
        Logger logger = resolveLogger();
        if (Category.ERROR.equals(category)) {
            return logger.isErrorEnabled();
        }
        if (Category.WARN.equals(category)) {
            return logger.isWarnEnabled();
        }
        if (Category.DEBUG.equals(category)) {
            return logger.isDebugEnabled();
        }
        return logger.isInfoEnabled();
    }

    /**
     * 栈顶有 Repository 时用其全限定名作为 Logger；否则回退到 {@value #FALLBACK_LOGGER_NAME}。
     */
    Logger resolveLogger() {
        Class<?> repositoryInterface = RepositoryLoggingContext.current();
        if (repositoryInterface != null) {
            return LoggerFactory.getLogger(repositoryInterface);
        }
        return fallbackLogger;
    }
}
