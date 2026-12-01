package com.cybnexis.service.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

final class ProductionTlsTestStores {
    static final String PASSWORD = "isolated-test-password";

    private final Path keyStore;
    private final Path trustStore;

    private ProductionTlsTestStores(Path directory) throws Exception {
        keyStore = directory.resolve("server.p12");
        trustStore = directory.resolve("trust.p12");
        Path caStore = directory.resolve("ca.p12");
        Path caCertificate = directory.resolve("ca.cer");
        Path request = directory.resolve("server.csr");
        Path signedCertificate = directory.resolve("server-signed.cer");

        run("-genkeypair", "-noprompt", "-alias", "test-ca",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=CYBNEXIS Test CA", "-ext", "bc=ca:true",
                "-keystore", caStore.toString(), "-storetype", "PKCS12",
                "-storepass", PASSWORD, "-keypass", PASSWORD);
        run("-exportcert", "-alias", "test-ca", "-keystore", caStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-file", caCertificate.toString());

        run("-genkeypair", "-noprompt", "-alias", "central",
                "-keyalg", "RSA", "-keysize", "2048", "-validity", "3650",
                "-dname", "CN=localhost", "-ext", "SAN=dns:localhost",
                "-ext", "EKU=serverAuth", "-keystore", keyStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-keypass", PASSWORD);
        run("-certreq", "-alias", "central", "-keystore", keyStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-keypass", PASSWORD, "-file", request.toString());
        run("-gencert", "-alias", "test-ca", "-keystore", caStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD,
                "-infile", request.toString(), "-outfile", signedCertificate.toString(),
                "-validity", "365", "-ext", "KU=digitalSignature,keyEncipherment",
                "-ext", "EKU=serverAuth", "-ext", "SAN=dns:localhost");
        run("-importcert", "-noprompt", "-alias", "test-ca",
                "-file", caCertificate.toString(), "-keystore", keyStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD);
        run("-importcert", "-noprompt", "-alias", "central",
                "-file", signedCertificate.toString(), "-keystore", keyStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD);
        run("-importcert", "-noprompt", "-alias", "test-ca",
                "-file", caCertificate.toString(), "-keystore", trustStore.toString(),
                "-storetype", "PKCS12", "-storepass", PASSWORD);

        Runtime.getRuntime().addShutdownHook(
                new Thread(() -> deleteTree(directory), "cybnexis-prod-tls-test-cleanup"));
    }

    static ProductionTlsTestStores create() throws Exception {
        return new ProductionTlsTestStores(
                Files.createTempDirectory("cybnexis-prod-tls-test-"));
    }

    Path keyStore() {
        return keyStore;
    }

    Path trustStore() {
        return trustStore;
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
            System.err.println(
                    "Unable to enumerate temporary production TLS test material.");
            return;
        }
        try {
            for (Path path : paths) Files.deleteIfExists(path);
        } catch (IOException ex) {
            System.err.println(
                    "Unable to remove temporary production TLS test material ("
                            + ex.getClass().getSimpleName() + ").");
        }
    }
}
