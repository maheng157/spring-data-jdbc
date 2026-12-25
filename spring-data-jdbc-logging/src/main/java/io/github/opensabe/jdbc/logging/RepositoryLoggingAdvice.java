package io.github.opensabe.jdbc.logging;

import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;

/**
 * Repository 代理拦截器：在方法执行期间将具体 Repository 接口压入
 * {@link RepositoryLoggingContext}，使同线程内 p6spy SQL 日志可绑定到该 Logger。
 *
 * <p>必须使用 {@code repositoryInformation.getRepositoryInterface()} 而非
 * {@code invocation.getMethod().getDeclaringClass()}：后者在调用
 * {@code findById}/{@code insertSelective} 等基类方法时会指向
 * {@code BaseRepository}/{@code CrudRepository}，导致 Logger 名错误。
 *
 * @author heng.ma
 */
public class RepositoryLoggingAdvice implements MethodInterceptor {

    private final Class<?> repositoryInterface;

    public RepositoryLoggingAdvice(Class<?> repositoryInterface) {
        this.repositoryInterface = repositoryInterface;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        RepositoryLoggingContext.push(repositoryInterface);
        try {
            return invocation.proceed();
        } finally {
            // 异常路径同样弹栈，保证嵌套调用后上下文可恢复、ThreadLocal 不泄漏
            RepositoryLoggingContext.pop();
        }
    }

    public Class<?> getRepositoryInterface() {
        return repositoryInterface;
    }
}
