
package com.barbearia.agendamentos.config;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .cors(cors ->
                        cors.configurationSource(corsConfigurationSource())
                )

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Requisicoes de preflight do navegador
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // Somente arquivos estáticos e rotas explícitas da SPA.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html",
                                "/admin/login", "/admin/painel", "/healthz",
                                "/favicon.ico", "/*.js", "/*.css", "/*.woff2",
                                "/assets/**", "/media/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/", "/healthz",
                                "/index.html", "/favicon.ico", "/*.js", "/*.css").permitAll()

                        // Autenticacao publica
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/auth/login", "/api/auth/recuperar-senha"
                        ).permitAll()

                        .requestMatchers(HttpMethod.POST, "/api/auth/conta/administradores").hasRole("ADMIN")
                        .requestMatchers("/api/auth/conta/**").hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Consultas publicas para agendamento
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/agendamentos/disponiveis",
                                "/api/agendamentos/dias-sem-horarios",
                                "/api/agendamentos/dia-disponivel",
                                "/api/agendamentos/dias-bloqueados"
                        ).permitAll()

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/agendamentos"
                        ).permitAll()

                        // Cartão: consulta via token opaco, nunca por telefone isolado.
                        .requestMatchers(HttpMethod.POST, "/api/fidelidade/cartao").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/api/fidelidade/atendimentos/*/correcao").hasRole("ADMIN")
                        .requestMatchers("/api/fidelidade/**").hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Consulta autenticada de disponibilidades
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/dias-disponiveis/gerenciar/**"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Consultas publicas para clientes
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/dias-disponiveis",
                                "/api/dias-disponiveis/barbeiro/**",
                                "/api/barbeiros",
                                "/api/servicos"
                        ).permitAll()

                        // Operacoes exclusivas do ADMIN
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/servicos/todos"
                        ).hasRole("ADMIN")

                        .requestMatchers("/api/servicos/meus", "/api/servicos/meus/**")
                        .hasAnyRole("ADMIN", "FUNCIONARIO")
                        .requestMatchers("/api/servicos/**")
                        .hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/barbeiros/todos"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/barbeiros/*"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/barbeiros"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/barbeiros/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/barbeiros/**"
                        ).hasRole("ADMIN")

                        .requestMatchers(
                                HttpMethod.DELETE,
                                "/api/barbeiros/**"
                        ).hasRole("ADMIN")

                        // Agenda: ADMIN global; FUNCIONARIO somente seu barbeiro (validado no service).
                        .requestMatchers(HttpMethod.POST, "/api/dias-disponiveis")
                        .hasAnyRole("ADMIN", "FUNCIONARIO")
                        .requestMatchers(HttpMethod.DELETE, "/api/dias-disponiveis/**")
                        .hasAnyRole("ADMIN", "FUNCIONARIO")
                        .requestMatchers("/api/bloqueios/**")
                        .hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Dados de clientes: usuarios autenticados
                        .requestMatchers("/api/clientes/**")
                        .hasRole("ADMIN")

                        // Listagem interna de agendamentos
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/agendamentos"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/agendamentos/barbeiro/**"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Busca individual de agendamento
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/agendamentos/*"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Cancelamento
                        .requestMatchers(
                                HttpMethod.PATCH,
                                "/api/agendamentos/*/cancelar"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Reagendamento
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/agendamentos/*/reagendar"
                        ).hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Rota de máquina isolada; o controller exige segredo dedicado, sem autoridade de usuário.
                        .requestMatchers(HttpMethod.POST, "/api/jobs/retornos").permitAll()
                        .requestMatchers("/api/notificacoes/**").hasAnyRole("ADMIN", "FUNCIONARIO")

                        // Qualquer outra rota exige autenticacao
                        .anyRequest().authenticated()
                )

                .addFilterBefore(
                        jwtFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        // Depois do CORS, antes de autenticacao e acesso ao banco.
        http.addFilterBefore(new LimiteRequisicoesPublicas(), JwtFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(allowedOrigins));

        configuration.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of("*"));

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
