package com.banking.transaction;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class Transfer {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "request_id", nullable = false, length = 36)
	private String requestId;

	@Column(name = "from_account", nullable = false, length = 20)
	private String fromAccount;

	@Column(name = "to_account", nullable = false, length = 20)
	private String toAccount;

	@Column(nullable = false, precision = 19, scale = 2)
	private BigDecimal amount;

	@Column(nullable = false, length = 20)
	private String status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt = Instant.now();

	protected Transfer() {
	}

	public Transfer(String requestId, String fromAccount, String toAccount, BigDecimal amount, String status) {
		this.requestId = requestId;
		this.fromAccount = fromAccount;
		this.toAccount = toAccount;
		this.amount = amount;
		this.status = status;
	}

	public Long getId() { return id; }
	public String getRequestId() { return requestId; }
	public String getFromAccount() { return fromAccount; }
	public String getToAccount() { return toAccount; }
	public BigDecimal getAmount() { return amount; }
	public String getStatus() { return status; }
	public Instant getCreatedAt() { return createdAt; }
}
