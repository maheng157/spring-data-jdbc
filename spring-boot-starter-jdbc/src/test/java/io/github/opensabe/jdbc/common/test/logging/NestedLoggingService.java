package io.github.opensabe.jdbc.common.test.logging;

import io.github.opensabe.jdbc.common.test.common.repository.UserRepository;
import org.springframework.stereotype.Service;

/**
 * 通过 {@link UserRepository#executeNested}（接口 default 方法）在外层代理栈内触发
 * {@link UserHisLogRepository}，构成真正的嵌套调用，而非 {@code Optional.ifPresent} 顺序调用。
 */
@Service
public class NestedLoggingService {

    private final UserRepository userRepository;
    private final UserHisLogRepository userHisLogRepository;

    public NestedLoggingService(UserRepository userRepository, UserHisLogRepository userHisLogRepository) {
        this.userRepository = userRepository;
        this.userHisLogRepository = userHisLogRepository;
    }

    public void nestedLookup(String id) {
        userRepository.executeNested(id, () -> userHisLogRepository.findById(id));
    }
}
