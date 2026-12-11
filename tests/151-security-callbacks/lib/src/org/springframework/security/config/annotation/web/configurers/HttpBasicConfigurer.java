package org.springframework.security.config.annotation.web.configurers;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
// The configurer keeps the entry point; the filter it builds (not modelled here) calls it.
public class HttpBasicConfigurer {
    private AuthenticationEntryPoint entryPoint;
    public HttpBasicConfigurer() { authenticationEntryPoint(new LoginUrlAuthenticationEntryPoint()); }
    public HttpBasicConfigurer authenticationEntryPoint(AuthenticationEntryPoint entryPoint) {
        this.entryPoint = entryPoint;
        return this;
    }
}
