package com.gplanet.commerce.configs;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * Configuration properties of the public demo.
 * No account is protected by default, so outside the demo deployment the application behaves as usual.
 * 
 * @author Gustavo
 * @version 1.0
 */
@Data
@Component
@ConfigurationProperties(prefix = "demo")
public class DemoProperties {
  /**
   * Emails of the shared demo accounts, whose email, password and role can't be changed, so no visitor can lock the
   * others out of them.
   */
  private List<String> protectedAccounts = List.of();

  /**
   * Checks whether an account is one of the protected demo accounts, ignoring the case of the email.
   * 
   * @param email The email of the account
   * @return true if the account is protected
   */
  public boolean isProtectedAccount(String email) {
    return email != null && protectedAccounts.stream().anyMatch(email::equalsIgnoreCase);
  }
}
