package com.example.controller;

import com.example.service.BankTransferService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BankTransferController {

    private final BankTransferService bankTransferService;

    public BankTransferController(
            BankTransferService bankTransferService) {

        this.bankTransferService = bankTransferService;
    }

    @PostMapping("/transfer")
    public String transfer(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam double amount) {

        bankTransferService.transfer(
                from,
                to,
                amount
        );

        return "Transfer successful";
    }

    @GetMapping("/balance")
    public String balance(
            @RequestParam String account) {

        double balance =
                bankTransferService.getBalance(account);

        return "Account " + account +
                " balance = ₹" + balance;
    }
}