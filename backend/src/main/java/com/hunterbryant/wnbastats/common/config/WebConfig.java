package com.hunterbryant.wnbastats.common.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.filter.ShallowEtagHeaderFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.WebContentInterceptor;

/**
 * HTTP concerns for the read-only API:
 * <ul>
 *   <li>CORS for the separately hosted frontend (origins from {@code app.cors.allowed-origins};
 *       none by default, since local dev goes through the Vite proxy)</li>
 *   <li>ETags, so unchanged responses come back as {@code 304 Not Modified}</li>
 *   <li>Short public caching: data only changes when a new import is deployed</li>
 *   <li>A redirect from {@code /} to the Swagger UI</li>
 * </ul>
 */
@Configuration
@EnableConfigurationProperties(WebConfig.CorsProperties.class)
class WebConfig implements WebMvcConfigurer {

    static final String API_PATTERN = "/api/**";

    @ConfigurationProperties("app.cors")
    record CorsProperties(@DefaultValue List<String> allowedOrigins) {
    }

    private final CorsProperties cors;

    WebConfig(CorsProperties cors) {
        this.cors = cors;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!cors.allowedOrigins().isEmpty()) {
            registry.addMapping(API_PATTERN)
                    .allowedOrigins(cors.allowedOrigins().toArray(String[]::new))
                    .allowedMethods("GET", "HEAD", "OPTIONS")
                    .maxAge(Duration.ofHours(1).toSeconds());
        }
    }

    /** The API has no home page; send visitors of the bare URL to the interactive docs. */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/swagger-ui.html");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        WebContentInterceptor caching = new WebContentInterceptor();
        caching.addCacheMapping(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic(), API_PATTERN);
        registry.addInterceptor(caching).addPathPatterns(API_PATTERN);
    }

    @Bean
    FilterRegistrationBean<ShallowEtagHeaderFilter> etagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> registration =
                new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        registration.addUrlPatterns("/api/*");
        registration.setName("etagFilter");
        return registration;
    }
}
