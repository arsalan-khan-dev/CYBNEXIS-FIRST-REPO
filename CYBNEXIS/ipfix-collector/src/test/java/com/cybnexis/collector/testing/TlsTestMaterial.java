package com.cybnexis.collector.testing;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

public final class TlsTestMaterial {
    private static final String PASSWORD = "test-only-password";
    private static TlsTestMaterial shared;

    private final Path directory;
    private final Path serverKeyStore;
    private final Path clientKeyStore;
    private final Path expiredClientKeyStore;
    private final Path untrustedClientKeyStore;
    private final Path trustStore;

    private TlsTestMaterial(Path directory) throws Exception {
        this.directory = directory;
        serverKeyStore = directory.resolve("server.p12");
        clientKeyStore = directory.resolve("client.p12");
        expiredClientKeyStore = directory.resolve("expired-client.p12");
        untrustedClientKeyStore = directory.resolve("untrusted-client.p12");
        trustStore = directory.resolve("trust.p12");

        Path caKeyStore = directory.resolve("ca.p12");
        Path caCertificate = directory.resolve("ca.cer");
        generateCa(caKeyStore);
        run("-exportcert", "-alias", "test-ca", "-keystore",
                caKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-file", caCertificate.toString());

        issueIdentity(caKeyStore, caCertificate, serverKeyStore,
                "server", "localhost", "serverAuth", null, true);
        issueIdentity(caKeyStore, caCertificate, clientKeyStore,
                "collector", "collector-test", "clientAuth", null, false);
        issueIdentity(caKeyStore, caCertificate, expiredClientKeyStore,
                "expired-collector", "collector-test", "clientAuth",
                "2020/01/01 00:00:00", false);

        run("-genkeypair", "-noprompt", "-alias", "untrusted",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=collector-test", "-ext", "EKU=clientAuth",
                "-keystore", untrustedClientKeyStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-keypass", PASSWORD);

        run("-importcert", "-noprompt", "-alias", "test-ca",
                "-file", caCertificate.toString(), "-keystore",
                trustStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD);
    }

    public static synchronized TlsTestMaterial shared() throws Exception {
        if (shared == null) {
            Path directory = Files.createTempDirectory("cybnexis-tls-test-");
            shared = new TlsTestMaterial(directory);
            Runtime.getRuntime().addShutdownHook(
                    new Thread(() -> deleteTree(directory), "cybnexis-tls-test-cleanup"));
        }
        return shared;
    }

    public SSLContext serverContext() throws Exception {
        KeyStore keys = load(serverKeyStore);
        KeyStore trust = load(trustStore);
        KeyManagerFactory keyFactory =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keyFactory.init(keys, PASSWORD.toCharArray());
        TrustManagerFactory trustFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trustFactory.init(trust);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyFactory.getKeyManagers(), trustFactory.getTrustManagers(), null);
        return context;
    }

    public SSLContext clientContext() throws Exception {
        return clientContext(clientKeyStore);
    }

    public SSLContext expiredClientContext() throws Exception {
        return clientContext(expiredClientKeyStore);
    }

    public SSLContext untrustedClientContext() throws Exception {
        return clientContext(untrustedClientKeyStore);
    }

    public SSLContext clientContextWithoutCertificate() throws Exception {
        return clientContext(null);
    }

    public Path serverKeyStore() {
        return serverKeyStore;
    }

    public Path clientKeyStore() {
        return clientKeyStore;
    }

    public Path expiredClientKeyStore() {
        return expiredClientKeyStore;
    }

    public Path untrustedClientKeyStore() {
        return untrustedClientKeyStore;
    }

    public Path trustStore() {
        return trustStore;
    }

    public String password() {
        return PASSWORD;
    }

    public String directory() {
        return directory.toString();
    }

    private SSLContext clientContext(Path identityStore) throws Exception {
        KeyStore keys = KeyStore.getInstance("PKCS12");
        if (identityStore == null) {
            keys.load(null, PASSWORD.toCharArray());
        } else {
            keys = load(identityStore);
        }
        KeyManagerFactory keyFactory =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keyFactory.init(keys, PASSWORD.toCharArray());
        TrustManagerFactory trustFactory =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trustFactory.init(load(trustStore));
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keyFactory.getKeyManagers(), trustFactory.getTrustManagers(), null);
        return context;
    }

    private void generateCa(Path caKeyStore) throws Exception {
        run("-genkeypair", "-noprompt", "-alias", "test-ca",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=CYBNEXIS Test CA", "-ext", "bc=ca:true",
                "-keystore", caKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-keypass", PASSWORD);
    }

    private void issueIdentity(
            Path caKeyStore,
            Path caCertificate,
            Path identityKeyStore,
            String alias,
            String commonName,
            String extendedKeyUsage,
            String startDate,
            boolean serverIdentity) throws Exception {
        Path request = directory.resolve(alias + ".csr");
        Path issuedCertificate = directory.resolve(alias + ".cer");
        List<String> identityExtensions = new ArrayList<>();
        identityExtensions.add("-ext");
        identityExtensions.add("EKU=" + extendedKeyUsage);
        if (serverIdentity) {
            identityExtensions.add("-ext");
            identityExtensions.add("SAN=dns:localhost");
        }
        run("-genkeypair", "-noprompt", "-alias", alias,
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=" + commonName, "-keystore",
                identityKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-keypass", PASSWORD);
        run("-certreq", "-alias", alias, "-keystore",
                identityKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-keypass", PASSWORD,
                "-file", request.toString());

        List<String> signCommand = new ArrayList<>(List.of(
                "-gencert", "-alias", "test-ca", "-keystore",
                caKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-infile", request.toString(),
                "-outfile", issuedCertificate.toString(), "-validity",
                startDate == null ? "365" : "1",
                "-ext", "KU=digitalSignature,keyEncipherment"));
        if (startDate != null) {
            signCommand.add("-startdate");
            signCommand.add(startDate);
        }
        signCommand.addAll(identityExtensions);
        run(signCommand.toArray(String[]::new));

        run("-importcert", "-noprompt", "-alias", "test-ca",
                "-file", caCertificate.toString(), "-keystore",
                identityKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD);
        run("-importcert", "-noprompt", "-alias", alias,
                "-file", issuedCertificate.toString(), "-keystore",
                identityKeyStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD);
    }

    private KeyStore load(Path path) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(path)) {
            store.load(input, PASSWORD.toCharArray());
        }
        return store;
    }

    private static void run(String... arguments) throws Exception {
        String executable = Path.of(System.getProperty("java.home"), "bin",
                System.getProperty("os.name").toLowerCase().contains("win")
                        ? "keytool.exe" : "keytool").toString();
        List<String> command = new ArrayList<>();
        command.add(executable);
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output;
        try (InputStream input = process.getInputStream()) {
            output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Test keytool operation timed out.");
        }
        if (process.exitValue() != 0) {
            throw new IllegalStateException(
                    "Test-only TLS fixture generation failed: "
                            + output.replaceAll("[\\r\\n]+", " ").trim());
        }
    }

    private static void deleteTree(Path directory) {
        List<Path> paths;
        try (Stream<Path> pathStream = Files.walk(directory)) {
            paths = pathStream.sorted(java.util.Comparator.reverseOrder()).toList();
        } catch (IOException ex) {
            System.err.println("Unable to enumerate temporary TLS test material.");
            return;
        }
        try {
            for (Path path : paths) Files.deleteIfExists(path);
        } catch (IOException ex) {
            System.err.println("Unable to remove temporary TLS test material ("
                    + ex.getClass().getSimpleName() + ").");
        }
    }
}
