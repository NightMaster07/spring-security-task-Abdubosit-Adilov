package edu.epam.fop.web;
import java.net.URI;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/admin/users")
public class UserController {
 private final UserService users;
 public UserController(UserService users) { this.users=users; }
 @GetMapping public List<UserService.UserView> list() { return users.list(); }
 @GetMapping("/{id}") public UserService.UserView get(@PathVariable long id) { return users.get(id); }
 @PostMapping public ResponseEntity<UserService.UserView> create(@Valid @RequestBody UserService.UserRequest request) {
  var user=users.create(request); return ResponseEntity.created(URI.create("/api/admin/users/"+user.id())).body(user);
 }
 @PutMapping("/{id}") public UserService.UserView update(@PathVariable long id,@Valid @RequestBody UserService.UserRequest request) { return users.update(id,request); }
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id) { users.delete(id); }
}
