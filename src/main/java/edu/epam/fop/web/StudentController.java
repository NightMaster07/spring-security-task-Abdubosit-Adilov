package edu.epam.fop.web;
import java.net.URI;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
@RequestMapping("/api/students")
public class StudentController {
 public record Input(@NotBlank @Size(max=100) String name) {}
 public record Resource(long id,String name) {}
 private final JdbcTemplate db;
 public StudentController(JdbcTemplate db) { this.db=db; }
 @GetMapping public List<Resource> list() { return db.query("SELECT id,name FROM students ORDER BY id",(rs,n)->new Resource(rs.getLong(1),rs.getString(2))); }
 @GetMapping("/{id}") public Resource get(@PathVariable long id) { return db.query("SELECT id,name FROM students WHERE id=?",(rs,n)->new Resource(rs.getLong(1),rs.getString(2)),id).stream().findFirst().orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND)); }
 @PostMapping public ResponseEntity<Resource> create(@Valid @RequestBody Input input) {
  KeyHolder key=new GeneratedKeyHolder();
  db.update(con->{ var ps=con.prepareStatement("INSERT INTO students(name) VALUES (?)",new String[]{"id"}); ps.setString(1,input.name()); return ps; },key);
  var resource=get(Objects.requireNonNull(key.getKey()).longValue());
  return ResponseEntity.created(URI.create("/api/students/"+resource.id())).body(resource);
 }
 @PutMapping("/{id}") public Resource update(@PathVariable long id,@Valid @RequestBody Input input) {
  if(db.update("UPDATE students SET name=? WHERE id=?",input.name(),id)==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
  return get(id);
 }
 @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id) {
  if(db.update("DELETE FROM students WHERE id=?",id)==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
 }
}
