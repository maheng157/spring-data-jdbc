package io.github.opensabe.jdbc.common.test.logging;

import io.github.opensabe.jdbc.common.test.vo.User;
import io.github.opensabe.jdbc.core.repository.BaseRepository;

/**
 * 第二 Repository，用于嵌套调用与按 Repository 独立日志级别验收。
 */
public interface OrderRepository extends BaseRepository<User, String> {
}
