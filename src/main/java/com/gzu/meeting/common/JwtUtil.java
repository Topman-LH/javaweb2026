package com.gzu.meeting.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具（HS256）：登录成功后签发 Token，拦截器解析 Token 取回用户身份。
 * 私有声明：userId、userName、userRole、deptId。
 */
@Component
public class JwtUtil {

    private static final Logger log = LoggerFactory.getLogger(JwtUtil.class);

    public static final String CLAIM_USER_ID = "userId";
    public static final String CLAIM_USERNAME = "userName";
    public static final String CLAIM_ROLE = "userRole";
    public static final String CLAIM_DEPT_ID = "deptId";

    @Value("${meeting.jwt.secret}")
    private String secret;

    @Value("${meeting.jwt.expiration}")
    private long expiration;

    private SecretKey key;

    @PostConstruct
    public void init() {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT secret 至少需要 32 字节，当前 " + bytes.length + " 字节");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        log.info("JwtUtil 初始化完成，密钥 {} 字节，有效期 {} 毫秒", bytes.length, expiration);
    }

    /** 生成 JWT：私有声明带用户身份，subject 为用户姓名。 */
    public String generateToken(LoginUser user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expiration);
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_USER_ID, user.getUserId());
        claims.put(CLAIM_USERNAME, user.getUserName());
        claims.put(CLAIM_ROLE, user.getUserRole());
        if (user.getDeptId() != null) {
            claims.put(CLAIM_DEPT_ID, user.getDeptId());
        }
        return Jwts.builder()
                .claims(claims)
                .subject(user.getUserName())
                .issuedAt(now)
                .expiration(expiry)
                // 显式指定 HS256：密钥 55 字节满足要求，避免 signWith(key) 按长度自动选成 HS384
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 解析并验签，签名错误或已过期会抛出 JwtException。 */
    public Claims parseToken(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.warn("Token 已过期: {}", e.getMessage());
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Token 无效: {}", e.getMessage());
        }
        return false;
    }

    /** 解析 Token 并组装为当前登录用户；Token 无效时返回 null。 */
    public LoginUser toLoginUser(String token) {
        try {
            Claims claims = parseToken(token);
            Number id = claims.get(CLAIM_USER_ID, Number.class);
            Number dept = claims.get(CLAIM_DEPT_ID, Number.class);
            return new LoginUser(id == null ? null : id.intValue(),
                    claims.get(CLAIM_USERNAME, String.class),
                    claims.get(CLAIM_ROLE, String.class),
                    dept == null ? null : dept.intValue());
        } catch (Exception e) {
            log.warn("Token 解析失败: {}", e.getMessage());
            return null;
        }
    }

    public long getExpiration() {
        return expiration;
    }
}
