package com.nyxos.identity.domain;

import java.util.List;

/**
 * Anti-Corruption Layer (ACL) interface isolating NyxOS domain from Active Directory / LDAP details.
 */
public interface DirectoryGateway {

  record DirectoryUser(String distinguishedName, String username, List<String> groups) {}

  DirectoryUser createUser(String email, String displayName, String rawPassword);

  DirectoryUser authenticate(String email, String rawPassword);

  default void updatePassword(String email, String newRawPassword) {
    // Implemented by Active Directory / LDAP adapter
  }
}