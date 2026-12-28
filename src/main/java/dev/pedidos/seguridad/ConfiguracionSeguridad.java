package dev.pedidos.seguridad;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableMethodSecurity
class ConfiguracionSeguridad {

	private static final String CALCULO_PUBLICO = "/api/v1/pedidos/calculo";
	private static final String[] PAGINAS_PUBLICAS = {
			"/", "/index.html", "/*.css", "/*.js", "/*.csv", "/webjars/**", "/entrar",
			"/docs", "/swagger-ui/**", "/v3/api-docs/**" };

	private static final String POLITICA_DE_CONTENIDO = "default-src 'self'; img-src 'self' data:; "
			+ "style-src 'self' 'unsafe-inline'; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

	@Bean
	SecurityFilterChain reglasDeAcceso(HttpSecurity http, SessionRegistry sesiones) throws Exception {
		return http
				.authorizeHttpRequests(rutas -> rutas
						.dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.ERROR).permitAll()
						.requestMatchers(HttpMethod.GET, PAGINAS_PUBLICAS).permitAll()
						.requestMatchers(HttpMethod.POST, CALCULO_PUBLICO).permitAll()
						.requestMatchers("/usuarios/**", "/productos/nuevo", "/productos/importar", "/productos/*/editar",
								"/resumen", "/ciclo", "/ventas/*/cancelar")
						.hasRole("ADMIN")
						.requestMatchers("/productos/*/ajuste", "/productos/*/movimientos").hasAnyRole("ADMIN", "BODEGA")
						.requestMatchers("/ventas/**", "/pedidos/nuevo", "/pedidos/*/cancelar").hasAnyRole("ADMIN", "VENDEDOR")
						.requestMatchers("/traspaso", "/pedidos/*/recepcion").hasAnyRole("ADMIN", "BODEGA")
						.requestMatchers("/productos", "/pedidos", "/pedidos/*", "/mi-clave").authenticated()
						// Una ruta nueva queda cerrada hasta que alguien decida quién puede usarla.
						.anyRequest().denyAll())
				// El cálculo público no usa la sesión ni guarda nada, así que no necesita protección CSRF.
				.csrf(csrf -> csrf.ignoringRequestMatchers(CALCULO_PUBLICO))
				.formLogin(entrada -> entrada
						.loginPage("/entrar")
						.usernameParameter("usuario")
						.passwordParameter("clave")
						.defaultSuccessUrl("/productos")
						.failureUrl("/entrar?error")
						.permitAll())
				.logout(salida -> salida.logoutUrl("/salir").logoutSuccessUrl("/entrar?salida"))
				.sessionManagement(sesion -> sesion
						.maximumSessions(-1)
						.sessionRegistry(sesiones)
						.expiredUrl("/entrar?vencida"))
				.headers(cabeceras -> cabeceras
						.contentSecurityPolicy(politica -> politica.policyDirectives(POLITICA_DE_CONTENIDO)))
				.build();
	}

	@Bean
	PasswordEncoder codificadorDeClaves() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	SessionRegistry registroDeSesiones() {
		return new SessionRegistryImpl();
	}

	@Bean
	HttpSessionEventPublisher avisosDeSesion() {
		return new HttpSessionEventPublisher();
	}
}
