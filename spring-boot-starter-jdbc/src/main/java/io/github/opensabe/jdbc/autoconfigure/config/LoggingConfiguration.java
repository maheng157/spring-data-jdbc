package io.github.opensabe.jdbc.autoconfigure.config;

import io.github.opensabe.jdbc.logging.RepositoryLoggingAdvice;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.repository.core.support.RepositoryFactoryCustomizer;

/**
 * 注册 Repository SQL 日志上下文拦截器。
 *
 * <p>与 {@link ObservationConfiguration} 相同：通过 {@link RepositoryFactoryCustomizer}
 * 挂上 {@link RepositoryLoggingAdvice}。使用 {@code @ConditionalOnClass}，
 * 未引入 {@code spring-data-jdbc-logging} 时不装配，保持模块可选。
 *
 * @author heng.ma
 */
@SuppressWarnings("unused")
@ConditionalOnClass(RepositoryLoggingAdvice.class)
@Configuration(proxyBeanMethods = false)
public class LoggingConfiguration {

    @Bean
    public RepositoryFactoryCustomizer repositoryLoggingFactoryCustomizer() {
        // 每个 Repository 工厂实例用 getRepositoryInterface() 构造拦截器，避免 Logger 退化为基类接口
        return repositoryFactory -> repositoryFactory.addRepositoryProxyPostProcessor(
                (factory, repositoryInformation) -> factory.addAdvice(
                        new RepositoryLoggingAdvice(repositoryInformation.getRepositoryInterface())));
    }
}
