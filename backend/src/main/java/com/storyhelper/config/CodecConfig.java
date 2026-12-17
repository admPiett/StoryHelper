package com.storyhelper.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.config.WebFluxConfigurer;

/**
 * A chapter's text and its versions are sent whole, so allow request bodies well beyond WebFlux's
 * 256 KB default. Set in code so it applies whatever configuration file is in use.
 */
@Configuration
public class CodecConfig implements WebFluxConfigurer {

    static final int MAX_IN_MEMORY_SIZE = 16 * 1024 * 1024;

    @Override
    public void configureHttpMessageCodecs(ServerCodecConfigurer configurer) {
        configurer.defaultCodecs().maxInMemorySize(MAX_IN_MEMORY_SIZE);
    }
}
