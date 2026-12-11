package edu.epam.fop.web;
import java.util.*;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
@Service
public class UserService {
 public record UserRequest(@NotBlank @Size(max=100) String username,
   @NotBlank @Size(min=8,max=72) String password, @NotEmpty Set<@NotNull Role> roles) {}
 public enum Role { ADMIN, PROFESSOR, STUDENT }
 public record UserView(long id, String username, Set<String> roles) {}
 private final JdbcTemplate db;
 private final PasswordEncoder encoder;
 public UserService(JdbcTemplate db, PasswordEncoder encoder) { this.db=db; this.encoder=encoder; }
 public List<UserView> list() { return db.query("SELECT id, username FROM users ORDER BY id", (rs,n) -> view(rs.getLong(1),rs.getString(2))); }
 private UserView view(long id,String username) {
  return new UserView(id,username,new TreeSet<>(db.queryForList("SELECT role_name FROM user_roles WHERE user_id=?",String.class,id)));
 }
 public UserView get(long id) { return db.query("SELECT username FROM users WHERE id=?", (rs,n) -> view(id,rs.getString(1)),id).stream().findFirst().orElseThrow(() -> new ResponseStatusException(NOT_FOUND)); }
 @Transactional public UserView create(UserRequest request) {
  if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) throw new ResponseStatusException(BAD_REQUEST,"Password must be at most 72 UTF-8 bytes");
  KeyHolder key=new GeneratedKeyHolder();
  db.update(con -> { var ps=con.prepareStatement("INSERT INTO users(username,password) VALUES (?,?)",new String[]{"id"}); ps.setString(1,request.username()); ps.setString(2,encoder.encode(request.password())); return ps; },key);
  long id=Objects.requireNonNull(key.getKey()).longValue();
  for (Role role:request.roles()) db.update("INSERT INTO user_roles(user_id,role_name) VALUES (?,?)",id,role.name());
  return get(id);
 }
 @Transactional public UserView update(long id, UserRequest request) {
  get(id);
  if (request.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) throw new ResponseStatusException(BAD_REQUEST,"Password must be at most 72 UTF-8 bytes");
  db.update("UPDATE users SET username=?,password=? WHERE id=?",request.username(),encoder.encode(request.password()),id);
  db.update("DELETE FROM user_roles WHERE user_id=?",id);
  for(Role role:request.roles()) db.update("INSERT INTO user_roles(user_id,role_name) VALUES (?,?)",id,role.name());
  return get(id);
 }
 public void delete(long id) { if(db.update("DELETE FROM users WHERE id=?",id)==0) throw new ResponseStatusException(NOT_FOUND); }
}
