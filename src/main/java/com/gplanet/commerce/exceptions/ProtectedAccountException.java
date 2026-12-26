package com.gplanet.commerce.exceptions;

/**
 * Exception thrown when a request would change the email, password or role of one of the shared demo accounts.
 * 
 * @author Gustavo
 * @version 1.0
 */
public class ProtectedAccountException extends RuntimeException {
  /**
   * Creates a new protected account exception.
   * 
   * @param message The detailed message explaining which change is not allowed
   */
  public ProtectedAccountException(String message) {
    super(message);
  }
}
