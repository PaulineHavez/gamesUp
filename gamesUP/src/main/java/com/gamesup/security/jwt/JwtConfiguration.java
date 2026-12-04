package com.gamesup.security.jwt;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.io.Resource;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

/** Signs and checks the access tokens with an RSA key pair (RS256): only this app can issue them. */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfiguration {

    private final JwtProperties jwtProperties;

    public JwtConfiguration(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    /** Signs the tokens issued at login */
    @Bean
    JwtEncoder jwtEncoder() {
        JWK signingKey = new RSAKey.Builder(readPublicKey())
                .privateKey(readPrivateKey())
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    /** Checks the "Authorization: Bearer" token of every request (used by Spring Security). */
    @Bean
    JwtDecoder jwtDecoder() {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(readPublicKey()).build();
        // Default validators check "exp" and "nbf"; the issuer check rejects tokens issued by someone else
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(jwtProperties.issuer()));
        return decoder;
    }

    /** Reads the authorities from the "roles" claim as they are, so hasRole("ADMIN") works (used by Spring Security). */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName(JwtService.ROLES_CLAIM);
        // Add no prefix: the claim already holds "ROLE_ADMIN" (the default would add "SCOPE_")
        authoritiesConverter.setAuthorityPrefix("");

        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return authenticationConverter;
    }

    /** Reads the public key from its PEM file (X.509 format, "-----BEGIN PUBLIC KEY-----"). */
    private RSAPublicKey readPublicKey() {
        return readKey(jwtProperties.publicKeyLocation(), RsaKeyConverters.x509());
    }

    /** Reads the private key from its PEM file (PKCS#8 format, "-----BEGIN PRIVATE KEY-----"). */
    private RSAPrivateKey readPrivateKey() {
        return readKey(jwtProperties.privateKeyLocation(), RsaKeyConverters.pkcs8());
    }

    /**
     * Opens the key file and turns its PEM text into a Java key object with the given converter.
     * A missing or unreadable file stops the application at startup.
     */
    private static <K> K readKey(Resource keyLocation, Converter<InputStream, K> pemConverter) {
        try (InputStream keyStream = keyLocation.getInputStream()) {
            return pemConverter.convert(keyStream);
        } catch (IOException exception) {
            throw new UncheckedIOException("Cannot read the JWT key at " + keyLocation.getDescription(), exception);
        }
    }
}
