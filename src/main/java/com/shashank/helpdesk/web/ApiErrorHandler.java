package com.shashank.helpdesk.web;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.time.Instant;
import java.util.*;

@RestControllerAdvice
public class ApiErrorHandler {
    public record ErrorPayload(int status,String message,Instant timestamp,Map<String,String> fields){}
    private ResponseEntity<ErrorPayload> error(HttpStatus status,String msg,Map<String,String> fields){return ResponseEntity.status(status).body(new ErrorPayload(status.value(),msg,Instant.now(),fields));}
    @ExceptionHandler(ApiException.class) public ResponseEntity<ErrorPayload> handle(ApiException e){return error(e.getStatus(),e.getMessage(),Map.of());}
    @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<ErrorPayload> invalid(MethodArgumentNotValidException e){
        Map<String,String> fields=new TreeMap<>();e.getBindingResult().getFieldErrors().forEach(f->fields.putIfAbsent(f.getField(),f.getDefaultMessage()));return error(HttpStatus.BAD_REQUEST,"Check the highlighted fields.",fields);
    }
    @ExceptionHandler({HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class}) public ResponseEntity<ErrorPayload> malformed(Exception e){return error(HttpStatus.BAD_REQUEST,"Invalid or malformed request value.",Map.of());}
    @ExceptionHandler(OptimisticLockingFailureException.class) public ResponseEntity<ErrorPayload> conflict(Exception e){return error(HttpStatus.CONFLICT,"Ticket changed in another session. Refresh and try again.",Map.of());}
}
