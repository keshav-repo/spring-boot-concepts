DROP TABLE IF EXISTS bank_account;

CREATE TABLE bank_account (
    account_number VARCHAR(64) PRIMARY KEY,
    balance DOUBLE NOT NULL
);
