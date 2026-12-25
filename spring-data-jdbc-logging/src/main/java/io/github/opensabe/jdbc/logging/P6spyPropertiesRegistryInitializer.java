package io.github.opensabe.jdbc.logging;

import org.springframework.boot.BootstrapRegistry;
import org.springframework.boot.BootstrapRegistryInitializer;

/**
 * 因为p6spy加载时机比较早，因此使用这种方法来添加配置
 * @author heng.ma
 */
public class P6spyPropertiesRegistryInitializer implements BootstrapRegistryInitializer {

    @Override
    public void initialize(BootstrapRegistry registry) {
        // 使用按 Repository 接口取名的 SLF4J Logger（无上下文时回退 "p6spy"）
        // 1.1.x 仍走 BootstrapRegistryInitializer；主线 Spring Boot 4+ 已改为 spy.properties
        System.setProperty("p6spy.config.appender", "io.github.opensabe.jdbc.logging.RepositorySlf4JLogger");
//        System.setProperty("p6spy.config.logMessageFormat", "com.p6spy.engine.spy.appender.CustomLineFormat");
//        System.setProperty("p6spy.config.customLogMessageFormat", "%(sql)");
        //打印日志格式，这里使用我们自定义格式，限制日志长度
        System.setProperty("p6spy.config.logMessageFormat", "io.github.opensabe.jdbc.logging.LimitableLineFormat");
    }
}
