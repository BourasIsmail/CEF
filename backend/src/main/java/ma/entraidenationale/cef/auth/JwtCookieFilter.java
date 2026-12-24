package ma.entraidenationale.cef.auth;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Authentifie la requête à partir du cookie {@code cef_access}. Un jeton invalide laisse la requête anonyme (401). */
public class JwtCookieFilter extends OncePerRequestFilter {

    private final TokenService tokens;

    public JwtCookieFilter(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (SecurityContextHolder.getContext().getAuthentication() == null && request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (AuthCookies.ACCESS.equals(cookie.getName()) && !cookie.getValue().isEmpty()) {
                    var parsed = tokens.parseToken(cookie.getValue());
                    if (parsed.isPresent()) {
                        var principal = parsed.get().principal();
                        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken
                                .authenticated(principal, null, principal.getAuthorities()));
                        // changement de mot de passe imposé : seules les routes d'authentification restent ouvertes
                        if (parsed.get().passwordChangeRequired() && !request.getRequestURI().startsWith("/api/auth/")) {
                            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            response.setContentType("application/problem+json");
                            response.setCharacterEncoding("UTF-8");
                            response.getWriter().write("{\"title\":\"Forbidden\",\"status\":403,"
                                    + "\"detail\":\"Vous devez changer votre mot de passe\","
                                    + "\"code\":\"auth.password_change_required\"}");
                            return;
                        }
                    }
                    break;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
