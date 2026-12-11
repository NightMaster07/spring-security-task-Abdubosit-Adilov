package edu.epam.fop.web;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class ApiErrors {
 @ExceptionHandler(DataIntegrityViolationException.class)
 ResponseEntity<ProblemDetail> conflict() {
  return ResponseEntity.status(HttpStatus.CONFLICT).body(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"The request conflicts with existing data (for example, a duplicate username)."));
 }
}
