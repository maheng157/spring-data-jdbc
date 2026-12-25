package io.github.opensabe.jdbc.logging;

import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RepositoryLoggingAdviceTest {

    interface ConcreteRepository {}

    @AfterEach
    void tearDown() {
        RepositoryLoggingContext.clear();
    }

    @Test
    void pushesConcreteRepositoryInterfaceDuringInvoke() throws Throwable {
        RepositoryLoggingAdvice advice = new RepositoryLoggingAdvice(ConcreteRepository.class);
        MethodInvocation invocation = mock(MethodInvocation.class);
        when(invocation.proceed()).thenAnswer(invocationOnMock -> {
            assertThat(RepositoryLoggingContext.current()).isEqualTo(ConcreteRepository.class);
            return "ok";
        });

        assertThat(advice.invoke(invocation)).isEqualTo("ok");
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void popsEvenWhenInvocationThrows() throws Throwable {
        RepositoryLoggingAdvice advice = new RepositoryLoggingAdvice(ConcreteRepository.class);
        MethodInvocation invocation = mock(MethodInvocation.class);
        when(invocation.proceed()).thenThrow(new RuntimeException("fail"));

        assertThatThrownBy(() -> advice.invoke(invocation))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("fail");
        assertThat(RepositoryLoggingContext.current()).isNull();
    }
}
