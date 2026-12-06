package com.deli.backend.storefront;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * ETags for {@code /public/**}: a hash of the response body, answering a matching
 * {@code If-None-Match} with 304 and no body. The catalog is still built on every request (the
 * saving is bandwidth, and a CDN can revalidate cheaply); add server-side caching if the query
 * ever gets expensive.
 */
@Configuration
public class PublicEtagConfiguration {

    @Bean
    public FilterRegistrationBean<ShallowEtagHeaderFilter> publicEtagFilter() {
        FilterRegistrationBean<ShallowEtagHeaderFilter> registration =
                new FilterRegistrationBean<>(new ShallowEtagHeaderFilter());
        registration.addUrlPatterns("/public/*");
        registration.setName("publicEtagFilter");
        return registration;
    }
}
