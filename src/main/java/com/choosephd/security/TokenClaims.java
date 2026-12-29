package com.choosephd.security;

import com.nimbusds.jwt.JWTClaimsSet;

/**
 * 轻量 JWT 声明包装 — 保持业务代码原有的 getSubject() / get(key, String.class) 调用方式不变。
 */
public class TokenClaims {

    private final JWTClaimsSet claimsSet;

    public TokenClaims(JWTClaimsSet claimsSet) {
        this.claimsSet = claimsSet;
    }

    public String getSubject() {
        return claimsSet.getSubject();
    }

    public <T> T get(String name, Class<T> type) {
        Object value = claimsSet.getClaim(name);
        if (value == null) return null;
        if (type == String.class) return type.cast(String.valueOf(value));
        return type.cast(value);
    }
}
