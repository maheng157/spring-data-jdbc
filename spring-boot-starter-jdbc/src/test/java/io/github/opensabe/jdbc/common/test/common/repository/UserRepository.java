package io.github.opensabe.jdbc.common.test.common.repository;

import io.github.opensabe.jdbc.common.test.vo.User;
import io.github.opensabe.jdbc.core.RepositoryLoggingContext;
import io.github.opensabe.jdbc.core.repository.BaseRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jdbc.repository.query.Query;

import java.util.List;
import java.util.Objects;

public interface UserRepository extends BaseRepository<User, String> {

    @Query("select * from t_user")
    Page<User> selectPage (Pageable pageable);

    @Query("select * from t_user where name = :#{#query.name} and age = :#{#query.age}")
    Page<User> selectPageByQuery (User query, Pageable pageable);

    @Query("select * from t_user where id = :id and age = :age")
    Page<User> selectPageByParam (String id, int age, Pageable pageable);


    @Query("select * from t_user where id = :id and age = :age")
    List<User> selectByIdAndAge (String id, int age);


    @Query("select * from t_user where name = :#{#user.name} and age = :#{#user.age}")
    List<User> selectByQuery(User user);

    @Query("""
        select * from t_user where 1=1 <if test='#user.id != null'> and id = :#{#user.id} </if>
    """)
    List<User> selectByDynamic (User user);
    @Query("""
        select * from t_user where 1=1 <if test='#ids != null && #ids.size >0'> and id in (:ids) </if>
    """)
    List<User> selectByDynamicIn (List<String> ids);

    /**
     * 故意错误的 SQL，用于验证 Repository 方法抛异常后日志上下文被清理。
     */
    @Query("select * from __missing_table__")
    List<User> selectFromMissingTable();

    /**
     * 在外层 Repository 代理 advice 尚未 finally 弹栈时执行 nested，再执行一次外层查询，
     * 用于验证嵌套调用后外层 Logger 上下文恢复（避免 Optional.ifPresent 顺序调用的假嵌套）。
     * <p>nested 返回后直接断言栈顶仍为 {@code UserRepository}，避免仅靠二次 findById
     * 无法区分「外层恢复」与「栈清空后重新 push」。
     */
    default void executeNested(String id, Runnable nested) {
        findById(id);
        nested.run();
        if (!Objects.equals(RepositoryLoggingContext.current(), UserRepository.class)) {
            throw new AssertionError("expected outer UserRepository context after nested call, but was "
                    + RepositoryLoggingContext.current());
        }
        findById(id);
    }
}
