package edu.epam.fop.web;

import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:securitytest;DB_CLOSE_DELAY=-1", "app.bootstrap.password="})
@AutoConfigureMockMvc
class SecurityIntegrationTest {
 @Autowired MockMvc mvc;
 @Autowired JdbcTemplate db;
 @Autowired UserService users;
 @Autowired PasswordEncoder encoder;
 @BeforeEach void setup() {
  db.update("DELETE FROM user_roles"); db.update("DELETE FROM users");
  db.update("DELETE FROM students"); db.update("DELETE FROM courses");
  db.update("INSERT INTO students(id,name) VALUES (1,'Alice')");
  db.update("INSERT INTO courses(id,name) VALUES (1,'Math')");
 }
 static Stream<Arguments> permissions() {
  return Stream.of("ANONYMOUS","STUDENT","PROFESSOR","ADMIN").flatMap(role -> Stream.of(
   Arguments.of(role,"GET","/api/courses",200),
   Arguments.of(role,"GET","/api/courses/1",200),
   Arguments.of(role,"GET","/api/students",role.equals("ANONYMOUS")?401:200),
   Arguments.of(role,"GET","/api/students/1",role.equals("ANONYMOUS")?401:200),
   Arguments.of(role,"PUT","/api/students/1",role.equals("ADMIN")||role.equals("PROFESSOR")?200:role.equals("ANONYMOUS")?401:403),
   Arguments.of(role,"POST","/api/students",restricted(role,201)),
   Arguments.of(role,"DELETE","/api/students/1",restricted(role,204)),
   Arguments.of(role,"POST","/api/courses",restricted(role,201)),
   Arguments.of(role,"PUT","/api/courses/1",restricted(role,200)),
   Arguments.of(role,"DELETE","/api/courses/1",restricted(role,204)),
   Arguments.of(role,"GET","/api/admin/users",restricted(role,200)),
   Arguments.of(role,"POST","/api/admin/users",restricted(role,201))
  ));
 }
 static int restricted(String role,int success) { return role.equals("ADMIN")?success:role.equals("ANONYMOUS")?401:403; }
 @ParameterizedTest @MethodSource("permissions")
 void accessMatrix(String role,String method,String path,int expected) throws Exception {
  MockHttpServletRequestBuilder req=request(org.springframework.http.HttpMethod.valueOf(method),path)
   .contentType(MediaType.APPLICATION_JSON).content(path.startsWith("/api/admin")?
    "{\"username\":\"newuser\",\"password\":\"password123\",\"roles\":[\"STUDENT\"]}":"{\"name\":\"Updated\"}");
  if(!role.equals("ANONYMOUS")) req.with(user("test").roles(role));
  mvc.perform(req).andExpect(status().is(expected));
 }
 @Test void databaseAuthenticationReflectsAccountChanges() throws Exception {
  var admin=users.create(new UserService.UserRequest("admin","adminpass",Set.of(UserService.Role.ADMIN)));
  String body="{\"username\":\"learner\",\"password\":\"password123\",\"roles\":[\"STUDENT\"]}";
  mvc.perform(post("/api/admin/users").with(httpBasic("admin","adminpass")).contentType(MediaType.APPLICATION_JSON).content(body))
   .andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist());
  var learner=users.list().stream().filter(u->u.username().equals("learner")).findFirst().orElseThrow();
  String hash=db.queryForObject("SELECT password FROM users WHERE id=?",String.class,learner.id());
  assertNotEquals("password123",hash); assertTrue(encoder.matches("password123",hash));
  mvc.perform(get("/api/students").with(httpBasic("learner","password123"))).andExpect(status().isOk());
  mvc.perform(put("/api/students/1").with(httpBasic("learner","password123")).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Bob\"}")) .andExpect(status().isForbidden());
  users.update(learner.id(),new UserService.UserRequest("learner","changedpass",Set.of(UserService.Role.PROFESSOR)));
  mvc.perform(get("/api/students").with(httpBasic("learner","password123"))).andExpect(status().isUnauthorized());
  mvc.perform(put("/api/students/1").with(httpBasic("learner","changedpass")).contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Bob\"}")) .andExpect(status().isOk());
  mvc.perform(delete("/api/admin/users/"+learner.id()).with(httpBasic("admin","adminpass"))).andExpect(status().isNoContent());
  mvc.perform(get("/api/students").with(httpBasic("learner","changedpass"))).andExpect(status().isUnauthorized());
 }
 @Test void validationAndDuplicateUser() throws Exception {
  users.create(new UserService.UserRequest("admin","adminpass",Set.of(UserService.Role.ADMIN)));
  mvc.perform(post("/api/admin/users").with(httpBasic("admin","adminpass")).contentType(MediaType.APPLICATION_JSON)
   .content("{\"username\":\"admin\",\"password\":\"password123\",\"roles\":[\"STUDENT\"]}")) .andExpect(status().isConflict());
  mvc.perform(post("/api/admin/users").with(httpBasic("admin","adminpass")).contentType(MediaType.APPLICATION_JSON)
   .content("{\"username\":\"\",\"password\":\"short\",\"roles\":[]}")) .andExpect(status().isBadRequest());
 }
 @Test void onlyAdminsMayChangeAccountsOrAssignRoles() throws Exception {
  var student=users.create(new UserService.UserRequest("student","password123",Set.of(UserService.Role.STUDENT)));
  for(String role: new String[]{"STUDENT","PROFESSOR"}) {
   mvc.perform(put("/api/admin/users/"+student.id()).with(user("test").roles(role)).contentType(MediaType.APPLICATION_JSON)
    .content("{\"username\":\"student\",\"password\":\"password123\",\"roles\":[\"ADMIN\"]}")) .andExpect(status().isForbidden());
   mvc.perform(delete("/api/admin/users/"+student.id()).with(user("test").roles(role))).andExpect(status().isForbidden());
  }
 }
}
