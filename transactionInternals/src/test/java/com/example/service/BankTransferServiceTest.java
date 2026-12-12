package com.example.service;

import com.example.repository.BankAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Transaction cases for {@link BankTransferService#transfer}.
 * Not {@code @Transactional}: an outer test transaction would hide commit and rollback.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class BankTransferServiceTest {

    private static final String FROM = "ACC001";
    private static final String TO = "ACC002";
    private static final double FROM_BALANCE = 1000.0d;
    private static final double TO_BALANCE = 500.0d;

    @Autowired
    private BankTransferService bankTransferService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoSpyBean
    private BankAccountRepository bankAccountRepository;

    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void resetAccounts() {
        transactionTemplate = new TransactionTemplate(transactionManager);
        jdbcTemplate.update("DELETE FROM bank_account");
        jdbcTemplate.update(
                "INSERT INTO bank_account (account_number, balance) VALUES (?, ?)",
                FROM,
                FROM_BALANCE
        );
        jdbcTemplate.update(
                "INSERT INTO bank_account (account_number, balance) VALUES (?, ?)",
                TO,
                TO_BALANCE
        );
    }

    @Test
    void transferUsesDefaultRequiredTransactionDefinition() throws Exception {
        Transactional transactional = BankTransferService.class
                .getMethod("transfer", String.class, String.class, double.class)
                .getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRED);
        assertThat(transactional.isolation()).isEqualTo(Isolation.DEFAULT);
        assertThat(transactional.readOnly()).isFalse();
        assertThat(transactional.timeout()).isEqualTo(TransactionDefinition.TIMEOUT_DEFAULT);
        assertThat(transactional.rollbackFor()).isEmpty();
        assertThat(transactional.noRollbackFor()).isEmpty();
    }

    @Test
    void springInjectsTransactionalProxy() {
        assertThat(AopUtils.isAopProxy(bankTransferService)).isTrue();
    }

    @Test
    void successfulTransferCommitsDebitAndCreditTogether() {
        bankTransferService.transfer(FROM, TO, 100);

        assertBalances(900, 600);
        assertThat(totalBalance()).isEqualTo(FROM_BALANCE + TO_BALANCE);
        verify(bankAccountRepository).debit(FROM, 100);
        verify(bankAccountRepository).credit(TO, 100);
    }

    @Test
    void transactionIsActiveOnlyForTheDurationOfTransfer() {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();

        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            assertThat(TransactionSynchronizationManager.isCurrentTransactionReadOnly()).isFalse();
            assertThat(TransactionAspectSupport.currentTransactionStatus().isNewTransaction()).isTrue();
            assertThat(TransactionAspectSupport.currentTransactionStatus().isRollbackOnly()).isFalse();
            return invocation.callRealMethod();
        }).when(bankAccountRepository).debit(anyString(), anyDouble());

        bankTransferService.transfer(FROM, TO, 100);

        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        assertBalances(900, 600);
    }

    @Test
    void runtimeExceptionOnCreditRollsBackDebit() {
        doThrow(new DataIntegrityViolationException("credit failed"))
                .when(bankAccountRepository).credit(eq(TO), eq(100.0d));

        assertThatThrownBy(() -> bankTransferService.transfer(FROM, TO, 100))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessage("credit failed");

        assertBalances(FROM_BALANCE, TO_BALANCE);
    }

    @Test
    void runtimeExceptionOnDebitSkipsCreditAndRollsBack() {
        doThrow(new DataIntegrityViolationException("debit failed"))
                .when(bankAccountRepository).debit(eq(FROM), eq(100.0d));

        assertThatThrownBy(() -> bankTransferService.transfer(FROM, TO, 100))
                .isInstanceOf(DataIntegrityViolationException.class);

        verify(bankAccountRepository, never()).credit(anyString(), anyDouble());
        assertBalances(FROM_BALANCE, TO_BALANCE);
    }

    @Test
    void errorOnCreditAlsoRollsBack() {
        doThrow(new AssertionError("credit error"))
                .when(bankAccountRepository).credit(eq(TO), eq(100.0d));

        assertThatThrownBy(() -> bankTransferService.transfer(FROM, TO, 100))
                .isInstanceOf(AssertionError.class);

        assertBalances(FROM_BALANCE, TO_BALANCE);
    }

    @Test
    void callThatBypassesProxyDoesNotRollBack() {
        doThrow(new DataIntegrityViolationException("credit failed"))
                .when(bankAccountRepository).credit(anyString(), anyDouble());

        BankTransferService unproxied = new BankTransferService(bankAccountRepository);

        assertThatThrownBy(() -> unproxied.transfer(FROM, TO, 100))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertBalances(900, TO_BALANCE);
    }

    @Test
    void requiredPropagationJoinsCallerTransaction() {
        transactionTemplate.executeWithoutResult(status -> {
            Connection outer = DataSourceUtils.getConnection(dataSource);
            doAnswer(invocation -> {
                assertThat(TransactionAspectSupport.currentTransactionStatus().isNewTransaction())
                        .isFalse();
                assertThat(DataSourceUtils.getConnection(dataSource)).isSameAs(outer);
                return invocation.callRealMethod();
            }).when(bankAccountRepository).debit(anyString(), anyDouble());

            bankTransferService.transfer(FROM, TO, 100);
        });

        assertBalances(900, 600);
    }

    @Test
    void outerRollbackUndoesJoinedTransfer() {
        transactionTemplate.executeWithoutResult(status -> {
            bankTransferService.transfer(FROM, TO, 100);
            status.setRollbackOnly();
        });

        assertBalances(FROM_BALANCE, TO_BALANCE);
    }

    @Test
    void swallowedRuntimeExceptionMarksTransactionRollbackOnly() {
        doThrow(new DataIntegrityViolationException("credit failed"))
                .when(bankAccountRepository).credit(eq(TO), eq(100.0d));

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            try {
                bankTransferService.transfer(FROM, TO, 100);
            } catch (DataIntegrityViolationException ignored) {
                // Participating transaction is already rollback-only.
            }
        })).isInstanceOf(UnexpectedRollbackException.class);

        assertBalances(FROM_BALANCE, TO_BALANCE);
    }

    @Test
    void missingDestinationCommitsBecauseNoExceptionIsThrown() {
        bankTransferService.transfer(FROM, "MISSING", 100);

        assertThat(bankTransferService.getBalance(FROM)).isEqualTo(900);
        assertThat(accountCount("MISSING")).isZero();
    }

    @Test
    void missingSourceCommitsCreditBecauseNoExceptionIsThrown() {
        bankTransferService.transfer("MISSING", TO, 100);

        assertThat(bankTransferService.getBalance(TO)).isEqualTo(600);
        assertThat(accountCount("MISSING")).isZero();
    }

    @Test
    void overdraftCommitsWhenNothingMarksTheTransactionRollbackOnly() {
        bankTransferService.transfer(FROM, TO, 5000);

        assertBalances(-4000, 5500);
    }

    @Test
    void zeroAmountStillCommitsBothUpdates() {
        bankTransferService.transfer(FROM, TO, 0);

        assertBalances(FROM_BALANCE, TO_BALANCE);
        verify(bankAccountRepository).debit(FROM, 0);
        verify(bankAccountRepository).credit(TO, 0);
    }

    @Test
    void negativeAmountCommitsBothSidesOfTheReversal() {
        bankTransferService.transfer(FROM, TO, -50);

        assertBalances(1050, 450);
        assertThat(totalBalance()).isEqualTo(FROM_BALANCE + TO_BALANCE);
    }

    @Test
    void sameAccountTransferCommitsANetZeroUnitOfWork() {
        bankTransferService.transfer(FROM, FROM, 100);

        assertThat(bankTransferService.getBalance(FROM)).isEqualTo(FROM_BALANCE);
        assertThat(bankTransferService.getBalance(TO)).isEqualTo(TO_BALANCE);
    }

    @Test
    void sequentialTransfersCommitIndependently() {
        bankTransferService.transfer(FROM, TO, 100);
        bankTransferService.transfer(FROM, TO, 50);

        assertBalances(850, 650);
    }

    @Test
    void nextTransferCommitsAfterAPreviousRollback() {
        doThrow(new DataIntegrityViolationException("credit failed"))
                .doCallRealMethod()
                .when(bankAccountRepository).credit(anyString(), anyDouble());

        assertThatThrownBy(() -> bankTransferService.transfer(FROM, TO, 100))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertBalances(FROM_BALANCE, TO_BALANCE);

        bankTransferService.transfer(FROM, TO, 100);

        assertBalances(900, 600);
    }

    @Test
    void concurrentReadDoesNotSeeUncommittedDebit() throws Exception {
        CountDownLatch debitDone = new CountDownLatch(1);
        CountDownLatch releaseDebit = new CountDownLatch(1);
        AtomicReference<Double> balanceSeenMidTransfer = new AtomicReference<>();

        doAnswer(invocation -> {
            Object result = invocation.callRealMethod();
            debitDone.countDown();
            assertThat(releaseDebit.await(5, TimeUnit.SECONDS)).isTrue();
            return result;
        }).when(bankAccountRepository).debit(anyString(), anyDouble());

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<?> transfer = executor.submit(
                    () -> bankTransferService.transfer(FROM, TO, 100)
            );

            assertThat(debitDone.await(5, TimeUnit.SECONDS)).isTrue();
            balanceSeenMidTransfer.set(jdbcTemplate.queryForObject(
                    "SELECT balance FROM bank_account WHERE account_number = ?",
                    Double.class,
                    FROM
            ));
            releaseDebit.countDown();
            transfer.get(5, TimeUnit.SECONDS);
        } finally {
            releaseDebit.countDown();
            executor.shutdownNow();
        }

        assertThat(balanceSeenMidTransfer.get()).isEqualTo(FROM_BALANCE);
        assertBalances(900, 600);
    }

    private void assertBalances(double fromBalance, double toBalance) {
        assertThat(bankTransferService.getBalance(FROM)).isEqualTo(fromBalance);
        assertThat(bankTransferService.getBalance(TO)).isEqualTo(toBalance);
    }

    private double totalBalance() {
        return bankTransferService.getBalance(FROM) + bankTransferService.getBalance(TO);
    }

    private int accountCount(String accountNumber) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM bank_account WHERE account_number = ?",
                Integer.class,
                accountNumber
        );
        return count == null ? 0 : count;
    }
}

