package io.github.opensabe.jdbc.logging;

import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 覆盖 ThreadLocal 栈：嵌套压栈/弹栈、异常后恢复、空栈 remove。
 */
class RepositoryLoggingContextTest {

    interface RepoA {}
    interface RepoB {}

    @AfterEach
    void tearDown() {
        RepositoryLoggingContext.clear();
    }

    @Test
    void pushAndPopRestoresNull() {
        assertThat(RepositoryLoggingContext.current()).isNull();
        RepositoryLoggingContext.push(RepoA.class);
        assertThat(RepositoryLoggingContext.current()).isEqualTo(RepoA.class);
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void nestedCallsRestoreOuterContext() {
        RepositoryLoggingContext.push(RepoA.class);
        RepositoryLoggingContext.push(RepoB.class);
        assertThat(RepositoryLoggingContext.current()).isEqualTo(RepoB.class);
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isEqualTo(RepoA.class);
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void popOnEmptyStackIsSafe() {
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void currentWithoutPushDoesNotRequirePriorPush() {
        // 普通 ThreadLocal：从未 push 时 current() 为 null，且不会因 withInitial 残留空栈
        assertThat(RepositoryLoggingContext.current()).isNull();
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isNull();
    }

    @Test
    void adviceStyleFinallyRestoresAfterException() {
        RepositoryLoggingContext.push(RepoA.class);
        assertThatThrownBy(() -> {
            RepositoryLoggingContext.push(RepoB.class);
            try {
                throw new IllegalStateException("boom");
            } finally {
                RepositoryLoggingContext.pop();
            }
        }).isInstanceOf(IllegalStateException.class);
        assertThat(RepositoryLoggingContext.current()).isEqualTo(RepoA.class);
        RepositoryLoggingContext.pop();
        assertThat(RepositoryLoggingContext.current()).isNull();
    }
}
