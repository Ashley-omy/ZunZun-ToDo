package com.zunzuntodo.config;

import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Application settings that differ per environment. Every value comes from an
 * environment variable, so moving the app to another host or region needs no
 * code change (SDS 5.5, decision 13).
 *
 * @param originSecret shared secret the Next.js proxy sends as
 *                     {@code X-Origin-Secret}; requests without it are rejected
 *                     (SDS 5.5, decision 11)
 * @param publicUrl    public URL of the app, used to build OAuth redirect URIs
 *                     and to check the {@code Origin} header
 */
@Validated
@ConfigurationProperties(prefix = "zunzuntodo")
public record ZunZunToDoProperties(
        @NotBlank String originSecret,
        @NotBlank String publicUrl) {
}
