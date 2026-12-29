package com.akash.blog.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextPersistenceFilter;

import com.akash.blog.backend.filter.CustomSessionFilter;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                // Admin endpoints require authentication (role verified live against MongoDB in AdminController)
                .requestMatchers("/admin/**").authenticated()
                // Restrict edit, create, delete, like, and category creation to authenticated users
                .requestMatchers(HttpMethod.POST, "/posts/*/comments").permitAll()
                .requestMatchers(HttpMethod.DELETE, "/posts/*/comments/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/media", "/media/").authenticated()
                .requestMatchers(HttpMethod.POST, "/posts", "/posts/", "/posts/*/summary").authenticated()
                .requestMatchers(HttpMethod.POST, "/posts/*/like").authenticated()
                .requestMatchers(HttpMethod.PUT, "/posts/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/posts/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/category", "/category/**").authenticated()
                // Public routes (anyone can read approved content and comments)
                .requestMatchers(HttpMethod.GET, "/", "/posts/", "/posts/**", "/category/**", "/media/**", "/rss.xml").permitAll()
                .requestMatchers("/login", "/register", "/actuator/health").permitAll()
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
            )
            .formLogin(form -> form.disable())
            .addFilterBefore(new CustomSessionFilter(), SecurityContextPersistenceFilter.class);

        return http.build();
    }
}
