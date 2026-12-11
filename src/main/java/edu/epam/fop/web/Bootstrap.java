package edu.epam.fop.web;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.stereotype.Component;
@Component
public class Bootstrap implements ApplicationRunner {
 private final UserService users;
 private final String username,password;
 public Bootstrap(UserService users,@Value("${app.bootstrap.username}") String username,@Value("${app.bootstrap.password}") String password) {
  this.users=users; this.username=username; this.password=password;
 }
 public void run(ApplicationArguments args) {
  if(!password.isBlank() && users.list().isEmpty()) {
   if(username.isBlank() || password.length()<8 || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72) throw new IllegalArgumentException("Bootstrap username and password must meet user constraints");
   users.create(new UserService.UserRequest(username,password,Set.of(UserService.Role.ADMIN)));
  }
 }
}
