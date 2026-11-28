package com.nyxos.identity.infrastructure;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import javax.net.SocketFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedTrustManager;

public class TrustAllSSLSocketFactory extends SSLSocketFactory {
  private final SSLSocketFactory delegate;

  public TrustAllSSLSocketFactory() {
    try {
      TrustManager[] trustAll = new TrustManager[] {
        new X509ExtendedTrustManager() {
          @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
          @Override public void checkClientTrusted(X509Certificate[] chain, String authType) {}
          @Override public void checkServerTrusted(X509Certificate[] chain, String authType) {}
          @Override public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) {}
          @Override public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) {}
          @Override public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {}
          @Override public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) {}
        }
      };
      SSLContext sc = SSLContext.getInstance("TLS");
      sc.init(null, trustAll, new SecureRandom());
      this.delegate = sc.getSocketFactory();
    } catch (Exception e) {
      throw new IllegalStateException("Failed to initialize TrustAllSSLSocketFactory", e);
    }
  }

  public static SocketFactory getDefault() {
    return new TrustAllSSLSocketFactory();
  }

  @Override public String[] getDefaultCipherSuites() { return delegate.getDefaultCipherSuites(); }
  @Override public String[] getSupportedCipherSuites() { return delegate.getSupportedCipherSuites(); }
  @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException { return delegate.createSocket(s, host, port, autoClose); }
  @Override public Socket createSocket(String host, int port) throws IOException { return delegate.createSocket(host, port); }
  @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException { return delegate.createSocket(host, port, localHost, localPort); }
  @Override public Socket createSocket(InetAddress host, int port) throws IOException { return delegate.createSocket(host, port); }
  @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException { return delegate.createSocket(address, port, localAddress, localPort); }
}