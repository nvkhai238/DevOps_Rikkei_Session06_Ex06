package com.banking.transaction;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

/** HTTP client for account-service, reached through Docker's internal DNS (http://account-service:8080). */
// RestTemplate is what the exercise asks for; Spring Framework 7.1 marks it for removal (successor: RestClient)
@SuppressWarnings("removal")
@Component
public class AccountClient {

	private static final Logger log = LoggerFactory.getLogger(AccountClient.class);

	public record AccountDto(String accountNumber, String ownerName, BigDecimal balance) {
	}

	private final RestTemplate rest;
	private final String baseUrl;

	public AccountClient(@Value("${account-service.url}") String baseUrl) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(2000);
		factory.setReadTimeout(5000);
		this.rest = new RestTemplate(factory);
		this.baseUrl = baseUrl;
	}

	/** GET /api/v1/accounts/{number}; empty when account-service answers 404. */
	public Optional<AccountDto> findAccount(String accountNumber, String requestId) {
		String url = baseUrl + "/api/v1/accounts/" + accountNumber;
		log.info("[{}] -> GET {}", requestId, url);
		try {
			AccountDto account = rest.exchange(url, HttpMethod.GET, new HttpEntity<>(headers(requestId)), AccountDto.class).getBody();
			log.info("[{}] <- 200 account {} (balance {})", requestId, accountNumber, account.balance());
			return Optional.of(account);
		} catch (HttpClientErrorException.NotFound e) {
			log.info("[{}] <- 404 account {} does not exist", requestId, accountNumber);
			return Optional.empty();
		}
	}

	/** POST /api/v1/accounts/{number}/balance with a signed amount (negative = debit). */
	public void changeBalance(String accountNumber, BigDecimal amount, String requestId) {
		String url = baseUrl + "/api/v1/accounts/" + accountNumber + "/balance";
		log.info("[{}] -> POST {} amount {}", requestId, url, amount);
		rest.postForEntity(url, new HttpEntity<>(Map.of("amount", amount), headers(requestId)), Void.class);
	}

	private static HttpHeaders headers(String requestId) {
		HttpHeaders headers = new HttpHeaders();
		headers.set("X-Request-Id", requestId);
		return headers;
	}
}
