package com.portafolio.saasventas.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserDetailsService userDetailsService;

    // Inyectamos la máquina de tokens y el servicio que buscará en nuestra base de datos
    public JwtAuthenticationFilter(JwtService jwtService, UserDetailsService userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        // 1. El Frontend enviará el Token en una cabecera llamada "Authorization"
        final String authHeader = request.getHeader("Authorization");
        final String jwt;
        final String userEmail;

        // 2. Si no hay cabecera o no empieza con "Bearer ", lo dejamos pasar sin autenticar.
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 3. Extraemos el Token (Cortamos los primeros 7 caracteres: "Bearer ")
        jwt = authHeader.substring(7);
        
        try {
            // 4. Extraemos el usuario (email) desde el Token usando nuestra máquina JwtService
            userEmail = jwtService.extraerUsername(jwt);

            // 5. Si el Token tiene un usuario y este aún no ha sido autenticado en la memoria del servidor...
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                
                // Buscamos a ese usuario en PostgreSQL
                UserDetails userDetails = this.userDetailsService.loadUserByUsername(userEmail);

                // Verificamos si el Token es válido y no está vencido
                if (jwtService.esTokenValido(jwt, userDetails)) {
                    
                    // Si es válido, creamos una credencial de acceso oficial para Spring Security
                    UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                            userDetails,
                            null,
                            userDetails.getAuthorities()
                    );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    
                    // Lo registramos como "Logueado y Autorizado"
                    SecurityContextHolder.getContext().setAuthentication(authToken);

                    // =======================================================================
                    // 👇 MAGIA MULTI-TENANT: Extraemos la empresa y la inyectamos a la fuerza
                    // =======================================================================
                    String empresaId = jwtService.extraerEmpresaId(jwt);
                    request.setAttribute("empresaId", empresaId); 
                }
            }
        } catch (io.jsonwebtoken.JwtException e) {
            // Capturamos cualquier error del JWT (vencido, mal formado, firma inválida)
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\": \"Unauthorized\", \"message\": \"Token JWT inválido o expirado\"}");
            return;
        }
        
        // 6. Finalmente, dejamos que la petición continúe su camino hacia el Controlador
        filterChain.doFilter(request, response);
    }
}
