package com.example.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BankAccountRepository {

    private final JdbcTemplate jdbcTemplate;

    public BankAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void debit(String accountNumber, double amount) {

        System.out.println(
                "Repository: Debiting ₹" + amount +
                        " from account " + accountNumber
        );

        String sql = """
                UPDATE bank_account
                SET balance = balance - ?
                WHERE account_number = ?
                """;

        jdbcTemplate.update(
                sql,
                amount,
                accountNumber
        );
    }

    public void credit(String accountNumber, double amount) {

        System.out.println(
                "Repository: Crediting ₹" + amount +
                        " to account " + accountNumber
        );

        String sql = """
                UPDATE bank_account
                SET balance = balance + ?
                WHERE account_number = ?
                """;

        jdbcTemplate.update(
                sql,
                amount,
                accountNumber
        );
    }

    public double getBalance(String accountNumber) {

        String sql = """
                SELECT balance
                FROM bank_account
                WHERE account_number = ?
                """;

        return jdbcTemplate.queryForObject(
                sql,
                Double.class,
                accountNumber
        );
    }
}