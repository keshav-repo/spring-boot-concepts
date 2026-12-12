package com.example.service;

import com.example.repository.BankAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BankTransferService {

    private final BankAccountRepository bankAccountRepository;

    public BankTransferService(
            BankAccountRepository bankAccountRepository) {

        this.bankAccountRepository = bankAccountRepository;
    }

    @Transactional
    public void transfer(
            String fromAccount,
            String toAccount,
            double amount) {

        System.out.println(
                "Service: Starting bank transfer..."
        );

        // Step 1: Debit source account
        bankAccountRepository.debit(
                fromAccount,
                amount
        );

        System.out.println(
                "Service: Debit completed"
        );

        // Step 2: Credit destination account
        bankAccountRepository.credit(
                toAccount,
                amount
        );

        System.out.println(
                "Service: Credit completed"
        );

        System.out.println(
                "Service: Bank transfer completed"
        );
    }

    public double getBalance(String accountNumber) {

        return bankAccountRepository.getBalance(
                accountNumber
        );
    }
}