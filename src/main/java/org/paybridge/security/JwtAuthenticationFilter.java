package org.paybridge.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.paybridge.exception.BusinessException;
import org.paybridge.exception.ErrorCode;
import org.paybridge.exception.ErrorResponse;
import tools.jackson.databind.ObjectMapper;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService customUserDetailsService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = extractToken(request);

        if (token != null) {
            try {
                jwtTokenProvider.validateToken(token);

                if (!JwtTokenProvider.TOKEN_TYPE_ACCESS.equals(jwtTokenProvider.getTokenType(token))) {
                    log.warn("JWT authentication failed: not an access token uri={}", request.getRequestURI());
                    SecurityContextHolder.clearContext();
                    writeErrorResponse(response, ErrorCode.INVALID_TOKEN);
                    return;
                }

                Long userId = jwtTokenProvider.getUserIdFromToken(token);
                UserDetails userDetails = customUserDetailsService.loadUserById(userId);

                if (!userDetails.isEnabled()) {
                    log.warn("JWT authentication failed: deactivated user uri={}", request.getRequestURI());
                    SecurityContextHolder.clearContext();
                    writeErrorResponse(response, ErrorCode.USER_DEACTIVATED);
                    return;
                }

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (BusinessException e) {
                log.warn("JWT authentication failed: {} uri={}", e.getErrorCode().name(), request.getRequestURI());
                SecurityContextHolder.clearContext();
                writeErrorResponse(response, e.getErrorCode());
                return;
            } catch (UsernameNotFoundException e) {
                // 토큰은 유효하지만 사용자 행이 사라진 경우. 필터는 DispatcherServlet 외부이므로
                // 여기서 잡지 않으면 GlobalExceptionHandler가 적용되지 않아 컨테이너 기본 500 HTML이 나간다.
                // 예외 메시지에 사용자 식별자가 포함되므로 로그로 내보내지 않는다.
                // docs/EXCEPTION_FINDINGS.md E-5 참고.
                log.warn("JWT authentication failed: user not found uri={}", request.getRequestURI());
                SecurityContextHolder.clearContext();
                writeErrorResponse(response, ErrorCode.INVALID_TOKEN);
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private void writeErrorResponse(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ErrorResponse.of(errorCode)));
    }

    private String extractToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return null;
    }
}
