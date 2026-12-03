
package com.barbearia.agendamentos.config;

import com.barbearia.agendamentos.entity.Admin;
import com.barbearia.agendamentos.repository.AdminRepository;
import com.barbearia.agendamentos.service.JwtService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AdminRepository adminRepository;

    private static final Set<String> ROLES_PERMITIDAS =
            Set.of("ADMIN", "FUNCIONARIO");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        SecurityContextHolder.clearContext();

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null
                && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)) {

            String token = authHeader.substring(7).trim();

            if (!token.isBlank() && jwtService.validarToken(token)) {

                try {
                    String usuario = jwtService.extrairUsuario(token);
                    String role = jwtService.extrairRole(token);

                    if (usuario != null
                            && !usuario.isBlank()
                            && role != null
                            && !role.isBlank()) {

                        String roleNormalizada = role.trim().toUpperCase(Locale.ROOT);

                        if (ROLES_PERMITIDAS.contains(roleNormalizada)) {
                            Long barbeiroId = jwtService.extrairBarbeiroId(token);
                            Optional<Admin> contaAtual = adminRepository.findByUsuario(usuario.trim());

                            boolean contaValida = contaAtual.filter(admin ->
                                    Boolean.TRUE.equals(admin.getAtivo())
                                            && jwtService.validarVinculoSenha(token, admin.getSenha())
                                            && admin.getRole() != null
                                            && roleNormalizada.equals(admin.getRole().trim()
                                                    .toUpperCase(Locale.ROOT))
                                            && ("ADMIN".equals(roleNormalizada)
                                                    || Objects.equals(admin.getBarbeiroId(), barbeiroId)))
                                    .isPresent();

                            if (contaValida
                                    && (!"FUNCIONARIO".equals(roleNormalizada)
                                            || (barbeiroId != null && barbeiroId > 0))) {
                                List<SimpleGrantedAuthority> authorities =
                                        List.of(new SimpleGrantedAuthority("ROLE_" + roleNormalizada));

                                UsernamePasswordAuthenticationToken authentication =
                                        new UsernamePasswordAuthenticationToken(
                                                usuario, null, authorities);
                                authentication.setDetails(barbeiroId);
                                SecurityContextHolder.getContext().setAuthentication(authentication);
                            }
                        }
                    }

                } catch (DataAccessResourceFailureException | TransientDataAccessResourceException |
                         QueryTimeoutException | CannotCreateTransactionException e) {
                    SecurityContextHolder.clearContext();
                    response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                    response.setContentType("application/json");
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write("{\"status\":503,\"erro\":\"Agenda temporariamente indisponível. Consulte novamente.\"}");
                    return;
                } catch (RuntimeException e) {
                    SecurityContextHolder.clearContext();
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
