package com.campusride.common.exceptions;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(EmailAlreadyExistsException.class)
  public ResponseEntity<ErrorResponse> handleEmailAlreadyExists(
      EmailAlreadyExistsException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleValidation(
      MethodArgumentNotValidException ex, HttpServletRequest request) {
    String message =
        ex.getBindingResult().getFieldErrors().stream()
            .findFirst()
            .map(error -> error.getField() + ": " + error.getDefaultMessage())
            .orElse("Validation failed");

    return buildErrorResponse(HttpStatus.BAD_REQUEST, message, request.getRequestURI());
  }

  @ExceptionHandler(org.springframework.security.core.AuthenticationException.class)
  public ResponseEntity<ErrorResponse> handleAuthentication(
      org.springframework.security.core.AuthenticationException ex, HttpServletRequest request) {
    return buildErrorResponse(
        HttpStatus.UNAUTHORIZED, "Authentication failed", request.getRequestURI());
  }

  @ExceptionHandler({
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
    org.springframework.web.bind.MissingServletRequestParameterException.class
  })
  public ResponseEntity<ErrorResponse> handleMalformedRequest(
      Exception ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.BAD_REQUEST, "Invalid request", request.getRequestURI());
  }

  @ExceptionHandler(RideNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleRideNotFound(
      RideNotFoundException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(RideAccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleRideAccessDenied(
      RideAccessDeniedException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.FORBIDDEN, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(RideAlreadyCancelledException.class)
  public ResponseEntity<ErrorResponse> handleRideAlreadyCancelled(
      RideAlreadyCancelledException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(BookingNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleBookingNotFound(
      BookingNotFoundException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler({BookingAccessDeniedException.class})
  public ResponseEntity<ErrorResponse> handleBookingAccessDenied(
      BookingAccessDeniedException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.FORBIDDEN, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler({
    DuplicateBookingException.class,
    InsufficientSeatsException.class,
    InvalidBookingStateException.class,
    OwnRideBookingException.class
  })
  public ResponseEntity<ErrorResponse> handleBookingConflict(
      RuntimeException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(ChatAccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleChatAccessDenied(
      ChatAccessDeniedException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.FORBIDDEN, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ErrorResponse> handleBadArgument(
      IllegalArgumentException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleGeneralException(
      Exception ex, HttpServletRequest request) {
    return buildErrorResponse(
        HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error", request.getRequestURI());
  }

  @ExceptionHandler(NotificationNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotificationNotFound(
      NotificationNotFoundException ex, HttpServletRequest request) {
    return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(InvalidRideStateException.class)
  public ResponseEntity<ErrorResponse> handleInvalidRideState(
      InvalidRideStateException ex, HttpServletRequest request) {

    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(RatingAccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleRatingAccessDenied(
      RatingAccessDeniedException ex, HttpServletRequest request) {

    return buildErrorResponse(HttpStatus.FORBIDDEN, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(RatingConflictException.class)
  public ResponseEntity<ErrorResponse> handleRatingConflict(
      RatingConflictException ex, HttpServletRequest request) {

    return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), request.getRequestURI());
  }

  @ExceptionHandler(UserNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleUserNotFound(
      UserNotFoundException ex, HttpServletRequest request) {

    return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI());
  }

  private ResponseEntity<ErrorResponse> buildErrorResponse(
      HttpStatus status, String message, String path) {
    ErrorResponse response =
        new ErrorResponse(
            LocalDateTime.now(), status.value(), status.getReasonPhrase(), message, path);

    return ResponseEntity.status(status).body(response);
  }
}
