package network;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLServerSocketFactory;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import util.AppConfig;

public final class SocketTransportFactory {

    private SocketTransportFactory() {
    }

    public static ServerSocket createServerSocket(int port) throws IOException {
        if (!AppConfig.isTlsEnabled()) {
            return new ServerSocket(port);
        }
        SSLServerSocketFactory factory = buildServerSocketFactory();
        SSLServerSocket serverSocket = (SSLServerSocket) factory.createServerSocket(port);
        serverSocket.setNeedClientAuth(false);
        return serverSocket;
    }

    public static Socket createConnectedClientSocket(String host, int port, int connectTimeoutMs) throws IOException {
        if (!AppConfig.isTlsEnabled()) {
            Socket socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            return socket;
        }
        SSLSocketFactory factory = buildClientSocketFactory();
        SSLSocket socket = (SSLSocket) factory.createSocket();
        socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
        socket.startHandshake();
        return socket;
    }

    private static SSLServerSocketFactory buildServerSocketFactory() throws IOException {
        String keystorePath = AppConfig.getTlsKeystorePath();
        if (keystorePath == null || keystorePath.isEmpty()) {
            return (SSLServerSocketFactory) SSLServerSocketFactory.getDefault();
        }
        char[] password = AppConfig.getTlsKeystorePassword().toCharArray();
        try (InputStream in = Files.newInputStream(Paths.get(keystorePath))) {
            KeyStore ks = KeyStore.getInstance(KeyStore.getDefaultType());
            ks.load(in, password);
            KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(ks, password);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(kmf.getKeyManagers(), null, null);
            return ctx.getServerSocketFactory();
        } catch (GeneralSecurityException e) {
            throw new IOException("Gagal menginisialisasi TLS keystore server: " + e.getMessage(), e);
        }
    }

    private static SSLSocketFactory buildClientSocketFactory() throws IOException {
        String truststorePath = AppConfig.getTlsTruststorePath();
        if (truststorePath == null || truststorePath.isEmpty()) {
            return (SSLSocketFactory) SSLSocketFactory.getDefault();
        }
        char[] password = AppConfig.getTlsTruststorePassword().toCharArray();
        try (InputStream in = Files.newInputStream(Paths.get(truststorePath))) {
            KeyStore ts = KeyStore.getInstance(KeyStore.getDefaultType());
            ts.load(in, password);
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(ts);
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, tmf.getTrustManagers(), null);
            return ctx.getSocketFactory();
        } catch (GeneralSecurityException e) {
            throw new IOException("Gagal menginisialisasi TLS truststore client: " + e.getMessage(), e);
        }
    }
}
