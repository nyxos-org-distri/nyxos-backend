package com.nyxos.identity.infrastructure;

import com.nyxos.identity.domain.DirectoryGateway;
import com.nyxos.identity.domain.IdentityExceptions.DirectoryUnavailableException;
import com.nyxos.identity.domain.IdentityExceptions.InvalidCredentialsException;
import com.nyxos.identity.domain.IdentityExceptions.UserAlreadyExistsException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import javax.naming.AuthenticationException;
import javax.naming.Context;
import javax.naming.NameAlreadyBoundException;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class LdapDirectoryGateway implements DirectoryGateway {
  private static final Logger log = LoggerFactory.getLogger(LdapDirectoryGateway.class);

  private final String url;
  private final String baseDn;
  private final String bindDn;
  private final String bindPassword;
  private final boolean trustAllCerts;

  public LdapDirectoryGateway(
      @Value("${nyxos.ad.url}") String url,
      @Value("${nyxos.ad.base-dn}") String baseDn,
      @Value("${nyxos.ad.bind-dn}") String bindDn,
      @Value("${nyxos.ad.bind-password}") String bindPassword,
      @Value("${nyxos.ad.trust-all-certs:true}") boolean trustAllCerts) {
    this.url = url;
    this.baseDn = baseDn;
    this.bindDn = bindDn;
    this.bindPassword = bindPassword;
    this.trustAllCerts = trustAllCerts;
    if (trustAllCerts) {
      System.setProperty("com.sun.jndi.ldap.object.disableEndpointIdentification", "true");
    }
  }

  private Hashtable<String, String> buildEnv(String principal, String credentials) {
    Hashtable<String, String> env = new Hashtable<>();
    env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
    env.put(Context.PROVIDER_URL, url);
    env.put(Context.SECURITY_AUTHENTICATION, "simple");
    env.put(Context.SECURITY_PRINCIPAL, principal);
    env.put(Context.SECURITY_CREDENTIALS, credentials);
    env.put("com.sun.jndi.ldap.connect.timeout", "3000");
    env.put("com.sun.jndi.ldap.read.timeout", "5000");
    if (url.startsWith("ldaps://") && trustAllCerts) {
      env.put("java.naming.ldap.factory.socket", TrustAllSSLSocketFactory.class.getName());
    }
    return env;
  }

  private String toSamAccountName(String email) {
    String clean = email.toLowerCase().replaceAll("[^a-z0-9]", "");
    return clean.length() > 18 ? clean.substring(0, 18) : clean;
  }

  @Override
  @CircuitBreaker(name = "activeDirectory", fallbackMethod = "createUserFallback")
  public DirectoryUser createUser(String email, String displayName, String rawPassword) {
    String sam = toSamAccountName(email);
    String userDn = "CN=" + sam + ",CN=Users," + baseDn;
    DirContext ctx = null;
    try {
      ctx = new InitialDirContext(buildEnv(bindDn, bindPassword));

      Attributes attrs = new BasicAttributes(true);
      Attribute objClass = new BasicAttribute("objectClass");
      objClass.add("top");
      objClass.add("person");
      objClass.add("organizationalPerson");
      objClass.add("user");
      attrs.put(objClass);
      attrs.put("cn", sam);
      attrs.put("sAMAccountName", sam);
      attrs.put("userPrincipalName", email.toLowerCase());
      attrs.put("mail", email.toLowerCase());
      attrs.put("displayName", displayName);

      ctx.createSubcontext(userDn, attrs);

      // Set AD unicodePwd and enable NORMAL_ACCOUNT (512) over LDAPS
      byte[] quotedPwd = ("\"" + rawPassword + "\"").getBytes(StandardCharsets.UTF_16LE);
      ModificationItem[] mods = new ModificationItem[] {
        new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("unicodePwd", quotedPwd)),
        new ModificationItem(DirContext.REPLACE_ATTRIBUTE, new BasicAttribute("userAccountControl", "512"))
      };
      ctx.modifyAttributes(userDn, mods);

      // Add user to NyxOS-Guests group if present
      try {
        String guestGroupDn = "CN=NyxOS-Guests,CN=Users," + baseDn;
        ModificationItem[] grpMod = new ModificationItem[] {
          new ModificationItem(DirContext.ADD_ATTRIBUTE, new BasicAttribute("member", userDn))
        };
        ctx.modifyAttributes(guestGroupDn, grpMod);
      } catch (NamingException ex) {
        log.warn("Could not add {} to NyxOS-Guests group: {}", userDn, ex.getMessage());
      }

      log.info("Created Active Directory user {}", userDn);
      return new DirectoryUser(userDn, email.toLowerCase(), List.of("NyxOS-Guests"));
    } catch (NameAlreadyBoundException e) {
      throw new UserAlreadyExistsException("User already exists in Active Directory: " + email);
    } catch (NamingException e) {
      throw new DirectoryUnavailableException("Active Directory error during user creation: " + e.getMessage(), e);
    } finally {
      closeQuietly(ctx);
    }
  }

  public DirectoryUser createUserFallback(String email, String displayName, String rawPassword, Throwable t) {
    if (t instanceof UserAlreadyExistsException ex) { throw ex; }
    log.error("Active Directory circuit breaker fallback on createUser: {}", t.getMessage());
    throw new DirectoryUnavailableException("Active Directory is temporarily unavailable", t);
  }

  @Override
  @CircuitBreaker(name = "activeDirectory", fallbackMethod = "authenticateFallback")
  public DirectoryUser authenticate(String email, String rawPassword) {
    String sam = toSamAccountName(email);
    String userDn = "CN=" + sam + ",CN=Users," + baseDn;
    DirContext userCtx = null;
    try {
      // Bind directly as the user to verify credentials against Active Directory
      userCtx = new InitialDirContext(buildEnv(userDn, rawPassword));
      List<String> groups = new ArrayList<>();
      Attributes attrs = userCtx.getAttributes(userDn, new String[] {"memberOf"});
      Attribute memberOf = attrs.get("memberOf");
      if (memberOf != null) {
        NamingEnumeration<?> all = memberOf.getAll();
        while (all.hasMore()) {
          groups.add(String.valueOf(all.next()));
        }
      }
      return new DirectoryUser(userDn, email.toLowerCase(), groups);
    } catch (AuthenticationException e) {
      throw new InvalidCredentialsException("Invalid email or password");
    } catch (NamingException e) {
      throw new DirectoryUnavailableException("Active Directory error during authentication: " + e.getMessage(), e);
    } finally {
      closeQuietly(userCtx);
    }
  }

  public DirectoryUser authenticateFallback(String email, String rawPassword, Throwable t) {
    if (t instanceof InvalidCredentialsException ex) { throw ex; }
    log.error("Active Directory circuit breaker fallback on authenticate: {}", t.getMessage());
    throw new DirectoryUnavailableException("Active Directory is temporarily unavailable", t);
  }

  private void closeQuietly(DirContext ctx) {
    if (ctx != null) {
      try { ctx.close(); } catch (NamingException ignored) {}
    }
  }
}