package io.github.opensabe.jdbc.core;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 维护「当前 Repository 调用」的线程级上下文，供 p6spy 自定义 Logger 按 Repository 接口取 SLF4J Logger。
 *
 * <p>问题：p6spy 默认 {@code Slf4JLogger} 固定使用名为 {@code "p6spy"} 的单一 Logger，
 * 无法像 MyBatis（以 Mapper 接口为 Logger）那样按 Repository / 包路径精细控制 SQL 日志级别。
 *
 * <p>排查与方案：放在 core 而非 logging，是因为 {@link BaseService} 的 MagicQuery 直接走
 * {@code NamedParameterJdbcTemplate}，不会进入 Repository 代理；需要在 Service 与
 * Repository 代理两处压栈。logging 模块可选时，本类仅是轻量 ThreadLocal，无 p6spy 依赖。
 *
 * <p>压入具体 Repository 接口（而非 {@code Method.getDeclaringClass()}），避免继承自
 * {@code BaseRepository}/{@code CrudRepository} 的方法把 Logger 退化成基类；嵌套调用用栈；
 * {@code finally} 弹栈并在空栈时 {@link ThreadLocal#remove()}，避免泄漏。
 *
 * @author heng.ma
 */
public final class RepositoryLoggingContext {

    private static final ThreadLocal<Deque<Class<?>>> REPOSITORY_STACK = ThreadLocal.withInitial(ArrayDeque::new);

    private RepositoryLoggingContext() {
    }

    /**
     * 进入 Repository / 绑定了 Repository 的 MagicQuery 时压入具体 Repository 接口。
     */
    public static void push(Class<?> repositoryInterface) {
        REPOSITORY_STACK.get().push(repositoryInterface);
    }

    /**
     * 离开时弹栈；栈空则清理 ThreadLocal，避免线程池复用时泄漏。
     */
    public static void pop() {
        Deque<Class<?>> stack = REPOSITORY_STACK.get();
        if (!stack.isEmpty()) {
            stack.pop();
        }
        if (stack.isEmpty()) {
            REPOSITORY_STACK.remove();
        }
    }

    /**
     * @return 当前最内层 Repository 接口；无 Repository 调用时返回 {@code null}
     */
    public static Class<?> current() {
        Deque<Class<?>> stack = REPOSITORY_STACK.get();
        return stack.isEmpty() ? null : stack.peek();
    }

    /**
     * 测试辅助：强制清理当前线程上下文。
     */
    public static void clear() {
        REPOSITORY_STACK.remove();
    }
}
