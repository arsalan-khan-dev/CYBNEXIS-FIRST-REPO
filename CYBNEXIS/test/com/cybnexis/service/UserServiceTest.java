package com.cybnexis.service;

import com.cybnexis.model.User;
import com.cybnexis.model.enums.Role;
import com.cybnexis.repository.UserStore;
import com.cybnexis.util.HashUtil;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class UserServiceTest {

    private static int assertions;

    private UserServiceTest() {}

    public static void main(String[] args) throws Exception {
        testLegacyAdministratorMustRotatePassword();
        testLegacyPasswordRequiresMigrationBeforeLogin();
        testInitialAdministratorAndAuthorization();
        testAdministratorPasswordResetRejectsConcurrentChange();
        testAuditFailureIsPropagated();
        System.out.println("User service tests passed (" + assertions + " assertions).");
    }

    private static void testLegacyAdministratorMustRotatePassword() throws Exception {
        FakeUserStore store = new FakeUserStore();
        String salt = HashUtil.generateSalt();
        User admin = user(1, "admin", Role.ADMIN,
                HashUtil.sha256(salt + "legacy-admin-passphrase"), salt);
        store.save(admin);
        List<String> audits = new ArrayList<>();
        UserService service = new UserService(store, (user, action, type, id, detail) -> audits.add(action));

        User authenticated = service.authenticate("admin", "legacy-admin-passphrase");
        check(authenticated != null, "legacy administrator credential can enter forced migration");
        check(service.requiresCredentialChange(
                        authenticated, "legacy-admin-passphrase".toCharArray()),
                "legacy credential requires migration");
        check(store.loginUpdates == 0 && audits.isEmpty(),
                "legacy credential cannot complete login before password migration");

        char[] replacement = "a much stronger unique password".toCharArray();
        service.changeOwnPassword(authenticated,
                "legacy-admin-passphrase".toCharArray(), replacement);
        check(HashUtil.verifyPassword(replacement, "", authenticated.getPasswordHash()),
                "password rotation saves a modern hash");
        check(store.loginUpdates == 1 && audits.contains("CHANGE_INITIAL_ADMIN_PASSWORD"),
                "password rotation updates login state and records an audit event");
    }

    private static void testLegacyPasswordRequiresMigrationBeforeLogin() throws Exception {
        FakeUserStore store = new FakeUserStore();
        String salt = HashUtil.generateSalt();
        store.save(user(1, "analyst01", Role.ANALYST,
                HashUtil.sha256(salt + "legacy-passphrase"), salt));
        UserService service = new UserService(store, (user, action, type, id, detail) -> {});

        User authenticated = service.authenticate("analyst01", "legacy-passphrase");
        check(authenticated != null, "legacy user passes migration verification");
        check(service.requiresCredentialChange(
                        authenticated, "legacy-passphrase".toCharArray()),
                "legacy user is required to set a modern password");
        char[] replacement = "a much stronger new password".toCharArray();
        service.changeOwnPassword(authenticated,
                "legacy-passphrase".toCharArray(), replacement);
        check(authenticated.getPasswordHash().startsWith("pbkdf2-sha256$"),
                "password migration stores a PBKDF2 hash");
        check(HashUtil.verifyPassword(replacement, "", authenticated.getPasswordHash()),
                "migrated legacy hash remains valid");
        check(store.loginUpdates == 1, "password migration updates last-login time");
    }

    private static void testAdministratorPasswordResetRejectsConcurrentChange()
            throws Exception {
        FakeUserStore store = new FakeUserStore();
        User admin = user(1, "owner", Role.ADMIN,
                HashUtil.hashPassword("existing administrator passphrase".toCharArray()),
                "");
        store.save(admin);
        store.failNextPasswordCas = true;
        UserService service = new UserService(
                store, (user, action, type, id, detail) -> {});

        expect(IllegalStateException.class,
                () -> service.changePassword(
                        admin.getId(),
                        "replacement administrator passphrase".toCharArray(),
                        admin),
                "concurrent administrator password reset is rejected");
        check(HashUtil.verifyPassword(
                        "existing administrator passphrase".toCharArray(),
                        "", admin.getPasswordHash()),
                "failed compare-and-set leaves the existing password unchanged");
    }

    private static void testInitialAdministratorAndAuthorization() throws Exception {
        FakeUserStore store = new FakeUserStore();
        UserService service = new UserService(store, (user, action, type, id, detail) -> {});
        User admin = service.createInitialAdmin("owner.admin", "a unique initial password".toCharArray(), "Owner");
        check(admin.isAdmin() && store.countUsers() == 1, "first-run setup creates one administrator");
        expect(SecurityException.class,
                () -> service.createUser("analyst01", "a unique analyst password".toCharArray(),
                        Role.ANALYST, "", "", user(9, "analyst", Role.ANALYST, "", "")),
                "analyst cannot create users");
        expect(IllegalArgumentException.class, () -> service.setActive(admin.getId(), false, admin),
                "administrator cannot disable its own account");
        expect(IllegalStateException.class, () -> service.createInitialAdmin(
                "other.admin", "another unique password".toCharArray(), ""),
                "initial setup cannot create a second initial account");
    }

    private static void testAuditFailureIsPropagated() throws Exception {
        FakeUserStore store = new FakeUserStore();
        store.save(user(1, "analyst01", Role.ANALYST,
                HashUtil.hashPassword("valid analyst passphrase", HashUtil.generateSalt()), ""));
        UserService service = new UserService(store, (user, action, type, id, detail) -> {
            throw new SQLException("audit store unavailable");
        });
        expect(SQLException.class, () -> service.authenticate("analyst01", "valid analyst passphrase"),
                "authentication reports audit persistence failure");
    }

    private static User user(int id, String username, Role role, String hash, String salt) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setRole(role);
        user.setPasswordHash(hash);
        user.setSalt(salt);
        return user;
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expect(Class<? extends Throwable> expected, ThrowingAction action, String message)
            throws Exception {
        assertions++;
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) return;
            throw new AssertionError(message + ": expected " + expected.getSimpleName()
                    + ", got " + actual.getClass().getSimpleName(), actual);
        }
        throw new AssertionError(message + ": no exception thrown");
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static final class FakeUserStore implements UserStore {
        private final List<User> users = new ArrayList<>();
        private int loginUpdates;
        private int nextId = 1;
        private boolean failNextPasswordCas;

        @Override public int save(User user) {
            if (user.getId() == 0) user.setId(nextId++);
            users.add(user);
            return user.getId();
        }

        @Override public int createInitialAdmin(User user) {
            if (!users.isEmpty()) throw new IllegalStateException("Initial administrator setup is already complete.");
            return save(user);
        }

        @Override public void update(User user) {}

        @Override public void updatePassword(int id, String hash, String salt) {
            User user = find(id);
            user.setPasswordHash(hash);
            user.setSalt(salt);
        }

        @Override public boolean updatePasswordIfMatches(int id, String expectedHash,
                                                         String expectedSalt,
                                                         String hash, String salt) {
            if (failNextPasswordCas) {
                failNextPasswordCas = false;
                return false;
            }
            User user = find(id);
            if (user == null
                    || !java.util.Objects.equals(user.getPasswordHash(), expectedHash)
                    || !java.util.Objects.equals(user.getSalt(), expectedSalt)) {
                return false;
            }
            user.setPasswordHash(hash);
            user.setSalt(salt);
            return true;
        }

        @Override public void updateLastLogin(int id) { loginUpdates++; }

        @Override public User findByUsername(String username) {
            return users.stream().filter(user -> user.getUsername().equals(username) && user.isActive())
                    .findFirst().orElse(null);
        }

        @Override public User findById(int id) { return find(id); }

        @Override public List<User> findAll() { return new ArrayList<>(users); }

        @Override public boolean usernameExists(String username) {
            return users.stream().anyMatch(user -> user.getUsername().equals(username));
        }

        @Override public int countUsers() { return users.size(); }

        @Override public int countActiveAdministrators() {
            return (int) users.stream().filter(user -> user.isActive() && user.isAdmin()).count();
        }

        private User find(int id) {
            return users.stream().filter(user -> user.getId() == id).findFirst().orElse(null);
        }
    }
}
