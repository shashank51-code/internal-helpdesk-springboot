package com.shashank.helpdesk.config;

import com.shashank.helpdesk.repo.UserRepository;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfiguration {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder();}
    @Bean UserDetailsService userDetailsService(UserRepository repo){return username->repo.findByUsername(username.trim().toLowerCase(java.util.Locale.ROOT)).map(u->User.withUsername(u.getUsername()).password(u.getPasswordHash()).roles(u.getRole().name()).build()).orElseThrow(()->new UsernameNotFoundException("Invalid credentials"));}
    @Bean SecurityFilterChain security(HttpSecurity http)throws Exception{
        http.authorizeHttpRequests(a->a.requestMatchers(org.springframework.http.HttpMethod.POST,"/api/signup").permitAll().requestMatchers("/","/index.html","/styles.css","/app.js","/favicon.svg","/api/csrf","/actuator/health","/error","/login").permitAll().anyRequest().authenticated())
            .csrf(c->c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse()).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .formLogin(f->f.loginPage("/").loginProcessingUrl("/login").successHandler((req,res,auth)->res.setStatus(204)).failureHandler((req,res,e)->jsonError(res,401,"Invalid username or password.")))
            .logout(l->l.logoutUrl("/logout").logoutSuccessHandler((req,res,auth)->res.setStatus(204)))
            .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->jsonError(res,401,"Sign in required.")).accessDeniedHandler((req,res,ex)->jsonError(res,403,"Forbidden or missing security token.")))
            .requestCache(c->c.disable());
        return http.build();
    }
    private void jsonError(HttpServletResponse res,int status,String message)throws java.io.IOException{res.setStatus(status);res.setContentType("application/json");res.getWriter().write("{\"status\":"+status+",\"message\":\""+message+"\"}");}
}
