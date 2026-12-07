package com.banking.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

	private static final Logger log = LoggerFactory.getLogger(AccountController.class);

	private final AccountRepository accounts;

	public AccountController(AccountRepository accounts) {
		this.accounts = accounts;
	}

	public record CreateAccountRequest(
			@NotBlank @Pattern(regexp = "\\d{6,20}", message = "accountNumber must be 6-20 digits") String accountNumber,
			@NotBlank String ownerName,
			@NotNull @DecimalMin("0") BigDecimal initialBalance) {
	}

	/** Signed amount: negative = debit, positive = credit. */
	public record BalanceChangeRequest(@NotNull BigDecimal amount) {
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public Account create(@Valid @RequestBody CreateAccountRequest req) {
		if (accounts.existsByAccountNumber(req.accountNumber())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Account " + req.accountNumber() + " already exists");
		}
		Account saved = accounts.save(new Account(req.accountNumber(), req.ownerName(), req.initialBalance()));
		log.info("Created account {} for {} with balance {}", saved.getAccountNumber(), saved.getOwnerName(), saved.getBalance());
		return saved;
	}

	@GetMapping
	public List<Account> list() {
		return accounts.findAll();
	}

	@GetMapping("/{accountNumber}")
	public Account get(@PathVariable String accountNumber,
			@RequestHeader(value = "X-Request-Id", defaultValue = "-") String requestId) {
		Account account = accounts.findByAccountNumber(accountNumber).orElse(null);
		log.info("[{}] GET account {} -> {}", requestId, accountNumber, account == null ? "NOT FOUND" : "found");
		if (account == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account " + accountNumber + " not found");
		}
		return account;
	}

	@PostMapping("/{accountNumber}/balance")
	@Transactional
	public Account changeBalance(@PathVariable String accountNumber, @Valid @RequestBody BalanceChangeRequest req,
			@RequestHeader(value = "X-Request-Id", defaultValue = "-") String requestId) {
		Account account = accounts.lockByAccountNumber(accountNumber)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account " + accountNumber + " not found"));
		BigDecimal newBalance = account.getBalance().add(req.amount());
		if (newBalance.signum() < 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient balance in account " + accountNumber);
		}
		account.setBalance(newBalance);
		log.info("[{}] Balance of {} changed by {} -> {}", requestId, accountNumber, req.amount(), newBalance);
		return account;
	}
}
