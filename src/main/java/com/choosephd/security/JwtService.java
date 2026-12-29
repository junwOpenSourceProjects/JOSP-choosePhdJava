package com.choosephd.security;

import com.choosephd.config.ChoosePhdProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 签发与校验 — 基于 Nimbus JOSE JWT（HS256 签名 JWS）。
 * 仅解析与校验签名 JWS，不支持也不解压任何 JWE 载荷。
 */
@Component
public class JwtService {

    private final ChoosePhdProperties properties;
    private JWSSigner signer;
    private JWSVerifier verifier;

    public JwtService(ChoosePhdProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void init() throws Exception {
        byte[] secret = properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        this.signer = new MACSigner(secret);
        this.verifier = new MACVerifier(secret);
    }

    public String generateToken(Long userId, String role) {
        return generateToken(userId, role, null, "free");
    }

    public String generateToken(Long userId, String role, String membership) {
        return generateToken(userId, role, null, membership);
    }

    /**
     * 签发 JWT，携带账号创建时间和会员等级。
     */
    public String generateToken(Long userId, String role, java.time.LocalDateTime createdAt, String membership) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + properties.getJwt().getExpiration());
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .subject(String.valueOf(userId))
                .claim("role", role)
                .issueTime(now)
                .expirationTime(expiry);
        if (createdAt != null) {
            builder.claim("createdAt", createdAt.toString());
        }
        // ROLE_ADMIN 默认享有高级版权益，避免后台账号看到付费墙
        String effectiveMembership = "ROLE_ADMIN".equals(role) ? "premium" : membership;
        builder.claim("membership", effectiveMembership);
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS384), builder.build());
            jwt.sign(signer);
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException("JWT signing failed", e);
        }
    }

    public TokenClaims parseToken(String token) throws Exception {
        SignedJWT jwt = SignedJWT.parse(token);
        JWSAlgorithm alg = jwt.getHeader().getAlgorithm();
        // 只允许 HMAC 算法族（兼容旧 JJWT 按密钥长度签发的 HS384），拒绝 none / 非对称算法混淆
        if (!JWSAlgorithm.HS256.equals(alg) && !JWSAlgorithm.HS384.equals(alg) && !JWSAlgorithm.HS512.equals(alg)) {
            throw new IllegalArgumentException("Unsupported JWT algorithm");
        }
        if (!jwt.verify(verifier)) {
            throw new IllegalArgumentException("Invalid JWT signature");
        }
        JWTClaimsSet claims = jwt.getJWTClaimsSet();
        Date exp = claims.getExpirationTime();
        if (exp == null || exp.getTime() <= System.currentTimeMillis()) {
            throw new IllegalArgumentException("JWT token expired");
        }
        return new TokenClaims(claims);
    }

    public boolean validateToken(String token) {
        try {
            parseToken(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
