package com.cybnexis.util;

public final class PasswordHashTest {

    private static int assertions;

    private PasswordHashTest() {}

    public static void main(String[] args) {
        char[] password = "correct horse battery".toCharArray();
        String encoded = HashUtil.hashPassword(password);
        check(encoded.startsWith("pbkdf2-sha256$"), "new passwords use PBKDF2");
        check(encoded.length() <= 128, "encoded password fits the database column");
        check(HashUtil.verifyPassword(password, "", encoded), "PBKDF2 verifies");
        check(!HashUtil.verifyPassword("incorrect".toCharArray(), "", encoded), "wrong password is rejected");
        check(!HashUtil.needsPasswordUpgrade(encoded), "current PBKDF2 parameters are accepted");

        String legacySalt = HashUtil.generateSalt();
        String legacyHash = HashUtil.sha256(legacySalt + "legacy-pass");
        check(!HashUtil.verifyPassword("legacy-pass".toCharArray(), legacySalt, legacyHash),
                "normal verification rejects legacy SHA-256 hashes");
        check(HashUtil.verifyLegacyPasswordForMigration(
                        "legacy-pass".toCharArray(), legacySalt, legacyHash),
                "migration-only verification accepts the known legacy password");
        check(!HashUtil.verifyLegacyPasswordForMigration(
                        "wrong-pass".toCharArray(), legacySalt, legacyHash),
                "wrong migration password is rejected");
        check(HashUtil.needsPasswordUpgrade(legacyHash), "legacy hashes require upgrade");

        java.util.Arrays.fill(password, '\0');
        System.out.println("Password hash tests passed (" + assertions + " assertions).");
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }
}
