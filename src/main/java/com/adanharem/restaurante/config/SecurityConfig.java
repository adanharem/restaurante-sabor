package com.adanharem.restaurante.config;

import com.adanharem.restaurante.model.Rol;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

/**
 * Configuración central de seguridad.
 *
 * <p>@EnableMethodSecurity es indispensable: sin esta anotación las reglas
 * @PreAuthorize de los controladores se ignoran silenciosamente.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // Repositorio de CSRF en cookie legible por JavaScript, para que fetch()
        // pueda reenviar el token en la cabecera X-XSRF-TOKEN.
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();

        // El handler plano (sin cifrado XOR) permite usar el valor de la cookie
        // tal cual como cabecera; el handler por defecto lo ofusca y no coincidiría.
        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();

        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(csrfRequestHandler)
                // SockJS negocia con POST propios que no llevan token.
                .ignoringRequestMatchers("/ws-pedidos/**")
            )
            // Garantiza que la cookie XSRF-TOKEN exista desde la primera carga.
            .addFilterAfter(new CsrfCookieFilter(), org.springframework.security.web.csrf.CsrfFilter.class)
            .authorizeHttpRequests(auth -> auth
                // ---------- Recursos públicos ----------
                .requestMatchers(
                    "/", "/menu", "/contacto", "/reservas",
                    "/login", "/registro",
                    "/style.css", "/app.js", "/favicon.ico",
                    "/css/**", "/js/**", "/assets/**", "/error/**"
                ).permitAll()

                // Catálogo visible para invitados; escritura sólo administración.
                .requestMatchers(HttpMethod.GET, "/api/productos/**").permitAll()
                .requestMatchers("/api/productos/**").hasRole(Rol.ADMIN)

                // Consultar mesas es público; reservar exige sesión; administrar, rol staff.
                .requestMatchers(HttpMethod.GET, "/api/mesas/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/mesas/*/reservar").authenticated()
                .requestMatchers("/api/mesas/**").hasAnyRole(Rol.staff())

                // Un invitado debe poder completar su compra.
                .requestMatchers(HttpMethod.POST, "/api/pedidos").permitAll()
                // Pero el listado expone el movimiento del negocio: sólo personal.
                .requestMatchers("/api/pedidos/**").hasAnyRole(Rol.staff())

                // ---------- Zona de administración ----------
                .requestMatchers("/dashboard/**").hasAnyRole(Rol.staff())

                // El tablero en vivo difunde todas las ventas conforme ocurren.
                // Sin esta regla caía en anyRequest().authenticated() y cualquier
                // cliente registrado podía suscribirse a /topic/pedidos.
                .requestMatchers("/ws-pedidos/**").hasAnyRole(Rol.staff())

                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .deleteCookies("XSRF-TOKEN")
                .permitAll()
            )
            .exceptionHandling(ex -> ex
                .accessDeniedHandler(manejadorAccesoDenegado())
                // Una petición no autenticada a /api/** debe recibir 401 en JSON.
                // Con el punto de entrada por defecto recibía un 302 hacia el
                // formulario de login, y el navegador acababa interpretando el
                // HTML del login como si fuera la respuesta de la API.
                .defaultAuthenticationEntryPointFor(
                    (request, response, authException) -> {
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write(
                            "{\"error\":\"Necesitas iniciar sesión para realizar esta acción.\"}");
                    },
                    PathPatternRequestMatcher.withDefaults().matcher("/api/**")
                )
                // Imprescindible registrar también el caso general: con una
                // única entrada, Spring la toma como punto de entrada por
                // defecto para TODA la aplicación y las páginas devolverían 401
                // en vez de redirigir al formulario de login.
                .defaultAuthenticationEntryPointFor(
                    new LoginUrlAuthenticationEntryPoint("/login"),
                    AnyRequestMatcher.INSTANCE
                )
            );

        return http.build();
    }

    /**
     * Respuesta ante un acceso denegado.
     *
     * <p>La configuración anterior usaba {@code accessDeniedPage(...)}, que
     * <em>reenvía</em> la petición a la página de error conservando el método
     * HTTP. Un PUT o un DELETE rechazado acababa en un controlador anotado con
     * {@code @GetMapping} y el navegador recibía un desconcertante 405 en lugar
     * de un 403, de modo que el JavaScript no podía distinguir «no tienes
     * permiso» de un fallo cualquiera.
     *
     * <p>Ahora las llamadas a {@code /api/**} reciben un 403 en JSON y sólo la
     * navegación normal se reenvía a la página.
     */
    private AccessDeniedHandler manejadorAccesoDenegado() {
        RequestMatcher esApi = PathPatternRequestMatcher.withDefaults().matcher("/api/**");

        AccessDeniedHandlerImpl pagina = new AccessDeniedHandlerImpl();
        pagina.setErrorPage("/acceso-denegado");

        return (request, response, excepcion) -> {
            if (esApi.matches(request)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(
                    "{\"error\":\"No tienes permisos para realizar esta acción.\"}");
                return;
            }
            pagina.handle(request, response, excepcion);
        };
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
