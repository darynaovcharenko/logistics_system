package ua.kpi.logistics.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthFilter jwtFilter) throws Exception {
        http
                .csrf(csrf -> csrf.disable())                       
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/users/**", "/api/audit/**").hasRole("ADMIN")            
                        .requestMatchers(HttpMethod.GET, "/api/units/**", "/api/categories/**", "/api/items/**",
                                "/api/depots/**", "/api/risk-zones/**").authenticated()
                        .requestMatchers("/api/units/**", "/api/categories/**", "/api/items/**",
                                "/api/risk-zones/**").hasRole("PLANNER")
                        // звіти
                        .requestMatchers(HttpMethod.POST, "/api/reports/upload").hasAnyRole("USER", "OPERATOR", "PLANNER")
                        .requestMatchers(HttpMethod.GET, "/api/reports/**").hasAnyRole("USER", "OPERATOR", "PLANNER")
                        .requestMatchers("/api/reports/**").hasAnyRole("OPERATOR", "PLANNER")
                        // запити на МТЗ
                        .requestMatchers(HttpMethod.POST, "/api/requests").hasRole("USER")
                        .requestMatchers(HttpMethod.GET, "/api/requests").hasAnyRole("USER", "PLANNER")
                        .requestMatchers("/api/requests/**").hasRole("PLANNER")
                        // аналітика, маршрути, доставки
                        .requestMatchers("/api/analytics/**").hasAnyRole("PLANNER", "ANALYST")
                        .requestMatchers("/api/routes/**").hasRole("PLANNER")
                        .requestMatchers(HttpMethod.GET, "/api/deliveries").hasAnyRole("PLANNER", "LOGIST", "ANALYST")
                        .requestMatchers("/api/deliveries/**").hasAnyRole("PLANNER", "LOGIST")
                        .requestMatchers("/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();   
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.origin}") String origin) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(List.of(origin));
        cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cfg.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cfg);
        return source;
    }
}
