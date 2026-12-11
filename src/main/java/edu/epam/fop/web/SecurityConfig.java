package edu.epam.fop.web;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import static org.springframework.http.HttpMethod.*;
@Configuration
public class SecurityConfig {
 @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
 @Bean UserDetailsService userDetailsService(JdbcTemplate db) {
  return username -> {
   var users = db.query("SELECT id, username, password FROM users WHERE username=?", (rs,n) -> {
    var roles = db.queryForList("SELECT role_name FROM user_roles WHERE user_id=?", String.class, rs.getLong("id"));
    return User.withUsername(rs.getString("username")).password(rs.getString("password")).roles(roles.toArray(String[]::new)).build();
   }, username);
   if (users.isEmpty()) throw new UsernameNotFoundException("Unknown user");
   return users.get(0);
  };
 }
 @Bean SecurityFilterChain security(HttpSecurity http) throws Exception {
  return http
   // This API accepts credentials explicitly on each request; it has no cookie login.
   .csrf(csrf -> csrf.disable())
   .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .requestCache(c -> c.disable())
   .httpBasic(Customizer.withDefaults())
   .authorizeHttpRequests(a -> a
    .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll()
    .requestMatchers("/api/admin/**").hasRole("ADMIN")
    .requestMatchers(GET, "/api/courses", "/api/courses/**").permitAll()
    .requestMatchers(GET, "/api/students", "/api/students/**").authenticated()
    .requestMatchers(PUT, "/api/students/*").hasAnyRole("ADMIN", "PROFESSOR")
    .requestMatchers(POST, "/api/students", "/api/courses").hasRole("ADMIN")
    .requestMatchers(PUT, "/api/courses/*").hasRole("ADMIN")
    .requestMatchers(DELETE, "/api/students/*", "/api/courses/*").hasRole("ADMIN")
    .anyRequest().denyAll()).build();
 }
}
