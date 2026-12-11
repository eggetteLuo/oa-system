package com.eggetteluo.oasystem.auth.service

import com.eggetteluo.oasystem.auth.util.JwtUtil
import org.springframework.data.redis.core.RedisOperations
import org.springframework.data.redis.core.SessionCallback
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Service
import java.time.Duration
import java.time.Instant
import java.util.*

/**
 * Token 服务
 *
 * JWT 本身无状态，这里借助 Redis 保存每个用户的当前 JTI，
 * 使「同一账号只保留最近一次登录」成为可能，并支持主动退出登录。
 */
@Service
class TokenService(
    private val stringRedisTemplate: StringRedisTemplate,
    private val jwtUtil: JwtUtil
) {

    companion object {
        /**
         * Redis 中登录会话 Key 的前缀
         *
         * 完整 Key 为 login:session:{userId}，值为该会话的 JTI。
         */
        private const val KEY_PREFIX = "login:session:"

        /**
         * JWT 有效期
         */
        private val TOKEN_EXPIRATION = Duration.ofHours(24)

        /**
         * 刷新阈值
         *
         * 剩余有效期低于该值时，刷新接口才会签发新 Token。
         */
        private val REFRESH_THRESHOLD = Duration.ofHours(6)
    }

    /**
     * 生成 Redis 会话 Key
     *
     * @param userId 用户 ID
     * @return 形如 login:session:{userId} 的 Key
     */
    private fun sessionKey(userId: UUID): String = "$KEY_PREFIX$userId"

    /**
     * 创建 Token
     *
     * 生成随机 JTI 并写入 Redis，旧会话会被直接覆盖，因此新登录会使旧 Token 失效。
     *
     * @param userId 用户 ID
     * @return 新签发的 JWT
     */
    fun createToken(userId: UUID): String {
        val jti = UUID.randomUUID().toString()
        val token = jwtUtil.generateToken(userId, jti)

        stringRedisTemplate.opsForValue().set(sessionKey(userId), jti, TOKEN_EXPIRATION)

        return token
    }

    /**
     * 校验 Token 并获取用户 ID
     *
     * 先验证 JWT 签名和有效期，再比对 Redis 中保存的 JTI，
     * 两者一致才认为登录态有效。
     *
     * @param token 待校验的 JWT
     * @return 校验通过返回用户 ID，否则返回 null
     */
    fun getUserIdByToken(token: String): UUID? {
        val payload = jwtUtil.parseToken(token) ?: return null
        val currentJti = stringRedisTemplate.opsForValue().get(sessionKey(payload.userId)) ?: return null
        return if (payload.jti == currentJti) payload.userId else null
    }

    /**
     * 刷新 Token
     *
     * 剩余有效期高于刷新阈值时原样返回旧 Token，进入阈值后再生成新 Token；
     * 替换 JTI 使用 Redis 事务，保证并发刷新时只有一个请求成功。
     *
     * @param token 当前持有的 JWT
     * @return 刷新后的 Token，校验失败或 Token 已过期时返回 null
     */
    fun refreshToken(token: String): String? {
        val payload = jwtUtil.parseToken(token) ?: return null
        val key = sessionKey(payload.userId)

        // 确认当前 Token 是否有效
        val currentJti = stringRedisTemplate.opsForValue().get(key) ?: return null
        if (currentJti != payload.jti) {
            return null
        }

        // 计算剩余有效时间
        val remaining = Duration.between(
            Instant.now(),
            payload.expiresAt
        )

        // 有效时间为0或者已过期，不刷新
        if (remaining.isZero || remaining.isNegative) {
            return null
        }

        // 没有进入刷新窗口，不需要生成新 Token
        if (remaining > REFRESH_THRESHOLD) {
            return token
        }

        // 生成新的 Token，JTI 与登录时保持一致，使用随机值而非会话 Key
        val newJti = UUID.randomUUID().toString()
        val newToken = jwtUtil.generateToken(payload.userId, newJti)

        // 替换 JTI
        val success = compareAndSetJti(
            userId = payload.userId,
            oldJti = payload.jti,
            newJti = newJti
        )

        return if (success) newToken else null
    }

    /**
     * 退出当前登录
     *
     * 只有当传入 Token 的 JTI 与 Redis 中记录的一致时才删除会话，
     * 避免旧 Token 把新登录踢下线。
     *
     * @param token 待失效的 JWT
     * @return 删除成功返回 true
     */
    fun deleteToken(token: String): Boolean {
        val payload = jwtUtil.parseToken(token) ?: return false

        return compareAndDeleteJti(
            userId = payload.userId,
            expectedJti = payload.jti
        )
    }

    /**
     * 原子比较并替换 JTI
     *
     * 借助 Redis 的 WATCH / MULTI，仅当当前 JTI 仍为 oldJti 时才替换为 newJti。
     *
     * @param userId 用户 ID
     * @param oldJti 期望的旧 JTI
     * @param newJti 写入的新 JTI
     * @return 替换成功返回 true
     */
    fun compareAndSetJti(userId: UUID, oldJti: String, newJti: String): Boolean {
        val key = sessionKey(userId)

        val result = stringRedisTemplate.execute(
            object : SessionCallback<Boolean> {
                /**
                 * 在 Redis 事务中执行回调逻辑
                 *
                 * @param operations Redis 操作对象
                 * @return 回调执行结果
                 */
                override fun <K : Any, V : Any> execute(operations: RedisOperations<K, V>): Boolean {
                    @Suppress("UNCHECKED_CAST")
                    val redis = operations as RedisOperations<String, String>

                    var transactionStarted = false
                    try {
                        // 监视 Key
                        redis.watch(key)

                        // 查询当前 JTI
                        val currentJti = stringRedisTemplate.opsForValue().get(sessionKey(userId))
                        if (currentJti != oldJti) {
                            redis.unwatch()
                            return false
                        }

                        // 开始事务
                        redis.multi()
                        transactionStarted = true

                        // 替换 JTI 并重新设置过期时间
                        redis.opsForValue().set(
                            key,
                            newJti,
                            TOKEN_EXPIRATION
                        )

                        // 提交事务
                        val results = redis.exec()
                        transactionStarted = false

                        // exec 返回 null 说明 WATCH 到并发修改，事务未执行
                        if (results == null) {
                            return false
                        }

                        // 事务返回值的类型随驱动而异，这里回读一次确认 JTI 已写入
                        return redis.opsForValue().get(key) == newJti
                    } catch (e: RuntimeException) {
                        if (transactionStarted) {
                            runCatching { redis.discard() }
                        } else {
                            runCatching { redis.unwatch() }
                        }
                        throw e
                    }
                }
            }
        )

        return result == true
    }

    /**
     * 原子比较删除 JTI
     *
     * 仅当当前 JTI 仍为 expectedJti 时才删除会话。
     *
     * @param userId 用户 ID
     * @param expectedJti 期望的 JTI
     * @return 删除成功返回 true
     */
    fun compareAndDeleteJti(userId: UUID, expectedJti: String): Boolean {
        val key = sessionKey(userId)

        val result = stringRedisTemplate.execute(
            object : SessionCallback<Boolean> {
                /**
                 * 在 Redis 事务中执行回调逻辑
                 *
                 * @param operations Redis 操作对象
                 * @return 回调执行结果
                 */
                override fun <K : Any, V : Any> execute(operations: RedisOperations<K, V>): Boolean {
                    @Suppress("UNCHECKED_CAST")
                    val redis = operations as RedisOperations<String, String>

                    var transactionStarted = false

                    try {
                        redis.watch(key)

                        val currentJti = stringRedisTemplate.opsForValue().get(sessionKey(userId))
                        if (currentJti != expectedJti) {
                            redis.unwatch()
                            return false
                        }

                        redis.multi()
                        transactionStarted = true

                        redis.delete(key)

                        val results = redis.exec()
                        transactionStarted = false

                        return results.singleOrNull() == 1L // 检测是否执行成功
                    } catch (e: RuntimeException) {
                        if (transactionStarted) {
                            runCatching { redis.discard() }
                        } else {
                            runCatching { redis.unwatch() }
                        }
                        throw e
                    }
                }
            }
        )

        return result == true
    }

}