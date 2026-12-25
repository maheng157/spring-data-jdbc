package io.github.opensabe.jdbc.common.test.logging;

import io.github.opensabe.jdbc.common.test.common.repository.UserRepository;
import io.github.opensabe.jdbc.common.test.vo.User;
import org.springframework.stereotype.Service;

/**
 * 在 UserRepository 调用栈内再调用 OrderRepository，验证 ThreadLocal 嵌套恢复。
 */
@Service
public class NestedLoggingService {

    private final UserRepository userRepository;
    private final OrderRepository orderRepository;

    public NestedLoggingService(UserRepository userRepository, OrderRepository orderRepository) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
    }

    public void nestedLookup(String id) {
        userRepository.findById(id).ifPresent(user -> orderRepository.findById(user.getId()));
    }

    public User loadUser(String id) {
        return userRepository.findById(id).orElse(null);
    }
}
