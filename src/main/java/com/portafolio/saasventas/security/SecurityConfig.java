package com.portafolio.saasventas.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final AuthenticationProvider authenticationProvider;

    @Value("${cors.allowed-origins}")
    private List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthFilter, AuthenticationProvider authenticationProvider) {
        this.jwtAuthFilter = jwtAuthFilter;
        this.authenticationProvider = authenticationProvider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/swagger-ui/**", 
                    "/swagger-ui.html",
                    "/v3/api-docs", 
                    "/v3/api-docs/**", 
                    "/api/auth/**", 
                    "/error"
                ).permitAll()
                .requestMatchers(HttpMethod.DELETE, "/**").hasAuthority("ADMIN") 
                .requestMatchers("/api/productos/empresa/*/metricas").hasAuthority("ADMIN") 
                .requestMatchers("/api/auditoria/**").hasAuthority("ADMIN") 
                .requestMatchers("/api/usuarios/**", "/api/empresas/**").hasAuthority("ADMIN") 
                .requestMatchers(HttpMethod.POST, "/api/productos", "/api/categorias").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/productos/*", "/api/categorias/*").hasAuthority("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/productos/*/movimientos").hasAnyAuthority("ADMIN", "ALMACEN")
                
                //  1. REGLAS ESPECÍFICAS PRIMERO
                .requestMatchers(HttpMethod.PUT, "/api/ventas/*/cobrar", "/api/ventas/*/anular").hasAnyAuthority("ADMIN", "CAJERO")
                .requestMatchers(HttpMethod.GET, "/api/ventas/hoja-ruta/pdf").hasAnyAuthority("ADMIN", "ALMACEN")
                
                //  2. REGLAS GENERALES DESPUÉS (Se agregó ALMACEN aquí para que Fabricio pueda ver los despachos)
                .requestMatchers("/api/ventas/**", "/api/clientes/**").hasAnyAuthority("ADMIN", "CAJERO", "CONSULTOR", "ALMACEN")
                
                .requestMatchers(HttpMethod.GET, "/api/productos/**", "/api/categorias/**").hasAnyAuthority("ADMIN", "CAJERO", "CONSULTOR", "ALMACEN")
                .anyRequest().authenticated()
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authenticationProvider(authenticationProvider)
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}