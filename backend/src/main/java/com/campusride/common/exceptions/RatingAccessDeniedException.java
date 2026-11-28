package com.campusride.common.exceptions;

public class RatingAccessDeniedException extends RuntimeException {

  public RatingAccessDeniedException() {
    super("Only the driver and accepted passengers can rate each other");
  }
}
