package io.github.opensabe.jdbc.common.test.logging;

import io.github.opensabe.jdbc.common.test.vo.UserHis;
import io.github.opensabe.jdbc.core.repository.BaseRepository;

/**
 * 第二 Repository，绑定 {@link UserHis}，避免与 {@code UserRepository}
 *（{@code BaseRepository<User, String>}）同泛型导致 {@code NoUniqueBeanDefinitionException}。
 */
public interface UserHisLogRepository extends BaseRepository<UserHis, String> {
}
