package com.txn;

/**
 * Mini-replica of Spring transaction internals.
 *
 * Patterns in play:
 *  1. Strategy        — PlatformTransactionManager (JDBC vs JPA, swappable)
 *  2. Template Method — TransactionTemplate.execute() owns begin / commit / rollback
 *  3. Callback        — TransactionCallback injects your business logic (Spring's real API)
 *  4. Proxy/Decorator — how @Transactional actually wraps your bean
 */

// --- Strategy: Spring picks one of these from your classpath / config ---
interface PlatformTransactionManager {
    void begin();
    void commit();
    void rollback();
}

class DataSourceTransactionManager implements PlatformTransactionManager {
    public void begin()    { System.out.println("🔧 JDBC: connection.setAutoCommit(false)"); }
    public void commit()   { System.out.println("🔧 JDBC: connection.commit()"); }
    public void rollback() { System.out.println("🔧 JDBC: connection.rollback()"); }
}

class JpaTransactionManager implements PlatformTransactionManager {
    public void begin()    { System.out.println("🌱 JPA: entityManager.getTransaction().begin()"); }
    public void commit()   { System.out.println("🌱 JPA: entityManager.getTransaction().commit()"); }
    public void rollback() { System.out.println("🌱 JPA: entityManager.getTransaction().rollback()"); }
}

// --- Callback: same idea as org.springframework.transaction.support.TransactionCallback ---
@FunctionalInterface
interface TransactionCallback {
    void doInTransaction();
}

/**
 * Mirrors org.springframework.transaction.support.TransactionTemplate.
 * You never subclass it — you pass a callback. The template still owns the workflow.
 */
class TransactionTemplate {
    private final PlatformTransactionManager txManager;

    public TransactionTemplate(PlatformTransactionManager txManager) {
        this.txManager = txManager;
    }

    public void execute(TransactionCallback callback) {
        txManager.begin();
        try {
            callback.doInTransaction();
            txManager.commit();
        } catch (RuntimeException e) {
            txManager.rollback();
            throw e;
        }
    }
}

// --- @Transactional path: target + JDK-style proxy ---
interface BankService {
    void transferMoney();
}

class RealBankService implements BankService {
    public void transferMoney() {
        System.out.println("💸 [Business Logic] Deducting from Account A and adding to Account B...");
    }
}

class BankServiceProxy implements BankService {
    private final BankService realService;
    private final PlatformTransactionManager txManager;

    public BankServiceProxy(BankService realService, PlatformTransactionManager txManager) {
        this.realService = realService;
        this.txManager = txManager;
    }

    @Override
    public void transferMoney() {
        System.out.println("\n--- @Transactional proxy intercepted the call ---");
        txManager.begin();
        try {
            realService.transferMoney();
            txManager.commit();
            System.out.println("--- committed ---");
        } catch (RuntimeException e) {
            txManager.rollback();
            System.out.println("--- rolled back ---");
            throw e;
        }
    }
}

public class DemoTxn {
    public static void main(String[] args) {
        PlatformTransactionManager jdbc = new DataSourceTransactionManager();
        PlatformTransactionManager jpa  = new JpaTransactionManager();

        // PATH 1: declarative @Transactional (Spring AOP proxy)
        BankService springBean = new BankServiceProxy(new RealBankService(), jdbc);
        springBean.transferMoney();

        // PATH 2: programmatic TransactionTemplate (callback, no proxy needed)
        System.out.println("\n--- TransactionTemplate.execute(callback) ---");
        TransactionTemplate template = new TransactionTemplate(jdbc);
        template.execute(() ->
                System.out.println("💸 [Callback] Transfer using TransactionTemplate...")
        );

        // Same template, different strategy — Strategy pattern in action
        System.out.println("\n--- Same template, JPA strategy ---");
        new TransactionTemplate(jpa).execute(() ->
                System.out.println("💸 [Callback] Transfer on JPA connection...")
        );

        // Failure path: template always rolls back on RuntimeException
        System.out.println("\n--- TransactionTemplate rollback ---");
        try {
            template.execute(() -> {
                System.out.println("💸 [Callback] Transfer that fails...");
                throw new RuntimeException("Insufficient funds");
            });
        } catch (RuntimeException e) {
            System.out.println("Caller saw: " + e.getMessage());
        }
    }
}
