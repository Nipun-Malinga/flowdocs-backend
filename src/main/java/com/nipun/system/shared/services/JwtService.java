package com.nipun.system.shared.services;

import com.nipun.system.shared.config.JwtConfig;
import com.nipun.system.shared.entities.Jwt;
import com.nipun.system.user.User;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Date;

@AllArgsConstructor
@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "token_type";
    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String REFRESH_TOKEN_TYPE = "refresh";

    private final JwtConfig config;

    public Jwt generateAccessToken(User user) {
        return generateToken(user, config.getAccessTokenExpiration(), ACCESS_TOKEN_TYPE);
    }

    public Jwt generateRefreshToken(User user) {
        return generateToken(user, config.getRefreshTokenExpiration(), REFRESH_TOKEN_TYPE);
    }

    public Jwt parseAccessToken(String token) {
        return parseToken(token, ACCESS_TOKEN_TYPE);
    }

    public Jwt parseRefreshToken(String token) {
        return parseToken(token, REFRESH_TOKEN_TYPE);
    }

    private Jwt parseToken(String token, String expectedType) {
        try {
            var claims = Jwts.parser()
                    .verifyWith(config.getSecretKey())
                    .require(TOKEN_TYPE_CLAIM, expectedType)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return new Jwt(config.getSecretKey(), claims);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    private Jwt generateToken(User user, Long tokenExpiration, String tokenType) {
         var claims = Jwts.claims()
                 .subject(user.getId().toString())
                 .add("email", user.getEmail())
                 .add("username",  user.getUsername())
                 .add("role", user.getRole())
                 .add(TOKEN_TYPE_CLAIM, tokenType)
                 .issuedAt(new Date())
                 .expiration(new Date(System.currentTimeMillis() + 1000 * tokenExpiration))
                 .build();

         return new Jwt(config.getSecretKey(), claims);
    }
}
