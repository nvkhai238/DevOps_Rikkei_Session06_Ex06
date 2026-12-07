package com.banking.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransferController {

	private static final Logger log = LoggerFactory.getLogger(TransferController.class);

	private final AccountClient accountClient;
	private final TransferRepository transfers;

	public TransferController(AccountClient accountClient, TransferRepository transfers) {
		this.accountClient = accountClient;
		this.transfers = transfers;
	}

	public record TransferRequest(
			@NotBlank String fromAccount,
			@NotBlank String toAccount,
			@NotNull @DecimalMin(value = "0.01") BigDecimal amount) {
	}

	@PostMapping("/transfer")
	@ResponseStatus(HttpStatus.CREATED)
	public Transfer transfer(@Valid @RequestBody TransferRequest req) {
		String requestId = UUID.randomUUID().toString().substring(0, 8);
		log.info("[{}] Transfer request {} -> {} amount {}", requestId, req.fromAccount(), req.toAccount(), req.amount());
		if (req.fromAccount().equals(req.toAccount())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Source and destination accounts must differ");
		}
		try {
			// Check the source account in account-service before doing anything else
			AccountClient.AccountDto source = accountClient.findAccount(req.fromAccount(), requestId)
					.orElseThrow(() -> reject(requestId, HttpStatus.NOT_FOUND, "Source account " + req.fromAccount() + " not found"));
			accountClient.findAccount(req.toAccount(), requestId)
					.orElseThrow(() -> reject(requestId, HttpStatus.NOT_FOUND, "Destination account " + req.toAccount() + " not found"));
			if (source.balance().compareTo(req.amount()) < 0) {
				throw reject(requestId, HttpStatus.CONFLICT, "Insufficient balance in account " + req.fromAccount());
			}
			// shortcut: debit and credit are two separate calls with no compensation if the credit fails; a saga/outbox is needed for production
			accountClient.changeBalance(req.fromAccount(), req.amount().negate(), requestId);
			accountClient.changeBalance(req.toAccount(), req.amount(), requestId);
		} catch (HttpStatusCodeException e) {
			// account-service rejected the call (e.g. 409 insufficient balance in a concurrent transfer): keep its status
			log.warn("[{}] account-service answered {}", requestId, e.getStatusCode());
			throw new ResponseStatusException(e.getStatusCode(), e.getResponseBodyAsString());
		} catch (RestClientException e) {
			log.error("[{}] account-service call failed: {}", requestId, e.getMessage());
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "account-service unavailable: " + e.getMessage());
		}
		Transfer saved = transfers.save(new Transfer(requestId, req.fromAccount(), req.toAccount(), req.amount(), "COMPLETED"));
		log.info("[{}] Transfer COMPLETED, transaction id {}", requestId, saved.getId());
		return saved;
	}

	@GetMapping
	public List<Transfer> list() {
		return transfers.findAll();
	}

	private static ResponseStatusException reject(String requestId, HttpStatus status, String reason) {
		log.warn("[{}] Transfer rejected: {}", requestId, reason);
		return new ResponseStatusException(status, reason);
	}
}
