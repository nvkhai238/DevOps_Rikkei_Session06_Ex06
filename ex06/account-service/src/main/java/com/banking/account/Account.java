package com.banking.account;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "accounts")
public class Account {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "account_number", nullable = false, unique = true, length = 20)
	private String accountNumber;

	@Column(name = "owner_name", nullable = false)
	private String ownerName;

	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal balance;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	protected Account() {
	}

	public Account(String accountNumber, String ownerName, BigDecimal balance) {
		this.accountNumber = accountNumber;
		this.ownerName = ownerName;
		this.balance = balance;
	}

	public Long getId() { return id; }
	public String getAccountNumber() { return accountNumber; }
	public String getOwnerName() { return ownerName; }
	public BigDecimal getBalance() { return balance; }
	public Instant getCreatedAt() { return createdAt; }

	public void setBalance(BigDecimal balance) { this.balance = balance; }
}
