package com.campusride.common.exceptions;

public class InvalidRideStateException extends RuntimeException {

  public InvalidRideStateException(String message) {
    super(message);
  }
}
